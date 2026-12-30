package com.humbird.single.order.service;

import com.humbird.single.order.dto.OrderItemSnapshot;
import com.humbird.single.order.dto.OrderSnapshot;

import java.util.List;
import java.util.Map;

/**
 * 订单只读查询契约：其他域要"看一眼订单"，从这里拿快照，不许摸 OrderMapper / OrderItemMapper。
 * 数据 owner 是订单域，接口立在订单域——骑手抢单大厅、支付回调金额校验、商家订单列表用的都是它。
 */
public interface OrderQueryApi {

    /** 按订单 ID 查单个订单快照，不存在返回 null */
    OrderSnapshot getOrder(Long orderId);

    /** 按订单号查单个订单快照（支付域按网关回传的 orderNo 反查），不存在返回 null */
    OrderSnapshot getByOrderNo(String orderNo);

    /** 批量查订单快照（骑手收入汇总用），保持入参顺序无保证 */
    List<OrderSnapshot> getOrders(List<Long> orderIds);

    /** 查订单的明细快照列表（简易版一单一明细，通常只有一条） */
    List<OrderItemSnapshot> getItems(Long orderId);

    /** 商家侧订单列表：按门店过滤、可选状态过滤，按订单 ID 倒序（本店订单页用） */
    List<OrderSnapshot> listByMerchant(Long merchantId, Integer status);

    /** 商家侧各状态订单计数：只返回有订单的状态（补 0 由调用方按状态轴补齐），工作台用 */
    Map<Integer, Long> countByStatusForMerchant(Long merchantId);
}
