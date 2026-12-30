package com.humbird.single.pay.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.merchant.dto.MerchantBrief;
import com.humbird.single.merchant.service.MerchantQueryApi;
import com.humbird.single.order.dto.OrderSnapshot;
import com.humbird.single.pay.entity.PaymentRecord;
import com.humbird.single.order.enums.OrderStatus;
import com.humbird.single.pay.enums.PayStatus;
import com.humbird.single.pay.mapper.PaymentRecordMapper;
import com.humbird.single.order.service.OrderNoGenerator;
import com.humbird.single.order.service.OrderQueryApi;
import com.humbird.single.order.service.OrderStateApi;
import com.humbird.single.pay.dto.PayNotifyRequest;
import com.humbird.single.pay.gateway.MockPayGateway;
import com.humbird.single.pay.util.PaySignUtil;
import com.humbird.single.ws.OrderNotifyApi;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * 支付链路编排：create 建流水 + 调网关统一下单 → 收银台收款 → notify 回调三防线（验签/金额/幂等）→ 状态联动。
 * 纪律：回调是唯一允许 0→1 的入口（旧"点按钮即支付"已下线）；
 * 流水表是"钱的账"，订单表是"单的账"，联动就是让两本账对上。
 * 域边界（粘连点 2 收口后）：订单一律经 OrderQueryApi 拿快照；改状态只能走 OrderStateApi.markPaid
 * （payTime 是支付域的事实，由这里传给订单域落库）；推送走 OrderNotifyApi，不摸任何别域 Mapper。
 */
@Slf4j
@Service
public class PayService {

    /** 商户密钥：与网关侧一致（演示同进程共钥；真实环境商户密钥只存在我们这边，网关另持私钥——RSA2 延伸专题再讲） */
    @Value("${pay.merchant-key}")
    private String merchantKey;

    private final PaymentRecordMapper paymentRecordMapper;
    private final OrderQueryApi orderQueryApi;
    private final OrderStateApi orderStateApi;
    private final OrderNoGenerator orderNoGenerator;
    private final MockPayGateway mockPayGateway;
    private final MerchantQueryApi merchantQueryApi;
    private final OrderNotifyApi orderNotifyApi;

    public PayService(PaymentRecordMapper paymentRecordMapper, OrderQueryApi orderQueryApi,
                      OrderStateApi orderStateApi, OrderNoGenerator orderNoGenerator,
                      MockPayGateway mockPayGateway, MerchantQueryApi merchantQueryApi,
                      OrderNotifyApi orderNotifyApi) {
        this.paymentRecordMapper = paymentRecordMapper;
        this.orderQueryApi = orderQueryApi;
        this.orderStateApi = orderStateApi;
        this.orderNoGenerator = orderNoGenerator;
        this.mockPayGateway = mockPayGateway;
        this.merchantQueryApi = merchantQueryApi;
        this.orderNotifyApi = orderNotifyApi;
    }

    /**
     * 创建支付：校验订单归属与状态 → 复用在途流水或新建 status=0 流水
     * → 带签名调网关统一下单 → 返回收银台参数（payNo + 金额 + 网关下发的收银台凭证）。
     * 复用在途：同笔订单反复点"去支付"不生成新流水，一个订单同一时刻至多一条"处理中"。
     * 收银台凭证是网关发的（prepay 思想）——前端唤起的是网关的窗口，不是我们的页面。
     */
    public Map<String, Object> create(Long orderId, Long userId) {
        OrderSnapshot order = orderQueryApi.getOrder(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
        }
        if (!order.getStatus().equals(OrderStatus.WAIT_PAY.getCode())) {
            throw new BusinessException(ErrorCode.ORDER_STATE_ILLEGAL);
        }
        PaymentRecord record = paymentRecordMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getOrderNo, order.getOrderNo())
                .eq(PaymentRecord::getStatus, PayStatus.PROCESSING.getCode())
                .last("LIMIT 1"));
        if (record == null) {
            record = new PaymentRecord();
            record.setPayNo(orderNoGenerator.next("PF"));
            record.setOrderNo(order.getOrderNo());
            record.setAmount(order.getPayAmount());
            record.setChannel(1);
            record.setStatus(PayStatus.PROCESSING.getCode());
            try {
                paymentRecordMapper.insert(record);
            } catch (DuplicateKeyException e) {
                // 并发兜底：唯一索引 uk_order_pending（见 §4.12）保证"一个订单至多一条处理中"，
                // 两个请求同时插入只有一条成功，输的一方改查复用——check-then-act 的洞由数据库兜住
                record = paymentRecordMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                        .eq(PaymentRecord::getOrderNo, order.getOrderNo())
                        .eq(PaymentRecord::getStatus, PayStatus.PROCESSING.getCode())
                        .last("LIMIT 1"));
                if (record == null) {
                    throw e;
                }
            }
        }
        // 带签名调网关统一下单（生产这里是 HTTP/SDK 调用，签名同样必须带）：
        // 网关验签 → 固化单据金额 → 下发收银台凭证
        TreeMap<String, String> params = new TreeMap<>();
        params.put("payNo", record.getPayNo());
        params.put("orderNo", record.getOrderNo());
        params.put("amount", String.valueOf(record.getAmount()));
        String cashierToken = mockPayGateway.unifiedOrder(record.getPayNo(), record.getOrderNo(),
                record.getAmount(), PaySignUtil.sign(params, merchantKey));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("payNo", record.getPayNo());
        data.put("amount", record.getAmount());
        data.put("cashierToken", cashierToken);
        return data;
    }

    /** 支付状态查询：回调丢失时前端轮询的兜底入口。 */
    public PaymentRecord status(String payNo, Long userId) {
        PaymentRecord record = requireRecord(payNo);
        OrderSnapshot order = orderQueryApi.getByOrderNo(record.getOrderNo());
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
        }
        return record;
    }

    /**
     * 回调三防线，顺序不能换：
     * ① 验签——先确认"这是网关说的"，再谈业务；伪造请求一个业务字段都不该看；
     * ② 金额校验——签名合法只能证明"参数没被中途篡改"，证明不了"参数本身是对的"；
     *    回调金额与订单实付金额逐分比对（网关单据固化了金额，正常回调必与订单一致）；
     *    已成功的流水不允许被翻成失败（防"成功后被错杀"）：应答 fail 但不动账，留人工排查；
     * ③ 幂等——网关收不到 success 会重发，重复通知直接应答 success 不再联动；
     * 并发兜底：两个回调同时过 ③ 时，第二个的 0→1 被状态机挡（4002）——捕获后先查订单现状态定性：
     * 已是"已支付"= 并发回调已被处理，按幂等吸收；否则（如订单已取消）= 钱付了单没成，
     * 流水保持处理中、留差错日志，交给对账/人工——差错不遮掩。
     * @return true=应答 success，false=应答 fail（网关会按退避策略重发）
     */
    public boolean handleNotify(PayNotifyRequest req) {
        // ① 验签
        TreeMap<String, String> params = new TreeMap<>();
        params.put("payNo", req.getPayNo());
        params.put("orderNo", req.getOrderNo());
        params.put("amount", String.valueOf(req.getAmount()));
        params.put("status", String.valueOf(req.getStatus()));
        if (!PaySignUtil.verify(params, req.getSign(), merchantKey)) {
            log.warn("[支付回调] 验签失败，疑似伪造请求：payNo={} orderNo={}", req.getPayNo(), req.getOrderNo());
            return false;
        }
        PaymentRecord record = paymentRecordMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getPayNo, req.getPayNo())
                .last("LIMIT 1"));
        if (record == null) {
            log.warn("[支付回调] 流水不存在：payNo={}", req.getPayNo());
            return false;
        }
        // ② 金额校验：回调金额与订单实付金额逐分比对
        OrderSnapshot order = orderQueryApi.getByOrderNo(record.getOrderNo());
        if (order == null || !req.getAmount().equals(order.getPayAmount())) {
            // 已成功的流水不允许被翻成失败：应答 fail 让网关重发核验，但账不动，留人工排查
            if (record.getStatus() == PayStatus.SUCCESS.getCode()) {
                log.error("[支付回调] 金额不一致但流水已成功，不动账留排查：payNo={}", req.getPayNo());
                return false;
            }
            log.error("[支付回调] 金额不一致（{} vs 订单 {}），疑似篡改或 bug：payNo={}",
                    req.getAmount(), order == null ? "?" : order.getPayAmount(), req.getPayNo());
            record.setStatus(PayStatus.FAILED.getCode());
            paymentRecordMapper.updateById(record);
            return false;
        }
        // ③ 幂等快路：流水已成功，重复通知直接忽略
        if (record.getStatus() == PayStatus.SUCCESS.getCode()) {
            log.info("[支付回调] 重复通知，已忽略：payNo={}", req.getPayNo());
            return true;
        }
        // ④ 状态联动：回调是唯一 0→1 入口。markPaid = 状态机流转 + 回写 pay_time（同一事务，
        // 都在订单域内完成——pay 域不再直写 orders 表）；操作者=系统（OperatorType.SYSTEM）
        try {
            orderStateApi.markPaid(order.getId(), LocalDateTime.now());
        } catch (BusinessException e) {
            // 状态机拒绝：先查订单现状态再定性，不能一刀切当幂等——
            // 已是"已支付"= 并发回调已被处理，按幂等吸收；否则（如订单已取消）= 收款成功但单没成，差错留对账
            OrderSnapshot current = orderQueryApi.getOrder(order.getId());
            if (current != null && current.getStatus().equals(OrderStatus.PAID.getCode())) {
                log.info("[支付回调] 状态机拒绝（并发回调已被处理），按幂等应答：payNo={}", req.getPayNo());
            } else {
                log.error("[支付回调] 差错：收款成功但订单已非待支付（现状态 {}），流水保持处理中，留待对账/人工：payNo={}",
                        current == null ? "?" : current.getStatus(), req.getPayNo());
                return true; // 应答 success 停止网关重发；差错不遮掩，交给对账
            }
        }
        record.setStatus(PayStatus.SUCCESS.getCode());
        record.setCallbackTime(LocalDateTime.now());
        paymentRecordMapper.updateById(record);

        // 推送商家：店铺归属查商家域契约（拿绑定账号 userId），推送走 ws 域契约——
        // 支付只负责"把钱的事说出去"，不认识任何别域的 Mapper
        MerchantBrief merchant = merchantQueryApi.getMerchant(order.getMerchantId());
        if (merchant != null && merchant.getUserId() != null) {
            orderNotifyApi.notifyNewOrder(merchant.getUserId(), order.getId(),
                    order.getOrderNo(), order.getPayAmount());
        }

        log.info("[支付回调] 支付成功：payNo={} orderNo={} amount={}分", req.getPayNo(), req.getOrderNo(), req.getAmount());
        return true;
    }

    private PaymentRecord requireRecord(String payNo) {
        if (payNo == null || payNo.isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID);
        }
        PaymentRecord record = paymentRecordMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getPayNo, payNo)
                .last("LIMIT 1"));
        if (record == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID);
        }
        return record;
    }
}
