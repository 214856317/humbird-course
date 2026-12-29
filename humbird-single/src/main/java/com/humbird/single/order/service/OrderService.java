package com.humbird.single.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.order.dto.CreateOrderRequest;
import com.humbird.single.order.entity.OrderItem;
import com.humbird.single.order.entity.OrderStateLog;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.merchant.entity.ProductSku;
import com.humbird.single.merchant.entity.ProductSpu;
import com.humbird.single.order.enums.OperatorType;
import com.humbird.single.order.enums.OrderStatus;
import com.humbird.single.merchant.enums.ProductStatus;
import com.humbird.single.order.mapper.InventoryMapper;
import com.humbird.single.order.mapper.OrderItemMapper;
import com.humbird.single.order.mapper.OrderMapper;
import com.humbird.single.order.mapper.OrderStateLogMapper;
import com.humbird.single.merchant.mapper.ProductSkuMapper;
import com.humbird.single.merchant.mapper.ProductSpuMapper;
import com.humbird.single.merchant.service.ProductStatsApi;
import com.humbird.single.order.mq.OrderCloseMessage;
import com.humbird.single.order.mq.OrderCloseProducer;
import com.humbird.single.user.entity.Address;
import com.humbird.single.user.mapper.AddressMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 下单核心链路：token 幂等闸门 → 校验 SKU → 条件更新预扣库存 → 查收货地址
 * → 算总额 → 落 orders + order_item 快照。
 * 取消订单：状态机收口（0→5）+ 释放预扣库存，同一事务。
 * 业务失败统一抛 BusinessException，禁止在这里拼返回体。
 */
@Service
public class OrderService {

    private final ProductSkuMapper productSkuMapper;
    private final ProductSpuMapper productSpuMapper;
    private final InventoryMapper inventoryMapper;
    private final ProductStatsApi productStatsApi;
    private final AddressMapper addressMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStateLogMapper stateLogMapper;
    private final OrderFlowService orderFlowService;
    private final OrderTokenService tokenService;
    private final OrderNoGenerator orderNoGenerator;

    private final OrderCoreService orderCoreService;

    private final OrderCloseProducer orderCloseProducer;

    public OrderService(ProductSkuMapper productSkuMapper, ProductSpuMapper productSpuMapper,
                        InventoryMapper inventoryMapper, ProductStatsApi productStatsApi,
                        AddressMapper addressMapper, OrderMapper orderMapper,
                        OrderItemMapper orderItemMapper, OrderStateLogMapper stateLogMapper,
                        OrderFlowService orderFlowService,
                        OrderTokenService tokenService, OrderNoGenerator orderNoGenerator,
                        OrderCoreService orderCoreService, OrderCloseProducer orderCloseProducer) {
        this.productSkuMapper = productSkuMapper;
        this.productSpuMapper = productSpuMapper;
        this.inventoryMapper = inventoryMapper;
        this.productStatsApi = productStatsApi;
        this.addressMapper = addressMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.stateLogMapper = stateLogMapper;
        this.orderFlowService = orderFlowService;
        this.tokenService = tokenService;
        this.orderNoGenerator = orderNoGenerator;
        this.orderCoreService = orderCoreService;
        this.orderCloseProducer = orderCloseProducer;
    }

    // 改进版口径：方法上不再有 @Transactional——token 消费、查 SKU/地址/SPU 都是只读校验，
    // 全部移出事务；事务里只留"必须同生共死"的写操作（见 OrderCoreService）
    public Long create(CreateOrderRequest req, Long userId) {
        // 0. 幂等闸门：token 校验即消费；取不到=重复提交，取到但非本人=冒用
        Long owner = tokenService.consume(req.getToken());
        if (owner == null) {
            throw new BusinessException(ErrorCode.ORDER_DUPLICATE);
        }
        if (!owner.equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        // 1. 服务端查价：价格不信前端，skuId 查库为准
        ProductSku sku = productSkuMapper.selectById(req.getSkuId());
        if (sku == null || sku.getStatus() != ProductStatus.ON_SHELF.getCode()) {
            throw new BusinessException(ErrorCode.SKU_OFF_SHELF);
        }

        // 2. 解析收货地址：不传 addressId 用默认地址；传了必须属于本人（防拿别人的地址 ID 下单）
        Address address;
        if (req.getAddressId() == null) {
            address = addressMapper.selectOne(Wrappers.<Address>lambdaQuery()
                    .eq(Address::getUserId, userId)
                    .eq(Address::getIsDefault, 1)
                    .last("LIMIT 1"));
        } else {
            address = addressMapper.selectById(req.getAddressId());
        }
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ADDRESS_NOT_FOUND);
        }

        // 4. 服务端算钱：单价 × 数量
        long totalAmount = sku.getPrice() * req.getQuantity();
        // 5. 落订单主表：地址在下单那一刻冻结成快照；订单号来自生成器（自增 ID 不对外）
        ProductSpu spu = productSpuMapper.selectById(sku.getSpuId());
        Orders orders = new Orders();
        orders.setOrderNo(orderNoGenerator.next());
        orders.setUserId(userId);
        orders.setMerchantId(sku.getMerchantId());
        orders.setAddressSnapshot(address.getReceiver() + " " + address.getPhone()
                + " " + address.getProvince() + address.getCity() + address.getDetail());
        orders.setTotalAmount(totalAmount);
        orders.setPayAmount(totalAmount);
        orders.setStatus(OrderStatus.WAIT_PAY.getCode());

        // 6. 落明细快照：spu_name / sku_name / price 冻结在下单那一刻
        OrderItem item = new OrderItem();
        item.setSkuId(sku.getId());
        item.setSpuName(spu.getName());
        item.setSkuName(sku.getName());
        item.setPrice(sku.getPrice());
        item.setQuantity(req.getQuantity());

        orderCoreService.doCreateOrderTransaction(orders, item, sku.getId(), req.getQuantity());
        //关单延迟消息：事物提交之后发送。
        orderCloseProducer.sendAfterCommit(OrderCloseMessage.of(orders.getId(), orders.getOrderNo()));
        return orders.getId();
    }

    /**
     * 取消订单：状态机收口（待支付→已取消）+ 释放预扣库存，同一事务。
     * 释放写在流转之后：流转被拒（如已支付）就不会误释放。
     * 超时未支付自动释放需要定时任务/延迟消息，留作后续课的钩子，本讲不做。
     */
    @Transactional
    public void cancel(Long orderId, Long userId) {
        Orders order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
        }
        orderFlowService.transition(orderId, OrderStatus.CANCELLED.getCode(),
                OperatorType.USER.getCode(), userId, "用户取消");
        // 退座：inventory 释放锁定库存（订单域本地写）+ 销量经商家域契约同步减（销量口径=有效下单量；
        // 简易版一单一明细，取首条即可）
        OrderItem item = orderItemMapper.selectOne(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, orderId)
                .last("LIMIT 1"));
        inventoryMapper.releaseStock(item.getSkuId(), item.getQuantity());
        productStatsApi.subtractSales(item.getSkuId(), item.getQuantity());
    }


    @Transactional
    public boolean close(Long orderId) {
        boolean won = orderFlowService.transitionIfStatus(orderId, OrderStatus.WAIT_PAY.getCode(), OrderStatus.CANCELLED.getCode(),
                OperatorType.SYSTEM.getCode(), null, "超时未支付订单自动关单");
        if(!won) {
            return false;
        }

        OrderItem item = orderItemMapper.selectOne(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, orderId)
                .last("LIMIT 1"));
        if (item != null) {
            inventoryMapper.releaseStock(item.getSkuId(), item.getQuantity());
            productStatsApi.subtractSales(item.getSkuId(), item.getQuantity());
        }
        return true;
    }

    /**
     * 我的订单（分页）：查询也收进 service——查询同样是业务（归属过滤、明细拼装、状态文案翻译），
     * 散在控制器里没法复用也没法测。pageSize 钳制 ≤20，防 pageSize=100000 变相全量。
     */
    public Map<String, Object> myOrders(Integer pageNo, Integer pageSize, Long userId) {
        int no = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int size = pageSize == null || pageSize < 1 ? 1 : Math.min(pageSize, 20);
        Page<Orders> page = orderMapper.selectPage(new Page<>(no, size),
                Wrappers.<Orders>lambdaQuery()
                        .eq(Orders::getUserId, userId)
                        .orderByDesc(Orders::getId));
        List<Map<String, Object>> records = new ArrayList<>();
        for (Orders o : page.getRecords()) {
            records.add(orderCard(o, orderItemsOf(o.getId())));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", records);
        data.put("total", page.getTotal());
        data.put("pageNo", page.getCurrent());
        data.put("pageSize", page.getSize());
        return data;
    }

    /**
     * 流转轨迹：谁在何时把单从什么状态改成了什么状态（order_state_log 正序）。
     * 归属校验在前：不是你的单，一个字节的轨迹都不给看。
     */
    public List<Map<String, Object>> flow(Long orderId, Long userId) {
        Orders order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
        }
        List<OrderStateLog> logs = stateLogMapper.selectList(Wrappers.<OrderStateLog>lambdaQuery()
                .eq(OrderStateLog::getOrderId, orderId)
                .orderByAsc(OrderStateLog::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (OrderStateLog l : logs) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fromStatus", OrderStatus.textOf(l.getFromStatus()));
            m.put("toStatus", OrderStatus.textOf(l.getToStatus()));
            m.put("operatorType", l.getOperatorType());
            m.put("operatorId", l.getOperatorId());
            m.put("remark", l.getRemark());
            m.put("createTime", l.getCreateTime() == null ? "" : l.getCreateTime().toString());
            result.add(m);
        }
        return result;
    }

    /** 订单卡片读模型：主单 + 明细快照 + 状态文案（myOrders 与商家侧共用口径的底座）。 */
    private Map<String, Object> orderCard(Orders o, List<OrderItem> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("status", o.getStatus());
        m.put("statusText", OrderStatus.textOf(o.getStatus()));
        m.put("payAmount", o.getPayAmount());
        m.put("addressSnapshot", o.getAddressSnapshot());
        m.put("createTime", o.getCreateTime() == null ? "" : o.getCreateTime().toString());
        m.put("items", items.stream().map(i -> Map.of(
                "spuName", i.getSpuName(),
                "skuName", i.getSkuName(),
                "price", i.getPrice(),
                "quantity", i.getQuantity())).toList());
        return m;
    }

    private List<OrderItem> orderItemsOf(Long orderId) {
        return orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, orderId));
    }

}