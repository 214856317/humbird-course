package com.humbird.single.controller;

import com.humbird.common.api.OrderQueryApi;
import com.humbird.common.api.OrderStateApi;
import com.humbird.common.api.dto.OrderSnapshot;
import com.humbird.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/internal/orders")
public class InternalOrderController {

    private final OrderQueryApi orderQueryApi;
    private final OrderStateApi orderStateApi;

    public InternalOrderController(OrderQueryApi orderQueryApi, OrderStateApi orderStateApi) {
        this.orderQueryApi = orderQueryApi;
        this.orderStateApi = orderStateApi;
    }

    /** 订单快照：大厅过滤 / 配送列表 / 收入合计，查不到返回 null（调用方自行判断） */
    @GetMapping("/{id}")
    public R<OrderSnapshot> get(@PathVariable Long id) {
        return R.ok(orderQueryApi.getOrder(id));
    }

    /** 批量快照：骑手收入汇总 */
    @GetMapping
    public R<List<OrderSnapshot>> batch(@RequestParam String ids) {
        List<Long> idList = java.util.Arrays.stream(ids.split(","))
                .map(Long::valueOf).toList();
        return R.ok(orderQueryApi.getOrders(idList));
    }

    /** 无条件流转（状态机校验合法性）：骑手送达 3→4 用 */
    @PostMapping("/{id}/transition")
    public R<Void> transition(@PathVariable Long id, @RequestBody TransitionReq req) {
        orderStateApi.transition(id, req.toStatus(), req.operatorType(),
                req.operatorId(), req.remark());
        return R.ok();
    }

    /** CAS 流转：期望状态匹配才更新。幂等，重复执行只是多几次"不匹配"，没副作用 */
    @PostMapping("/{id}/transition-cas")
    public R<Boolean> transitionCas(@PathVariable Long id, @RequestBody TransitionReq req) {
        return R.ok(orderStateApi.transitionIfStatus(id, req.fromStatus(), req.toStatus(),
                req.operatorType(), req.operatorId(), req.remark()));
    }

    public record TransitionReq(Integer fromStatus, Integer toStatus,
                                Integer operatorType, Long operatorId, String remark) {
    }

}
