package com.humbird.single.admin;

import com.humbird.common.result.R;
import com.humbird.single.auth.RequireRole;
import com.humbird.single.auth.UserContext;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.user.dto.GrantRoleRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * 平台运营接口：用户管理 + 角色授予/回收 + 商家审核 + 平台看板。
 * 分层纪律：控制器只做鉴权与转发——数据访问与业务编排一律在 AdminUserService，
 * 控制器里看不到任何一个 mapper。
 * password 永不出库——service 返回前已显式剔除，凭代码纪律不靠自觉。
 *
 * 【域边界定位】本控制器属于独立 admin 聚合层（与 AdminUserService 同包）：
 * 管理后台天然跨 user / merchant / order / rider 四域，拆分时不并入任何单一服务，
 * 由独立的 admin 聚合服务（或网关聚合）承接。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    /** 用户列表（含每个用户的角色编码集合），运营管理页一屏看全。 */
    @GetMapping("/users")
    @RequireRole("admin")
    public R<List<Map<String, Object>>> users() {
        return R.ok(adminUserService.users());
    }

    /** 授予角色：uk_user_role 唯一键兜底幂等（权限是数据）。 */
    @PostMapping("/users/{userId}/roles")
    @RequireRole("admin")
    public R<Void> grantRole(@PathVariable Long userId, @RequestBody GrantRoleRequest req) {
        adminUserService.grantRole(userId, req.getRoleCode());
        return R.ok();
    }

    /** 回收角色：回收 admin 自己的角色后下一次请求即 1003（权限即时生效）。 */
    @DeleteMapping("/users/{userId}/roles/{roleCode}")
    @RequireRole("admin")
    public R<Void> revokeRole(@PathVariable Long userId, @PathVariable String roleCode) {
        adminUserService.revokeRole(userId, roleCode);
        return R.ok();
    }

    /** 用户启停：status 1 正常 / 0 禁用（禁用后登录与刷新 Token 立即被拒）；不能禁用自己。 */
    @PostMapping("/users/{userId}/status/{status}")
    @RequireRole("admin")
    public R<Void> setUserStatus(@PathVariable Long userId, @PathVariable Integer status) {
        adminUserService.setUserStatus(userId, status, UserContext.get());
        return R.ok();
    }

    /** 骑手列表：拥有 rider 角色的用户 + 配送统计（原型 /riders 同款）。 */
    @GetMapping("/riders")
    @RequireRole("admin")
    public R<List<Map<String, Object>>> riders() {
        return R.ok(adminUserService.riders());
    }

    /* ---------- 平台看板 / 商家审核 / 平台订单（1B-02 预置） ---------- */

    /** 平台看板：四类计数。 */
    @GetMapping("/stats")
    @RequireRole("admin")
    public R<Map<String, Object>> stats() {
        return R.ok(adminUserService.stats());
    }

    /** 商家列表（含待审核）——入驻审核的操作对象。userId 是绑定的商家账号（可空）。 */
    @GetMapping("/merchants")
    @RequireRole("admin")
    public R<List<Map<String, Object>>> merchants() {
        return R.ok(adminUserService.merchants());
    }

    /** 入驻审核：result 1 通过（同时置营业中 + 幂等授 merchant 角色）/ 2 驳回。 */
    @PostMapping("/merchants/{id}/audit/{result}")
    @RequireRole("admin")
    public R<Void> audit(@PathVariable Long id, @PathVariable Integer result) {
        adminUserService.audit(id, result);
        return R.ok();
    }

    /** 绑定商家账号：门店绑到用户（一个用户可绑多家店），绑定即幂等授 merchant 角色。 */
    @PostMapping("/merchants/{id}/bind/{userId}")
    @RequireRole("admin")
    public R<Void> bindMerchantUser(@PathVariable Long id, @PathVariable Long userId) {
        adminUserService.bindMerchantUser(id, userId);
        return R.ok();
    }

    /** 解绑商家账号：user_id 置 NULL。 */
    @PostMapping("/merchants/{id}/unbind")
    @RequireRole("admin")
    public R<Void> unbindMerchantUser(@PathVariable Long id) {
        adminUserService.unbindMerchantUser(id);
        return R.ok();
    }

    /** 平台订单：最新 100 笔全量视图。 */
    @GetMapping("/orders")
    @RequireRole("admin")
    public R<List<Orders>> orders(@RequestParam(required = false) Integer status) {
        return R.ok(adminUserService.orders(status));
    }
}
