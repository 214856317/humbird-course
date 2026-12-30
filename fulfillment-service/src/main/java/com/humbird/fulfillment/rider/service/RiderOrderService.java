package com.humbird.fulfillment.rider.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.api.MerchantQueryApi;
import com.humbird.common.api.OrderQueryApi;
import com.humbird.common.api.OrderStateApi;
import com.humbird.common.api.UserQueryApi;
import com.humbird.common.api.dto.MerchantBrief;
import com.humbird.common.api.dto.OrderSnapshot;
import com.humbird.common.api.dto.UserBrief;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.fulfillment.remote.OperatorTypeMirror;
import com.humbird.fulfillment.remote.OrderStatusMirror;
import com.humbird.fulfillment.rider.entity.DeliveryOrder;
import com.humbird.fulfillment.rider.enums.DeliveryStatus;
import com.humbird.fulfillment.rider.mapper.DeliveryOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 骑手端收口服务：抢单编排（两道卡）+ 抢单大厅/进行中配送/收入查询。
 * 控制器只做鉴权与转发，mapper 一律收进 service——查询也是业务（状态口径、数据拼装），
 * 散在控制器里就没法复用也没法测。
 * 跨域依赖全部走契约接口（2A-02 拆分预演的落地版）：订单状态改走 OrderStateApi、
 * 订单只读走 OrderQueryApi、骑手信息走 UserQueryApi、门店信息走 MerchantQueryApi——
 * rider 包里不再出现任何别人家的 Mapper。拆分后这些接口的实现换成远程调用，本类一行不改。
 * 抢单两道卡挂同一事务，不可拆：
 * 第一道卡：配送单乐观锁署名（claimPool，WHERE status=待接单 定胜负）；
 * 第二道卡：orders 状态 CAS 跟随（transitionIfStatus 8→3，orders 是 source of truth）。
 * 同事务的意义：万一第二道卡意外输了（理论不可达，但不假设不会发生），
 * 抛错让整体回滚，第一道卡的署名一并撤销——不假设不会发生，发生了也不会留脏。
 */
@Slf4j
@Service
public class RiderOrderService {

    private final DeliveryOrderMapper deliveryOrderMapper;
    private final OrderQueryApi orderQueryApi;
    private final OrderStateApi orderStateApi;
    private final UserQueryApi userQueryApi;
    private final MerchantQueryApi merchantQueryApi;

    public RiderOrderService(DeliveryOrderMapper deliveryOrderMapper,
                             OrderQueryApi orderQueryApi, OrderStateApi orderStateApi,
                             UserQueryApi userQueryApi, MerchantQueryApi merchantQueryApi) {
        this.deliveryOrderMapper = deliveryOrderMapper;
        this.orderQueryApi = orderQueryApi;
        this.orderStateApi = orderStateApi;
        this.userQueryApi = userQueryApi;
        this.merchantQueryApi = merchantQueryApi;
    }

    /**
     * 抢单大厅：配送单池里仍"待接单"的单——大厅口径与抢单资格口径同源（delivery_order.status）。
     * 以前按 orders.status=已出餐 过滤，展示口径和资格口径分离；现在直接查池子，
     * 大厅里出现的每一笔单，claimPool 必然有机会命中，页面列表过期也不会"看到却抢不到"。
     * 抢单大厅只对"已出餐"的单开放，这层校验放在 grab 里由订单状态机兜底，这里不重复过滤。
     */
    public List<Map<String, Object>> pool() {
        List<DeliveryOrder> pool = deliveryOrderMapper.selectList(Wrappers.<DeliveryOrder>lambdaQuery()
                .eq(DeliveryOrder::getStatus, DeliveryStatus.PENDING_CLAIM.getCode())
                .orderByDesc(DeliveryOrder::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (DeliveryOrder d : pool) {
            OrderSnapshot o = orderQueryApi.getOrder(d.getOrderId());
            // 死记录防线：订单已被超时关单等场景不再处于"已出餐"，池记录残留时大厅不展示（资格兜底在 grab 的 CAS）
            if (o == null || o.getStatus() != OrderStatusMirror.READY.getCode()) {
                continue;
            }
            MerchantBrief store = merchantQueryApi.getMerchant(o.getMerchantId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.getId());
            m.put("orderNo", o.getOrderNo());
            m.put("storeName", store == null ? "" : store.getStoreName());
            m.put("storeAddress", store == null ? "" : store.getAddress());
            m.put("addressSnapshot", o.getAddressSnapshot());
            m.put("payAmount", o.getPayAmount());
            result.add(m);
        }
        return result;
    }

    /**
     * 抢单：先抢卡（乐观锁署名）→ 再走状态机 CAS 跟随。
     * 0 行 = 手慢了：正常业务结果，不是异常、不需要补偿——与关单"输了直接放弃"同一待遇观。
     */
    @Transactional(rollbackFor = Exception.class)
    public void grab(Long orderId, Long riderId) {
        OrderSnapshot order = orderQueryApi.getOrder(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
        }

        // 第一道卡：只有"待接单"的池记录才允许署名——影响行数就是胜负判定
        UserBrief rider = userQueryApi.getRider(riderId);
        int rows = deliveryOrderMapper.claimPool(orderId, riderId,
                rider == null ? "" : rider.getNickname(),
                rider == null ? "" : rider.getPhone());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.ORDER_STATE_ILLEGAL.getCode(), "手慢了，该单已被其他骑手抢走");
        }

        // 第二道卡：orders 状态 CAS 跟随（source of truth）；输了抛错整体回滚（署名一并撤销）
        boolean won = orderStateApi.transitionIfStatus(orderId,
                OrderStatusMirror.READY.getCode(), OrderStatusMirror.DELIVERING.getCode(),
                OperatorTypeMirror.RIDER.getCode(), riderId, "骑手抢单");
        if (!won) {
            log.error("[抢单] 配送单已署名但订单状态 CAS 落败（理论不可达，整体回滚）：orderId={} riderId={}", orderId, riderId);
            throw new BusinessException(ErrorCode.ORDER_STATE_ILLEGAL.getCode(), "订单状态已变化，抢单未成功");
        }
    }

    /**
     * 进行中配送：我抢到的、还没送达的（配送状态 = 已接单/已取餐/配送中 三种）。
     */
    public List<Map<String, Object>> deliveries(Long riderId) {
        List<DeliveryOrder> deliveries = deliveryOrderMapper.selectList(Wrappers.<DeliveryOrder>lambdaQuery()
                .eq(DeliveryOrder::getRiderId, riderId)
                .in(DeliveryOrder::getStatus,
                        DeliveryStatus.CLAIMED.getCode(),
                        DeliveryStatus.PICKED_UP.getCode(),
                        DeliveryStatus.DELIVERING.getCode())
                .orderByDesc(DeliveryOrder::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (DeliveryOrder d : deliveries) {
            OrderSnapshot order = orderQueryApi.getOrder(d.getOrderId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("deliveryId", d.getId());
            m.put("orderId", d.getOrderId());
            m.put("orderNo", order == null ? "" : order.getOrderNo());
            m.put("payAmount", order == null ? 0 : order.getPayAmount());
            m.put("pickupAddress", d.getPickupAddress());
            m.put("receiveAddress", d.getReceiveAddress());
            m.put("dispatchTime", d.getDispatchTime() == null ? "" : d.getDispatchTime().toString());
            result.add(m);
        }
        return result;
    }

    /**
     * 送达确认：delivery 已送达 + orders 3→4 已完成。
     * 归属校验在前：不是你抢的单，一个字节都改不了。
     */
    @Transactional
    public void finish(Long orderId, Long riderId) {
        DeliveryOrder delivery = deliveryOrderMapper.selectOne(Wrappers.<DeliveryOrder>lambdaQuery()
                .eq(DeliveryOrder::getOrderId, orderId)
                .eq(DeliveryOrder::getRiderId, riderId)
                .orderByDesc(DeliveryOrder::getId));
        if (delivery == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "该单不是你抢的");
        }
        delivery.setStatus(DeliveryStatus.FINISHED.getCode());
        delivery.setFinishTime(LocalDateTime.now());
        deliveryOrderMapper.updateById(delivery);
        orderStateApi.transition(orderId, OrderStatusMirror.COMPLETED.getCode(),
                OperatorTypeMirror.RIDER.getCode(), riderId, "骑手送达");
    }

    /**
     * 我的收入：已完成配送单数 + 金额合计（已完成订单里属于我的那部分）。
     */
    public Map<String, Object> income(Long riderId) {
        List<Long> myOrderIds = deliveryOrderMapper.selectList(Wrappers.<DeliveryOrder>lambdaQuery()
                .eq(DeliveryOrder::getRiderId, riderId)
                .eq(DeliveryOrder::getStatus, DeliveryStatus.FINISHED.getCode()))
                .stream().map(DeliveryOrder::getOrderId).toList();
        long total = orderQueryApi.getOrders(myOrderIds).stream().mapToLong(OrderSnapshot::getPayAmount).sum();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("finishedCount", myOrderIds.size());
        data.put("totalAmount", total);
        return data;
    }
}
