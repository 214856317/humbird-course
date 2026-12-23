package com.humbird.single.merchant.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.merchant.dto.ApplyStoreRequest;
import com.humbird.single.merchant.entity.Merchant;
import com.humbird.single.merchant.enums.MerchantStatus;
import com.humbird.single.merchant.mapper.MerchantMapper;
import com.humbird.single.auth.UserContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 门店生命周期：入驻申请 / 我的门店列表 / 门店上下文定位。
 * 数据隔离红线收口在这里：requireOwnStore 是全商家端共用的"门店归属裁判"——
 * 按路径 storeId 定位，且必须是当前账号绑定的店，别人的店一个字节都拿不到。
 */
@Service
public class MerchantStoreService {

    private final MerchantMapper merchantMapper;

    public MerchantStoreService(MerchantMapper merchantMapper) {
        this.merchantMapper = merchantMapper;
    }

    /**
     * 商家入驻申请：建 humbird_merchant（audit_status=0 待审核、status=0 待审核、绑定当前账号）。
     * merchant 角色不在申请时授，而是平台审核通过时授（AdminUserService.audit）——
     * 权限跟着审核结果走，申请未过的人进不了商家端。
     */
    public Long apply(ApplyStoreRequest req, Long userId) {
        Merchant m = new Merchant();
        m.setUserId(userId);
        m.setMerchantNo("M" + System.currentTimeMillis());
        m.setStoreName(req.getStoreName().trim());
        m.setAddress(req.getAddress().trim());
        m.setLogo(req.getLogo() == null ? "" : req.getLogo().trim());
        m.setStatus(MerchantStatus.PENDING.getCode());      // 待审核（审核通过置 1 营业中）
        m.setAuditStatus(MerchantStatus.PENDING.getCode()); // 待审核（1B-02 的核心状态字段）
        m.setPassword("");       // 账号体系走 humbird_user，此字段本季仅占位
        merchantMapper.insert(m);
        return m.getId();
    }

    /** 当前登录账号绑定的门店列表：一个商家账号可绑定多家门店（连锁老板场景）。 */
    public List<Map<String, Object>> stores(Long userId) {
        List<Merchant> mine = merchantMapper.selectList(Wrappers.<Merchant>lambdaQuery()
                .eq(Merchant::getUserId, userId).orderByAsc(Merchant::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Merchant m : mine) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("storeId", m.getId());
            r.put("storeName", m.getStoreName());
            r.put("logo", m.getLogo());
            r.put("status", m.getStatus());
            r.put("auditStatus", m.getAuditStatus());
            result.add(r);
        }
        return result;
    }

    /**
     * 门店上下文：按路径 storeId 定位，且必须是当前账号绑定的店——
     * 注意判断方向：userId 不相等才抛异常（相等 = 自己的店，放行）。
     */
    public Merchant requireOwnStore(Long storeId) {
        Merchant store = merchantMapper.selectById(storeId);
        if (store == null || !UserContext.get().equals(store.getUserId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "门店不存在或不属于当前账号");
        }
        return store;
    }
}
