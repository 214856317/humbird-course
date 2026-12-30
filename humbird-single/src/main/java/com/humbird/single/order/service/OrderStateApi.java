package com.humbird.single.order.service;

/**
 * 订单状态流转契约：全系统唯一允许改 orders.status 的地方是 OrderFlowService（ADR-05），
 * 其他域要改订单状态，只能从这里过——拆分后它升格为 order-service 的内部 API（/internal/**）。
 * 契约与 OrderFlowService 同签名（含 operatorType）：实现是纯透传，不夹带任何翻译逻辑。
 */
public interface OrderStateApi {

    /** 状态流转：当前状态由状态机校验，非法流转抛 BusinessException */
    void transition(Long orderId, int toStatus, int operatorType, Long operatorId, String remark);

    /** CAS 流转：从 fromStatus 到 toStatus，返回是否抢到（false = 状态已被别人改走或本就不合法） */
    boolean transitionIfStatus(Long orderId, int fromStatus, int toStatus, int operatorType, Long operatorId, String remark);

    /**
     * 标记已支付：流转到 PAID 并回写 pay_time（同一事务，粘连点 2 的契约解法）。
     * payTime 是支付域的事实（回调到达时刻），由支付域传入——订单域不猜。
     * 非法流转（如订单已取消）抛 4002，调用方（PayService）捕获后按幂等/差错定性。
     */
    void markPaid(Long orderId, java.time.LocalDateTime payTime);
}
