package com.humbird.single.admin;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.merchant.entity.Merchant;
import com.humbird.single.merchant.enums.MerchantStatus;
import com.humbird.single.merchant.mapper.MerchantMapper;
import com.humbird.single.rider.entity.DeliveryOrder;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.rider.enums.DeliveryStatus;
import com.humbird.single.order.enums.OrderStatus;
import com.humbird.single.rider.mapper.DeliveryOrderMapper;
import com.humbird.single.order.mapper.OrderMapper;
import com.humbird.single.user.entity.Role;
import com.humbird.single.user.entity.User;
import com.humbird.single.user.entity.UserRole;
import com.humbird.single.user.enums.UserStatus;
import com.humbird.single.user.mapper.RoleMapper;
import com.humbird.single.user.mapper.UserMapper;
import com.humbird.single.user.mapper.UserRoleMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台运营编排：用户管理 / 角色授予回收 / 商家审核 / 看板 / 骑手统计——
 * 查询与多步写操作全部收进 service，控制器只做鉴权与转发（控制器里看不到任何一个 mapper）。
 * 两条纪律：
 * ① password 永不出库——返回前显式剔除，凭代码纪律不靠自觉；
 * ② 状态码只在枚举定义（UserStatus / MerchantStatus / OrderStatus / DeliveryStatus），业务代码禁止裸写数字。
 *
 * 【域边界定位】本类位于独立 admin 聚合层，不属于任何业务域：管理后台天然是跨域聚合
 * （一屏同时看 user / merchant / order / rider 四域的数据），单体阶段这个耦合必然存在。
 * 拆分时本层**不并入任何单一服务**——升格为独立的 admin 聚合服务（或由网关聚合各服务 API 实现）；
 * 单独建包就是为了拆 user-service 时不会把这个跨域类一起拖走。
 */
@Service
public class AdminUserService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final MerchantMapper merchantMapper;
    private final OrderMapper orderMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final StringRedisTemplate redis;

    public AdminUserService(UserMapper userMapper, RoleMapper roleMapper, UserRoleMapper userRoleMapper,
                            MerchantMapper merchantMapper, OrderMapper orderMapper,
                            DeliveryOrderMapper deliveryOrderMapper, StringRedisTemplate redis) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.merchantMapper = merchantMapper;
        this.orderMapper = orderMapper;
        this.deliveryOrderMapper = deliveryOrderMapper;
        this.redis = redis;
    }

    /** 用户列表（含每个用户的角色编码集合），运营管理页一屏看全。 */
    public List<Map<String, Object>> users() {
        List<User> users = userMapper.selectList(null);
        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : users) {
            result.add(Map.of(
                    "id", u.getId(),
                    "username", u.getUsername(),
                    "nickname", u.getNickname(),
                    "status", u.getStatus(),
                    "roles", userRoleMapper.selectRoleCodesByUserId(u.getId())));
        }
        return result;
    }

    /** 授予角色：往 humbird_user_role 插一行，uk_user_role 唯一键兜底幂等（权限是数据）。 */
    public void grantRole(Long userId, String roleCode) {
        if (userMapper.selectById(userId) == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "用户不存在");
        }
        Role role = requireRoleByCode(roleCode);
        UserRole userRole = new UserRole();
        userRole.setUserId(userId);
        userRole.setRoleId(role.getId());
        try {
            userRoleMapper.insert(userRole);
        } catch (DuplicateKeyException e) {
            // 已有同角色关系则忽略，重复授予不报错
        }
        // 删角色缓存：权限变化立刻生效（RoleInterceptor 的 roles:{userId} 缓存）
        redis.delete("roles:" + userId);
    }

    /** 回收角色：按 user_id + role_id 删一行；回收 admin 自己的角色后下一次请求即 1003（权限即时生效）。 */
    public void revokeRole(Long userId, String roleCode) {
        Role role = requireRoleByCode(roleCode);
        userRoleMapper.delete(Wrappers.<UserRole>lambdaQuery()
                .eq(UserRole::getUserId, userId)
                .eq(UserRole::getRoleId, role.getId()));
        // 删角色缓存：下一次请求即按新角色集鉴权
        redis.delete("roles:" + userId);
    }

    /** 用户启停：禁用后登录与刷新 Token 立即被拒（AuthService 有 status 校验）；不能禁用自己。 */
    public void setUserStatus(Long userId, Integer status, Long operatorId) {
        if (status == null
                || (status != UserStatus.ENABLED.getCode() && status != UserStatus.DISABLED.getCode())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "用户状态只允许 1 正常 / 0 禁用");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "用户不存在");
        }
        if (userId.equals(operatorId)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "不能禁用自己");
        }
        user.setStatus(status);
        userMapper.updateById(user);
    }

    /** 骑手列表：拥有 rider 角色的用户 + 配送统计（原型 /riders 同款）。 */
    public List<Map<String, Object>> riders() {
        Role riderRole = requireRoleByCode("rider");
        List<Long> riderIds = userRoleMapper.selectList(Wrappers.<UserRole>lambdaQuery()
                        .eq(UserRole::getRoleId, riderRole.getId()))
                .stream().map(UserRole::getUserId).toList();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Long riderId : riderIds) {
            User u = userMapper.selectById(riderId);
            if (u == null) {
                continue;
            }
            long grabbing = deliveryOrderMapper.selectCount(Wrappers.<DeliveryOrder>lambdaQuery()
                    .eq(DeliveryOrder::getRiderId, riderId)
                    .in(DeliveryOrder::getStatus,
                            DeliveryStatus.CLAIMED.getCode(),
                            DeliveryStatus.PICKED_UP.getCode(),
                            DeliveryStatus.DELIVERING.getCode()));
            long finished = deliveryOrderMapper.selectCount(Wrappers.<DeliveryOrder>lambdaQuery()
                    .eq(DeliveryOrder::getRiderId, riderId)
                    .eq(DeliveryOrder::getStatus, DeliveryStatus.FINISHED.getCode()));
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", u.getId());
            r.put("username", u.getUsername());
            r.put("nickname", u.getNickname());
            r.put("phone", u.getPhone());
            r.put("status", u.getStatus());
            r.put("deliveringCount", grabbing);
            r.put("finishedCount", finished);
            result.add(r);
        }
        return result;
    }

    /** 平台看板：四类计数。paidOrderCount = 已支付→已完成（状态 1..4），口径来自 OrderStatus 枚举。 */
    public Map<String, Object> stats() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userCount", userMapper.selectCount(null));
        data.put("merchantCount", merchantMapper.selectCount(null));
        data.put("orderCount", orderMapper.selectCount(null));
        data.put("paidOrderCount", orderMapper.selectCount(Wrappers.<Orders>lambdaQuery()
                .ge(Orders::getStatus, OrderStatus.PAID.getCode())
                .le(Orders::getStatus, OrderStatus.COMPLETED.getCode())));
        return data;
    }

    /** 商家列表（含待审核）——入驻审核的操作对象。userId 是绑定的商家账号（可空）。 */
    public List<Map<String, Object>> merchants() {
        List<Merchant> merchants = merchantMapper.selectList(Wrappers.<Merchant>lambdaQuery()
                .orderByAsc(Merchant::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Merchant m : merchants) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", m.getId());
            r.put("merchantNo", m.getMerchantNo());
            r.put("storeName", m.getStoreName());
            r.put("address", m.getAddress());
            r.put("userId", m.getUserId());
            r.put("status", m.getStatus());
            r.put("auditStatus", m.getAuditStatus());
            result.add(r);
        }
        return result;
    }

    /**
     * 入驻审核：通过 = audit_status 置 1（+ 未开张的店置营业中 + 幂等授 merchant 角色）；
     * 驳回 = audit_status 置 2。权限跟着审核结果走——申请未过的人进不了商家端。
     */
    @Transactional
    public void audit(Long id, Integer result) {
        if (result == null
                || (result != MerchantStatus.OPEN.getCode() && result != MerchantStatus.REJECTED.getCode())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "审核结果只允许 1 通过 / 2 驳回");
        }
        Merchant m = merchantMapper.selectById(id);
        if (m == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "门店不存在");
        }
        m.setAuditStatus(result);
        if (result == MerchantStatus.OPEN.getCode()
                && MerchantStatus.PENDING.getCode() == m.getStatus()) {
            m.setStatus(MerchantStatus.OPEN.getCode());
        }
        merchantMapper.updateById(m);
        // 通过入驻 → 幂等授 merchant 角色（申请者是普通用户时，此刻才拿到商家端入场券）
        if (result == MerchantStatus.OPEN.getCode() && m.getUserId() != null) {
            grantMerchantRole(m.getUserId());
        }
    }

    /** 绑定商家账号：门店绑到用户，一个用户可绑多家店（连锁老板场景）。绑定即幂等授 merchant 角色。 */
    public void bindMerchantUser(Long id, Long userId) {
        Merchant m = merchantMapper.selectById(id);
        if (m == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "门店不存在");
        }
        if (userMapper.selectById(userId) == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "用户不存在");
        }
        m.setUserId(userId);
        merchantMapper.updateById(m);
        grantMerchantRole(userId);
    }

    /** 解绑商家账号：user_id 置 NULL（updateById 不更新 null 字段，必须用 UpdateWrapper 显式 set）。 */
    public void unbindMerchantUser(Long id) {
        Merchant m = merchantMapper.selectById(id);
        if (m == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "门店不存在");
        }
        merchantMapper.update(null, Wrappers.<Merchant>lambdaUpdate()
                .eq(Merchant::getId, id)
                .set(Merchant::getUserId, null));
    }

    /** 平台订单：最新 100 笔全量视图。 */
    public List<Orders> orders(Integer status) {
        return orderMapper.selectList(Wrappers.<Orders>lambdaQuery()
                .eq(status != null, Orders::getStatus, status)
                .orderByDesc(Orders::getId)
                .last("LIMIT 100"));
    }

    /** 幂等授 merchant 角色：uk_user_role 唯一键兜底，重复授予不报错。 */
    private void grantMerchantRole(Long userId) {
        Role merchantRole = requireRoleByCode("merchant");
        UserRole userRole = new UserRole();
        userRole.setUserId(userId);
        userRole.setRoleId(merchantRole.getId());
        try {
            userRoleMapper.insert(userRole);
        } catch (DuplicateKeyException e) {
            // 已有 merchant 角色则忽略
        }
    }

    private Role requireRoleByCode(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "角色编码不能为空");
        }
        Role role = roleMapper.selectOne(Wrappers.<Role>lambdaQuery()
                .eq(Role::getRoleCode, roleCode));
        if (role == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "角色不存在：" + roleCode);
        }
        return role;
    }
}
