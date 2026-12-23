package com.humbird.single.pay.controller;

import com.humbird.common.result.R;
import com.humbird.single.auth.RequireRole;
import com.humbird.single.auth.UserContext;
import com.humbird.single.order.entity.PaymentRecord;
import com.humbird.single.order.enums.PayStatus;
import com.humbird.single.pay.dto.PayNotifyRequest;
import com.humbird.single.pay.service.PayService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 支付接口分两类，信任模型完全不同：
 * /create、/status 面向用户——登录态 + @RequireRole，和其它业务接口一样；
 * /notify 面向网关——没有登录态，靠验签证明"请求来自网关"（放行清单 + 签名，双保险缺一不可）。
 * 收银台确认接口不在本控制器：它在网关域 MockGatewayController——真实系统里收银台是网关的页面，
 * 用户在网关自己的会话里确认支付，商户系统没有这个入口。
 * notify 的应答不是 R 包装，是网关协议明文 success/fail——应答格式由协议定，不由我们的返回体规范定。
 * 收银台凭证（cashierToken）是网关统一下单下发的，前端拿它唤起网关的窗口——支付动作直接打给网关。
 */
@RestController
@RequestMapping("/api/pay")
public class PayController {

    private final PayService payService;

    public PayController(PayService payService) {
        this.payService = payService;
    }

    /** 创建支付：建流水 + 调网关统一下单，返回收银台参数（payNo + 金额 + 网关凭证）；同一订单复用在途流水。 */
    @PostMapping("/create")
    @RequireRole("user")
    public R<Map<String, Object>> create(@RequestParam Long orderId) {
        return R.ok(payService.create(orderId, UserContext.get()));
    }

    /** 支付状态查询：回调丢失时前端轮询的兜底入口。 */
    @GetMapping("/status")
    @RequireRole("user")
    public R<Map<String, Object>> status(@RequestParam String payNo) {
        PaymentRecord record = payService.status(payNo, UserContext.get());
        return R.ok(Map.of(
                "payNo", record.getPayNo(),
                "payStatus", record.getStatus(),
                "payStatusText", PayStatus.textOf(record.getStatus())));
    }

    /** 网关回调：应答是协议明文，网关收到 success 才停止重发。 */
    @PostMapping("/notify")
    public String notify(@RequestBody PayNotifyRequest req) {
        return payService.handleNotify(req) ? "success" : "fail";
    }
}
