package com.humbird.fulfillment.rider.controller;

import com.humbird.common.auth.RequireRole;
import com.humbird.common.auth.UserContext;
import com.humbird.common.result.R;
import com.humbird.fulfillment.rider.service.RiderOrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 骑手端接口（2A-04 从单体迁入）：抢单大厅 / 抢单 / 进行中配送 / 送达 / 收入。
 * 分层纪律不变：控制器只做鉴权与转发，数据访问与业务编排一律在 service。
 * 鉴权变了：身份是网关验签后写入的请求头（IdentityInterceptor 还原 + 裁决 @RequireRole），
 * 本服务不解析 JWT——注解和 UserContext 都来自 common。
 */
@RestController
@RequestMapping("/api/rider")
public class RiderController {

    private final RiderOrderService riderOrderService;

    public RiderController(RiderOrderService riderOrderService) {
        this.riderOrderService = riderOrderService;
    }

    /** 抢单大厅：池里待接单的单（快照拼店名地址，死记录由 service 过滤）。 */
    @GetMapping("/pool")
    @RequireRole("rider")
    public R<List<Map<String, Object>>> pool() {
        return R.ok(riderOrderService.pool());
    }

    /** 抢单：乐观锁署名（第一道卡）+ orders CAS 跟随（第二道卡），两道卡同事务。 */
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
