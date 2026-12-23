package com.humbird.single.pay.gateway;

import com.humbird.common.result.R;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 【网关域控制器】收银台"确认支付"入口——物理上借住在本应用，逻辑上属于网关。
 * 真实系统里这个接口不存在：用户在网关自己的页面/会话里确认支付（微信收银台、支付宝收银台，
 * 用户登录的是网关的域名），商户系统看不到也不该有这个入口。
 * 模拟环境单进程装不下两个系统，只能用独立控制器把边界画出来：
 * 它不在商户的 PayController 里、不经过商户的 PayService，也没有登录态（放行清单放行）。
 */
@RestController
@RequestMapping("/api/pay/gateway")
public class MockGatewayController {

    private final MockPayGateway mockPayGateway;

    public MockGatewayController(MockPayGateway mockPayGateway) {
        this.mockPayGateway = mockPayGateway;
    }

    /** 收银台"确认支付"按钮：凭网关凭证收款（幂等：已收款直接返回）；notify=false 用于演示回调丢失。 */
    @PostMapping("/confirm")
    public R<Void> confirm(@RequestParam String cashierToken,
                           @RequestParam(defaultValue = "true") boolean notify) {
        mockPayGateway.confirmPaid(cashierToken, notify);
        return R.ok();
    }
}
