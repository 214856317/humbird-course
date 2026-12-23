package com.humbird.single.order.controller;

import com.humbird.common.result.R;
import com.humbird.single.auth.RequireRole;
import com.humbird.single.auth.UserContext;
import com.humbird.single.order.dto.CreateOrderRequest;
import com.humbird.single.order.service.OrderService;
import com.humbird.single.order.service.OrderTokenService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 订单接口：Controller 只做三件事——收参数、@Valid 挡格式、调 Service、包 R。
 * 控制器里看不到任何一个 mapper：查询也是业务（归属过滤、读模型拼装），一律收进 OrderService。
 * 状态变更一律走 OrderFlowService.transition；下单/取消的业务编排在 OrderService。
 * 注意没有 pay 接口：支付唯一入口是支付网关回调（pay 域），点按钮直接改状态的路已经焊死。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderTokenService tokenService;

    public OrderController(OrderService orderService, OrderTokenService tokenService) {
        this.orderService = orderService;
        this.tokenService = tokenService;
    }

    /** 下单幂等令牌：一次性通行证，下单请求体必须携带。 */
    @GetMapping("/token")
    @RequireRole("user")
    public R<String> token() {
        return R.ok(tokenService.issue(UserContext.get()));
    }

    /** 创建订单：入参在 Controller 层用 @Valid 挡住，业务校验与编排在 Service 层。 */
    @PostMapping
    @RequireRole("user")
    public R<Long> create(@Valid @RequestBody CreateOrderRequest req) {
        return R.ok(orderService.create(req, UserContext.get()));
    }

    /** 取消订单：Service 编排（状态机 + 释放库存同一事务），Controller 只收参数包返回。 */
    @PostMapping("/{id}/cancel")
    @RequireRole("user")
    public R<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id, UserContext.get());
        return R.ok();
    }

    /** 我的订单：分页版，Service 里钳制 pageSize ≤20（防变相全量）。 */
    @GetMapping("/my")
    @RequireRole("user")
    public R<Map<String, Object>> my(@RequestParam(defaultValue = "1") Integer pageNo,
                                     @RequestParam(defaultValue = "10") Integer pageSize) {
        return R.ok(orderService.myOrders(pageNo, pageSize, UserContext.get()));
    }

    /** 流转轨迹：谁在何时把单从什么状态改成了什么状态（order_state_log 正序）。 */
    @GetMapping("/{id}/flow")
    @RequireRole("user")
    public R<List<Map<String, Object>>> flow(@PathVariable Long id) {
        return R.ok(orderService.flow(id, UserContext.get()));
    }
}
