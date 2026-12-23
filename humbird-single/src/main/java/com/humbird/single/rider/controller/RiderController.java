package com.humbird.single.rider.controller;

import com.humbird.common.result.R;
import com.humbird.single.auth.RequireRole;
import com.humbird.single.auth.UserContext;
import com.humbird.single.rider.service.RiderOrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 骑手端接口（1B-08 正题：乐观锁抢单 + WebSocket 推送伏笔）。
 * 分层纪律：控制器只做鉴权与转发，数据访问与业务编排一律在 service——
 * 抢单大厅/配送列表/收入这些"查询接口"同样收进 RiderOrderService，
 * 控制器里看不到任何一个 mapper。
 */
@RestController
@RequestMapping("/api/rider")
public class RiderController {

    private final RiderOrderService riderOrderService;

    public RiderController(RiderOrderService riderOrderService) {
        this.riderOrderService = riderOrderService;
    }

    /** 抢单大厅：已出餐待取餐的订单（service 内按订单状态机口径过滤）。 */
    @GetMapping("/pool")
    @RequireRole("rider")
    public R<List<Map<String, Object>>> pool() {
        return R.ok(riderOrderService.pool());
    }

    /**
     * 抢单：乐观锁署名（第一道卡）+ orders CAS 跟随（第二道卡），两道卡同事务。
     * 并发两骑手恰有一个成功：后到者收到"手慢了"，不是 500，是正常业务结果。
     */
    @PostMapping("/orders/{id}/grab")
    @RequireRole("rider")
    public R<Void> grab(@PathVariable Long id) {
        riderOrderService.grab(id, UserContext.get());
        return R.ok();
    }

    /** 进行中配送：我抢到的、还没送达的。 */
    @GetMapping("/deliveries")
    @RequireRole("rider")
    public R<List<Map<String, Object>>> deliveries() {
        return R.ok(riderOrderService.deliveries(UserContext.get()));
    }

    /** 送达：delivery 已送达 + 订单 3 → 4 已完成。 */
    @PostMapping("/deliveries/{orderId}/finish")
    @RequireRole("rider")
    public R<Void> finish(@PathVariable Long orderId) {
        riderOrderService.finish(orderId, UserContext.get());
        return R.ok();
    }

    /** 我的收入：已完成配送单数 + 金额合计。 */
    @GetMapping("/income")
    @RequireRole("rider")
    public R<Map<String, Object>> income() {
        return R.ok(riderOrderService.income(UserContext.get()));
    }
}
