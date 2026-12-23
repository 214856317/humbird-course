package com.humbird.single.order.enums;

import java.util.Map;
import java.util.Set;

/**
 * 订单状态机（ADR-05）：9 态集中定义 + 合法流转表。
 * 三条纪律：
 * ① 状态码只在此处定义，业务代码禁止裸写数字；
 * ② 状态变更只走 OrderFlowService.transition，合法性由 canTransitTo 查表回答；
 * ③ 每次变更落 order_state_log 留痕。
 * 枚举顺序按生命周期排列，code 保持历史码值不迁移（枚举顺序与存储码值解耦）。
 */
public enum OrderStatus {

    WAIT_PAY(0, "待支付"),
    PAID(1, "已支付"),
    ACCEPTED(2, "商家接单"),
    READY(8, "已出餐待取餐"),
    DELIVERING(3, "配送中"),
    COMPLETED(4, "已完成"),
    CANCELLED(5, "已取消"),
    REFUNDING(6, "退款中"),
    REFUNDED(7, "已退款");

    private final int code;
    private final String text;

    OrderStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /**
     * 合法流转表：key = from，value = 允许的 to 集合。一条边一处，9 条边一条不多。
     * COMPLETED / CANCELLED / REFUNDED 不出现在 key 里 = 终态，没有出边。
     */
    private static final Map<Integer, Set<Integer>> TRANSITIONS = Map.of(
            WAIT_PAY.code,   Set.of(PAID.code, CANCELLED.code),       // 支付 / 待支付取消
            PAID.code,       Set.of(ACCEPTED.code, REFUNDING.code),   // 接单 / 申请退款（预留）
            ACCEPTED.code,   Set.of(READY.code),                      // 出餐
            READY.code,      Set.of(DELIVERING.code),                 // 骑手抢单
            DELIVERING.code, Set.of(COMPLETED.code),                  // 送达
            REFUNDING.code,  Set.of(REFUNDED.code, PAID.code)         // 退款通过 / 驳回回到已支付（预留）
    );

    /** from 能不能流转到 to——全系统唯一的合法性入口 */
    public static boolean canTransitTo(int from, int to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    /** 码值 → 文案：列表接口直接返回 statusText，前端不再各自翻译 */
    public static String textOf(int code) {
        for (OrderStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知状态(" + code + ")";
    }
}