package com.humbird.single.merchant.service;

import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.merchant.entity.Merchant;
import com.humbird.single.order.dto.OrderItemSnapshot;
import com.humbird.single.order.dto.OrderSnapshot;
import com.humbird.single.order.enums.OperatorType;
import com.humbird.single.order.enums.OrderStatus;
import com.humbird.single.order.service.InventoryApi;
import com.humbird.single.order.service.OrderQueryApi;
import com.humbird.single.order.service.OrderStateApi;
import com.humbird.single.rider.service.DeliveryPoolApi;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商家订单编排：接单 / 出餐落池 / 拒单 / 退款审核——多步动作收进服务层挂同一事务，控制器只做鉴权与转发。
 * 三类回滚口径（本讲起）：取消 / 关单 / 退款——回滚一律挂在"条件更新赢了"之后，防重不靠自觉靠 CAS。
 * 域边界（收口后）：读订单一律经 OrderQueryApi 拿快照（requireStoreOrder/工作台/本店订单/退款明细）；
 * 改状态只走 OrderStateApi；释放库存走 InventoryApi、减销量走 ProductStatsApi（ADR-06）；
 * 落抢单池走骑手域 DeliveryPoolApi——商家域零跨域 Mapper。
 */
@Slf4j
@Service
public class MerchantOrderService {

    private final OrderQueryApi orderQueryApi;
    private final DeliveryPoolApi deliveryPoolApi;
    private final InventoryApi inventoryApi;
    private final ProductStatsApi productStatsApi;
    private final OrderStateApi orderStateApi;

    public MerchantOrderService(OrderQueryApi orderQueryApi, DeliveryPoolApi deliveryPoolApi,
                                InventoryApi inventoryApi, ProductStatsApi productStatsApi,
                                OrderStateApi orderStateApi) {
        this.orderQueryApi = orderQueryApi;
        this.deliveryPoolApi = deliveryPoolApi;
        this.inventoryApi = inventoryApi;
        this.productStatsApi = productStatsApi;
        this.orderStateApi = orderStateApi;
    }

    /**
     * 商家接单：1 已支付 → 2 商家接单。单人操作无并发，transition 状态机放行即可。
     */
    @Transactional
    public void accept(Long orderId, Merchant store, Long operatorId) {
        requireStoreOrder(orderId, store);
        orderStateApi.transition(orderId, OrderStatus.ACCEPTED.getCode(),
                OperatorType.MERCHANT.getCode(), operatorId, "商家接单");
    }

    /**
     * 商家出餐：2 → 8 已出餐，同时落配送单入抢单池——同一事务不可拆。
     * 池里没行，骑手的乐观锁就没有靶子；落池经骑手域契约（唯一键幂等在契约实现里吸收）。
     * 地址口径：取餐地址 = 门店地址，收货地址 = 下单时的收货快照——两者别填反。
     */
    @Transactional
    public void ready(Long orderId, Merchant store, Long operatorId) {
        requireStoreOrder(orderId, store);
        orderStateApi.transition(orderId, OrderStatus.READY.getCode(),
                OperatorType.MERCHANT.getCode(), operatorId, "商家出餐完成");

        OrderSnapshot order = orderQueryApi.getOrder(orderId);
        deliveryPoolApi.dropIntoPool(orderId, store.getAddress(), order.getAddressSnapshot());
    }

    /**
     * 商家拒单：1 已支付 → 6 退款中（备注"商家拒单"）。库存此刻不动——货还没退定，
     * 回滚发生在退款审核"通过"那一刻（三类回滚口径：取消 / 关单 / 退款）。
     */
    @Transactional
    public void reject(Long orderId, Merchant store, Long operatorId) {
        requireStoreOrder(orderId, store);
        orderStateApi.transition(orderId, OrderStatus.REFUNDING.getCode(),
                OperatorType.MERCHANT.getCode(), operatorId, "商家拒单，转入退款");
    }

    /**
     * 退款审核：approve=true 走 6→7 已退款（CAS 赢了才 releaseStock——重复"通过"第二次 0 行，
     * 库存不会回滚两次）；approve=false 走 6→1 驳回回已支付（单继续履约，库存不动）。
     * 审核是并发敏感操作（两个管理员同时点"通过"），必须 CAS 定胜负，不能用 transition 查了再改。
     */
    @Transactional
    public void auditRefund(Long orderId, Merchant store, Long operatorId, boolean approve) {
        requireStoreOrder(orderId, store);
        if (approve) {
            boolean won = orderStateApi.transitionIfStatus(orderId,
                    OrderStatus.REFUNDING.getCode(), OrderStatus.REFUNDED.getCode(),
                    OperatorType.MERCHANT.getCode(), operatorId, "退款审核通过");
            if (!won) {
                throw new BusinessException(ErrorCode.ORDER_STATE_ILLEGAL.getCode(), "退款已被处理，勿重复审核");
            }
            // 退款回滚走订单域查询契约拿明细 + 库存/销量契约回滚——商家域不直碰别人家的 Mapper
            List<OrderItemSnapshot> items = orderQueryApi.getItems(orderId);
            if (items.isEmpty()) {
                throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "订单明细缺失，无法回滚库存");
            }
            OrderItemSnapshot item = items.get(0);
            inventoryApi.release(item.getSkuId(), item.getQuantity());
            productStatsApi.subtractSales(item.getSkuId(), item.getQuantity());
        } else {
            // 驳回撞上"已被处理"属于并发审核被吸收，静默返回；通过分支必须抛——库存回滚必须挂在自己赢的 CAS 之下
            orderStateApi.transitionIfStatus(orderId,
                    OrderStatus.REFUNDING.getCode(), OrderStatus.PAID.getCode(),
                    OperatorType.MERCHANT.getCode(), operatorId, "退款审核驳回");
        }
    }

    /**
     * 工作台：门店信息 + 各状态订单数。状态轴来自 OrderStatus.values()——
     * 9 态一个不漏（含终态 0 单），新增状态时轴自动跟着长，不裸写 0..8。
     * 计数经订单域查询契约（只返回有单的状态，0 在这里按状态轴补齐）。
     */
    public Map<String, Object> workbench(Merchant store) {
        Map<Integer, Long> present = orderQueryApi.countByStatusForMerchant(store.getId());
        Map<Integer, Long> byStatus = new LinkedHashMap<>();
        for (OrderStatus s : OrderStatus.values()) {
            byStatus.put(s.getCode(), present.getOrDefault(s.getCode(), 0L));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("storeId", store.getId());
        data.put("storeName", store.getStoreName());
        data.put("address", store.getAddress());
        data.put("status", store.getStatus());
        data.put("orderCountByStatus", byStatus);
        return data;
    }

    /** 本店订单（可按 status 过滤），带明细快照——查询也收进 service，控制器里看不到 mapper。 */
    public List<Map<String, Object>> listOrders(Merchant store, Integer status) {
        List<OrderSnapshot> orders = orderQueryApi.listByMerchant(store.getId(), status);
        List<Map<String, Object>> result = new ArrayList<>();
        for (OrderSnapshot o : orders) {
            List<OrderItemSnapshot> items = orderQueryApi.getItems(o.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.getId());
            m.put("orderNo", o.getOrderNo());
            m.put("status", o.getStatus());
            m.put("payAmount", o.getPayAmount());
            m.put("addressSnapshot", o.getAddressSnapshot());
            m.put("createTime", o.getCreateTime() == null ? "" : o.getCreateTime().toString());
            m.put("items", items.stream().map(i -> Map.of(
                    "spuName", i.getSpuName(), "skuName", i.getSkuName(),
                    "price", i.getPrice(), "quantity", i.getQuantity())).toList());
            result.add(m);
        }
        return result;
    }

    /**
     * 数据隔离红线：订单必须属于当前商家账号绑定的店——别人的单一个字节都拿不到。
     * 注意判断方向：merchantId 不相等才抛异常（相等 = 本店的单，放行）。
     */
    private void requireStoreOrder(Long orderId, Merchant store) {
        OrderSnapshot order = orderQueryApi.getOrder(orderId);
        if (order == null || !order.getMerchantId().equals(store.getId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "订单不存在或不属于本店");
        }
    }
}
