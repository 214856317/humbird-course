package com.humbird.single.merchant.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.merchant.entity.Merchant;
import com.humbird.single.merchant.dto.CreateCategoryRequest;
import com.humbird.single.merchant.dto.CreateSkuRequest;
import com.humbird.single.merchant.dto.CreateSpuRequest;
import com.humbird.single.merchant.entity.AttrKey;
import com.humbird.single.merchant.entity.AttrValue;
import com.humbird.single.merchant.entity.ProductCategory;
import com.humbird.single.merchant.entity.ProductSku;
import com.humbird.single.merchant.entity.ProductSpu;
import com.humbird.single.merchant.entity.SkuAttrRelation;
import com.humbird.single.merchant.enums.ProductStatus;
import com.humbird.single.merchant.mapper.AttrKeyMapper;
import com.humbird.single.merchant.mapper.AttrValueMapper;
import com.humbird.single.merchant.mapper.ProductCategoryMapper;
import com.humbird.single.merchant.mapper.ProductSkuMapper;
import com.humbird.single.merchant.mapper.ProductSpuMapper;
import com.humbird.single.merchant.mapper.SkuAttrRelationMapper;
import com.humbird.single.order.service.InventoryApi;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品目录管理：分类 / SPU / SKU / 规格组合 / 上下架——多步写操作与读模型拼装收进 service，
 * 控制器只做鉴权与转发。本店数据隔离由 MerchantStoreService.requireOwnStore 裁决。
 * 商品状态用 ProductStatus 枚举（0 下架 / 1 上架 / 2 售罄），禁止裸写数字。
 */
@Service
public class MerchantCatalogService {

    private final ProductCategoryMapper categoryMapper;
    private final ProductSpuMapper spuMapper;
    private final ProductSkuMapper skuMapper;
    private final AttrKeyMapper attrKeyMapper;
    private final AttrValueMapper attrValueMapper;
    private final SkuAttrRelationMapper skuAttrMapper;
    private final MerchantStoreService storeService;
    private final MenuCacheService menuCache;
    private final InventoryApi inventoryApi;

    public MerchantCatalogService(ProductCategoryMapper categoryMapper, ProductSpuMapper spuMapper,
                                  ProductSkuMapper skuMapper, AttrKeyMapper attrKeyMapper,
                                  AttrValueMapper attrValueMapper, SkuAttrRelationMapper skuAttrMapper,
                                  MerchantStoreService storeService, MenuCacheService menuCache,
                                  InventoryApi inventoryApi) {
        this.categoryMapper = categoryMapper;
        this.spuMapper = spuMapper;
        this.skuMapper = skuMapper;
        this.attrKeyMapper = attrKeyMapper;
        this.attrValueMapper = attrValueMapper;
        this.skuAttrMapper = skuAttrMapper;
        this.storeService = storeService;
        this.menuCache = menuCache;
        this.inventoryApi = inventoryApi;
    }

    /**
     * 新建分类（商品管理前置步骤）：SPU 必须挂分类，本店没有分类时先建分类再建 SPU。
     * sort 不传则排在本店已有分类之后；status 固定上架。
     */
    public Long createCategory(Long storeId, CreateCategoryRequest req) {
        Merchant store = storeService.requireOwnStore(storeId);
        String name = req.getName().trim();
        Long exist = categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getMerchantId, store.getId())
                .eq(ProductCategory::getName, name));
        if (exist > 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "分类已存在：" + name);
        }
        Integer sort = req.getSort();
        if (sort == null) {
            Long count = categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery()
                    .eq(ProductCategory::getMerchantId, store.getId()));
            sort = count.intValue() + 1;
        }
        ProductCategory c = new ProductCategory();
        c.setMerchantId(store.getId());
        c.setName(name);
        c.setSort(sort);
        c.setStatus(ProductStatus.ON_SHELF.getCode());
        categoryMapper.insert(c);
        menuCache.evict(store.getId());
        return c.getId();
    }

    /** 全量菜单（含下架/售罄）——管理视图和浏览视图（BrowseController）的区别就在这。 */
    public List<Map<String, Object>> menu(Long storeId) {
        Merchant store = storeService.requireOwnStore(storeId);
        List<ProductCategory> categories = categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getMerchantId, store.getId()).orderByAsc(ProductCategory::getSort));
        List<ProductSpu> spus = spuMapper.selectList(Wrappers.<ProductSpu>lambdaQuery()
                .eq(ProductSpu::getMerchantId, store.getId()).orderByAsc(ProductSpu::getId));
        List<ProductSku> skus = skuMapper.selectList(Wrappers.<ProductSku>lambdaQuery()
                .eq(ProductSku::getMerchantId, store.getId()).orderByAsc(ProductSku::getId));
        // 规格读模型（与 BrowseController 同口径）：维度 + 每个 SKU 的规格组合
        List<Long> spuIds = spus.stream().map(ProductSpu::getId).toList();
        Map<Long, List<AttrKey>> keysBySpu = spuIds.isEmpty() ? Map.of()
                : attrKeyMapper.selectList(Wrappers.<AttrKey>lambdaQuery().in(AttrKey::getSpuId, spuIds).orderByAsc(AttrKey::getId))
                        .stream().collect(java.util.stream.Collectors.groupingBy(AttrKey::getSpuId));
        List<Long> keyIds = keysBySpu.values().stream().flatMap(List::stream).map(AttrKey::getId).toList();
        Map<Long, List<AttrValue>> valuesByKey = keyIds.isEmpty() ? Map.of()
                : attrValueMapper.selectList(Wrappers.<AttrValue>lambdaQuery().in(AttrValue::getAttrKeyId, keyIds).orderByAsc(AttrValue::getId))
                        .stream().collect(java.util.stream.Collectors.groupingBy(AttrValue::getAttrKeyId));
        Map<Long, Map<String, String>> attrsBySku = new LinkedHashMap<>();
        if (!skus.isEmpty() && !keyIds.isEmpty()) {
            Map<Long, AttrKey> keyById = keysBySpu.values().stream().flatMap(List::stream)
                    .collect(java.util.stream.Collectors.toMap(AttrKey::getId, k -> k));
            Map<Long, AttrValue> valueById = valuesByKey.values().stream().flatMap(List::stream)
                    .collect(java.util.stream.Collectors.toMap(AttrValue::getId, v -> v));
            for (SkuAttrRelation rel : skuAttrMapper.selectList(Wrappers.<SkuAttrRelation>lambdaQuery()
                    .in(SkuAttrRelation::getSkuId, skus.stream().map(ProductSku::getId).toList()))) {
                AttrKey key = keyById.get(rel.getAttrKeyId());
                AttrValue value = valueById.get(rel.getAttrValueId());
                if (key != null && value != null) {
                    attrsBySku.computeIfAbsent(rel.getSkuId(), k -> new LinkedHashMap<>())
                            .put(key.getAttrName(), value.getAttrValue());
                }
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (ProductSpu spu : spus) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("spuId", spu.getId());
            m.put("categoryId", spu.getCategoryId());
            m.put("name", spu.getName());
            m.put("description", spu.getDescription());
            m.put("image", spu.getImage());
            m.put("status", spu.getStatus());
            List<Map<String, Object>> skuList = new ArrayList<>();
            for (ProductSku sku : skus) {
                if (!sku.getSpuId().equals(spu.getId())) {
                    continue;
                }
                Map<String, Object> sm = new LinkedHashMap<>();
                sm.put("skuId", sku.getId());
                sm.put("name", sku.getName());
                sm.put("price", sku.getPrice());
                sm.put("stock", inventoryApi.getAvailable(sku.getId()));
                sm.put("sales", sku.getSales());
                sm.put("status", sku.getStatus());
                sm.put("attributes", attrsBySku.getOrDefault(sku.getId(), Map.of()));
                skuList.add(sm);
            }
            m.put("skus", skuList);
            // 维度 + 可选值：前端展示规格组合、新增 SKU 时提示已有维度
            List<Map<String, Object>> attrKeyList = new ArrayList<>();
            for (AttrKey key : keysBySpu.getOrDefault(spu.getId(), List.of())) {
                Map<String, Object> keyMap = new LinkedHashMap<>();
                keyMap.put("attrKeyId", key.getId());
                keyMap.put("attrName", key.getAttrName());
                keyMap.put("values", valuesByKey.getOrDefault(key.getId(), List.of()).stream()
                        .map(AttrValue::getAttrValue).toList());
                attrKeyList.add(keyMap);
            }
            m.put("attrKeys", attrKeyList);
            result.add(m);
        }
        // categories 顺手带给前端做新增下拉
        Map<String, Object> cats = new LinkedHashMap<>();
        cats.put("categories", categories);
        cats.put("spus", result);
        return List.of(cats);
    }

    public Long createSpu(Long storeId, CreateSpuRequest req) {
        Merchant store = storeService.requireOwnStore(storeId);
        // 数据隔离：分类也必须属于本店，别家的分类 ID 不能挂到自己的 SPU 上
        ProductCategory cat = categoryMapper.selectById(req.getCategoryId());
        if (cat == null || !java.util.Objects.equals(cat.getMerchantId(), store.getId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "分类不存在或不属于本店");
        }
        ProductSpu spu = new ProductSpu();
        spu.setMerchantId(store.getId());
        spu.setCategoryId(req.getCategoryId());
        spu.setName(req.getName());
        spu.setDescription(req.getDescription() == null ? "" : req.getDescription());
        spu.setImage(req.getImage() == null ? "" : req.getImage().trim());
        spu.setStatus(ProductStatus.ON_SHELF.getCode());
        spuMapper.insert(spu);
        menuCache.evict(store.getId());
        return spu.getId();
    }

    public Long createSku(Long storeId, CreateSkuRequest req) {
        Merchant store = storeService.requireOwnStore(storeId);
        ProductSpu spu = spuMapper.selectById(req.getSpuId());
        if (spu == null || !java.util.Objects.equals(spu.getMerchantId(), store.getId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "菜品不存在或不属于本店");
        }
        ProductSku sku = new ProductSku();
        sku.setMerchantId(store.getId());
        sku.setSpuId(req.getSpuId());
        sku.setName(req.getName());
        sku.setPrice(req.getPrice());
        sku.setStatus(ProductStatus.ON_SHELF.getCode());
        skuMapper.insert(sku);
        // 库存初始化走库存契约（ADR-06：库存归订单域，商家域只发起"建库存行"）；
        // 进程内同事务，拆分后即 order-service 的远程调用
        inventoryApi.create(sku.getId(), req.getStock());
        upsertSkuAttrs(req.getSpuId(), sku.getId(), req.getAttrs());
        menuCache.evict(store.getId());
        return sku.getId();
    }

    /** SPU 上下架：status 只允许 0 下架 / 1 上架。 */
    public void setSpuStatus(Long storeId, Long id, Integer status) {
        Merchant store = storeService.requireOwnStore(storeId);
        if (status == null
                || (status != ProductStatus.OFF_SHELF.getCode() && status != ProductStatus.ON_SHELF.getCode())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "SPU 只允许 0 下架 / 1 上架");
        }
        ProductSpu spu = spuMapper.selectById(id);
        if (spu == null || !java.util.Objects.equals(spu.getMerchantId(), store.getId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "菜品不存在或不属于本店");
        }
        spu.setStatus(status);
        spuMapper.updateById(spu);
        menuCache.evict(store.getId());
    }

    /** SKU 状态：0 下架 / 1 上架 / 2 售罄（售罄仍上架，只是不可售）。 */
    public void setSkuStatus(Long storeId, Long id, Integer status) {
        Merchant store = storeService.requireOwnStore(storeId);
        if (status == null
                || (status != ProductStatus.OFF_SHELF.getCode()
                && status != ProductStatus.ON_SHELF.getCode()
                && status != ProductStatus.SOLD_OUT.getCode())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "SKU 只允许 0 下架 / 1 上架 / 2 售罄");
        }
        ProductSku sku = skuMapper.selectById(id);
        if (sku == null || !java.util.Objects.equals(sku.getMerchantId(), store.getId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "规格不存在或不属于本店");
        }
        sku.setStatus(status);
        skuMapper.updateById(sku);
        menuCache.evict(store.getId());
    }

    /**
     * 规格组合落库（原型同款）：前端传属性键值对 {"辣度":"微辣","份量":"大份"}，
     * attr_key 按 spu_id+attr_name 查缺补建，attr_value 按 key+value 查缺补建，最后写 sku_attr_relation。
     * 一个 SKU 只允许每个维度一个值——多值直接拒绝，不让脏组合进库。
     */
    private void upsertSkuAttrs(Long spuId, Long skuId, Map<String, String> attrs) {
        if (attrs == null || attrs.isEmpty()) {
            return;
        }
        Map<String, String> parsed = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : attrs.entrySet()) {
            String k = e.getKey() == null ? "" : e.getKey().trim();
            String v = e.getValue() == null ? "" : e.getValue().trim();
            if (k.isBlank() || v.isBlank()) {
                throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "规格组合格式应为：属性名=属性值，如 辣度=微辣");
            }
            parsed.put(k, v);
        }
        for (Map.Entry<String, String> e : parsed.entrySet()) {
            AttrKey key = attrKeyMapper.selectOne(Wrappers.<AttrKey>lambdaQuery()
                    .eq(AttrKey::getSpuId, spuId).eq(AttrKey::getAttrName, e.getKey()));
            if (key == null) {
                key = new AttrKey();
                key.setSpuId(spuId);
                key.setAttrName(e.getKey());
                attrKeyMapper.insert(key);
            }
            AttrValue value = attrValueMapper.selectOne(Wrappers.<AttrValue>lambdaQuery()
                    .eq(AttrValue::getAttrKeyId, key.getId()).eq(AttrValue::getAttrValue, e.getValue()));
            if (value == null) {
                value = new AttrValue();
                value.setAttrKeyId(key.getId());
                value.setAttrValue(e.getValue());
                attrValueMapper.insert(value);
            }
            SkuAttrRelation rel = new SkuAttrRelation();
            rel.setSkuId(skuId);
            rel.setAttrKeyId(key.getId());
            rel.setAttrValueId(value.getId());
            try {
                skuAttrMapper.insert(rel);
            } catch (DuplicateKeyException ex) {
                // 同 SKU 同维度重复绑定：联合主键兜底幂等
            }
        }
    }
}
