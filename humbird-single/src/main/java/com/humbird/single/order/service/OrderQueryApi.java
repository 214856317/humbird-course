package com.humbird.single.order.service;

import com.humbird.single.order.dto.OrderSnapshot;

import java.util.List;

/**
 * 订单只读查询契约：其他域要"看一眼订单"，从这里拿快照，不许摸 OrderMapper。
 * 数据 owner 是订单域，接口立在订单域——骑手大厅/进行中配送/收入查询用的就是它。
 */
public interface OrderQueryApi {

    /** 按订单号查单个订单快照，不存在返回 null */
    OrderSnapshot getOrder(Long orderId);

    /** 批量查订单快照（骑手收入汇总用），保持入参顺序无保证 */
    List<OrderSnapshot> getOrders(List<Long> orderIds);
}
