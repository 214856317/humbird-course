package com.humbird.single.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.order.entity.Inventory;
import com.humbird.single.order.mapper.InventoryMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * InventoryApi 默认实现：进程内直调 InventoryMapper（同库同事务）。
 * 拆分时整体替换为远程调用实现，签名即契约，调用方不动。
 */
@Slf4j
@Service
public class InventoryApiImpl implements InventoryApi {

    private final InventoryMapper inventoryMapper;

    public InventoryApiImpl(InventoryMapper inventoryMapper) {
        this.inventoryMapper = inventoryMapper;
    }

    @Override
    public void create(Long skuId, Integer stock) {
        Inventory inv = new Inventory();
        inv.setSkuId(skuId);
        inv.setStock(stock == null ? 0 : stock);
        inv.setLockedStock(0);
        try {
            inventoryMapper.insert(inv);
        } catch (DuplicateKeyException e) {
            // 幂等兜底：uk(sku_id) 撞唯一键 = 库存行已存在，不重复建
            log.info("[库存] 库存行已存在，按幂等跳过：skuId={}", skuId);
        }
    }

    @Override
    public int getAvailable(Long skuId) {
        Inventory inv = inventoryMapper.selectOne(Wrappers.<Inventory>lambdaQuery()
                .eq(Inventory::getSkuId, skuId)
                .last("LIMIT 1"));
        if (inv == null || inv.getStock() == null || inv.getLockedStock() == null) {
            return 0;
        }
        return Math.max(inv.getStock() - inv.getLockedStock(), 0);
    }

    @Override
    public void release(Long skuId, Integer qty) {
        int rows = inventoryMapper.releaseStock(skuId, qty);
        if (rows == 0) {
            // 释放 0 行 = 库存行不存在（数据异常，正常流程不可达），不静默吞掉
            log.error("[库存] 释放库存 0 行（库存行缺失？）：skuId={} qty={}", skuId, qty);
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "库存记录不存在");
        }
    }
}
