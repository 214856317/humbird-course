package com.humbird.single.pay.gateway;

import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.pay.util.PaySignUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟支付网关：把真实网关的形态造出来——统一下单发凭证、收银台按单收款、异步回调商户。
 * 边界感：它"像"外部系统，只是物理上跑在同一个进程里（统一下单是进程内调用；
 * 生产换成对接微信/支付宝的 SDK，调用形态变 HTTP，但"带签名调网关"一点不能少），商户侧代码一行不用动。
 * notify=false 的口子是故意留的：演示"回调丢失"——用户侧的钱付了、商户侧不知道，逼出兜底查询。
 */
@Slf4j
@Component
public class MockPayGateway {

    @Value("${pay.merchant-key}")
    private String merchantKey;

    @Value("${pay.notify-url}")
    private String notifyUrl;

    /** 网关侧单据表（演示用内存 Map）：收银台凭证 → 单据。金额在下单时固化，收款与回调都以此为准。 */
    private final Map<String, GatewayOrder> orders = new ConcurrentHashMap<>();

    /** 网关侧单据：真实网关里这是它的订单库，收银台凭证（prepay 思想）只是这张单的引用句柄 */
    @Data
    public static class GatewayOrder {
        private String payNo;
        private String orderNo;
        private long amountFen;
        private boolean paid;
    }

    /**
     * 统一下单：商户带签名来下单 → 网关验签 → 固化单据金额 → 下发收银台凭证。
     * 两个教学点：
     * ① 调外部系统的每个入口都要验签——商户调网关也一样，签名不过直接拒单；
     * ② 收多少钱由网关单据说了算（下单时固化）——商户说改就改那还叫什么网关，回调金额以此为准。
     */
    public String unifiedOrder(String payNo, String orderNo, long amountFen, String sign) {
        TreeMap<String, String> params = new TreeMap<>();
        params.put("payNo", payNo);
        params.put("orderNo", orderNo);
        params.put("amount", String.valueOf(amountFen));
        if (!PaySignUtil.verify(params, sign, merchantKey)) {
            log.warn("[模拟网关] 统一下单验签失败，拒单：payNo={}", payNo);
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        GatewayOrder order = new GatewayOrder();
        order.setPayNo(payNo);
        order.setOrderNo(orderNo);
        order.setAmountFen(amountFen);
        String cashierToken = UUID.randomUUID().toString();
        orders.put(cashierToken, order);
        log.info("[模拟网关] 统一下单成功：payNo={} amount={}分，收银台凭证已下发", payNo, amountFen);
        return cashierToken;
    }

    /**
     * 收银台"确认支付"：按凭证找到网关单据收款（幂等：已收款直接返回），
     * 异步延迟回调商户——回调金额取单据固化金额，不是谁临时传的；
     * 商户未应答 success 时按退避重试（模拟 3 次退避），收不到应答的"重发"就是重复回调的来源。
     */
    public void confirmPaid(String cashierToken, boolean notify) {
        GatewayOrder order = requireOrder(cashierToken);
        if (order.isPaid()) {
            return; // 已收款，确认动作幂等
        }
        order.setPaid(true);
        Thread worker = new Thread(() -> {
            if (!notify) {
                log.info("[模拟网关] payNo={} 已按单据金额 {} 分收款，本次演示回调丢失——商户侧将等不到通知",
                        order.getPayNo(), order.getAmountFen());
                return;
            }
            try {
                Thread.sleep(2000); // 模拟网关异步处理，给"回调是另一条请求"留出体感
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            Map<String, String> params = new TreeMap<>();
            params.put("payNo", order.getPayNo());
            params.put("orderNo", order.getOrderNo());
            params.put("amount", String.valueOf(order.getAmountFen()));
            params.put("status", "1");
            Map<String, String> body = new HashMap<>(params);
            body.put("sign", PaySignUtil.sign(params, merchantKey));
            // 退避重发：收不到 success 就按间隔重试——这就是"回调为什么会重复"的机制根源，
            // 商户侧的幂等防线是被这个协议逼出来的（真实网关退避更长：15s/15s/30s/3m/10m…）
            String response = null;
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    response = RestClient.create().post()
                            .uri(notifyUrl)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(body)
                            .retrieve()
                            .body(String.class);
                } catch (Exception e) {
                    log.warn("[模拟网关] 第 {} 次回调失败 payNo={}，按退避策略重试", attempt, order.getPayNo());
                    response = null;
                }
                if ("success".equals(response)) {
                    break;
                }
                if (attempt < 3) {
                    try {
                        Thread.sleep(attempt * 1000L); // 退避：第 1 次 1 秒、第 2 次 2 秒
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            log.info("[模拟网关] 回调完成 payNo={}，商户应答：{}", order.getPayNo(), response);
        }, "mock-gateway-notify");
        worker.setDaemon(true);
        worker.start();
    }

    private GatewayOrder requireOrder(String cashierToken) {
        GatewayOrder order = orders.get(cashierToken);
        if (order == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID);
        }
        return order;
    }
}
