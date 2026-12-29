package com.humbird.single.merchant.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.single.merchant.entity.Merchant;
import com.humbird.single.merchant.enums.MerchantStatus;
import com.humbird.single.merchant.mapper.MerchantMapper;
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
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 浏览侧读模型：门店列表 / 门店菜单（登录即可看，未做角色限制——
 * 浏览是四端共用的能力，写操作才需要 @RequireRole("merchant")）。
 * 只出"审核通过且营业中"的店与上架数据——上架状态是业务过滤，不是权限过滤。
 * 菜单读走 MenuCacheService 的 Cache Aside（1B-09）：先缓存后回源回填；
 * 门店列表保持直查 DB（门店数少且要求实时审核状态，不值得缓存）。
 */
@Service
public class BrowseService {

    private final MerchantMapper merchantMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ProductSpuMapper spuMapper;
    private final ProductSkuMapper skuMapper;
    private final AttrKeyMapper attrKeyMapper;
    private final AttrValueMapper attrValueMapper;
    private final SkuAttrRelationMapper skuAttrMapper;
    private final MenuCacheService menuCache;
    private final InventoryApi inventoryApi;

    public BrowseService(MerchantMapper merchantMapper, ProductCategoryMapper categoryMapper,
                         ProductSpuMapper spuMapper, ProductSkuMapper skuMapper,
                         AttrKeyMapper attrKeyMapper, AttrValueMapper attrValueMapper,
                         SkuAttrRelationMapper skuAttrMapper, MenuCacheService menuCache,
                         InventoryApi inventoryApi) {
        this.merchantMapper = merchantMapper;
        this.categoryMapper = categoryMapper;
        this.spuMapper = spuMapper;
        this.skuMapper = skuMapper;
        this.attrKeyMapper = attrKeyMapper;
        this.attrValueMapper = attrValueMapper;
        this.skuAttrMapper = skuAttrMapper;
        this.menuCache = menuCache;
        this.inventoryApi = inventoryApi;
    }

    /** 门店列表：只出审核通过且营业中的店。 */
    public List<Map<String, Object>> shops() {
        List<Merchant> merchants = merchantMapper.selectList(Wrappers.<Merchant>lambdaQuery()
                .eq(Merchant::getAuditStatus, MerchantStatus.OPEN.getCode())
                .eq(Merchant::getStatus, MerchantStatus.OPEN.getCode())
                .orderByAsc(Merchant::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Merchant m : merchants) {
            Map<String, Object> shop = new LinkedHashMap<>();
            shop.put("id", m.getId());
            shop.put("storeName", m.getStoreName());
            shop.put("logo", m.getLogo());
            shop.put("address", m.getAddress());
            shop.put("status", m.getStatus());
            result.add(shop);
        }
        return result;
    }

    /**
     * 门店菜单：先查缓存（key=menu:{merchantId}），没有再查库并回填。
     * 用户端浏览走这里；商家端自己的菜单管理保持直查 DB，不缓存。
     */
    public List<Map<String, Object>> menu(Long merchantId) {
        List<Map<String, Object>> cached = menuCache.get(merchantId);
        if (cached != null) {
            return cached;
        }
        List<Map<String, Object>> menu = loadMenuFromDb(merchantId);
        menuCache.put(merchantId, menu);
        return menu;
    }

    /** 真正查库的菜单组装逻辑：分类 → 菜品（SPU）→ 规格（SKU），只出上架数据；价格单位是分，前端负责显示成元。 */
    private List<Map<String, Object>> loadMenuFromDb(Long merchantId) {
        List<ProductCategory> categories = categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getMerchantId, merchantId)
                .eq(ProductCategory::getStatus, ProductStatus.ON_SHELF.getCode())
                .orderByAsc(ProductCategory::getSort));
        List<ProductSpu> spus = spuMapper.selectList(Wrappers.<ProductSpu>lambdaQuery()
                .eq(ProductSpu::getMerchantId, merchantId)
                .eq(ProductSpu::getStatus, ProductStatus.ON_SHELF.getCode())
                .orderByAsc(ProductSpu::getId));
        List<ProductSku> skus = skuMapper.selectList(Wrappers.<ProductSku>lambdaQuery()
                .eq(ProductSku::getMerchantId, merchantId)
                .eq(ProductSku::getStatus, ProductStatus.ON_SHELF.getCode())
                .orderByAsc(ProductSku::getId));

        // —— 规格三维模型读模型（原型同款）：attr_key × attr_value 定义维度，sku_attr_relation 组合定位 SKU ——
        List<Long> spuIds = spus.stream().map(ProductSpu::getId).collect(Collectors.toList());
        List<Long> skuIds = skus.stream().map(ProductSku::getId).collect(Collectors.toList());
        Map<Long, List<AttrKey>> keysBySpu = spuIds.isEmpty() ? Map.of()
                : attrKeyMapper.selectList(Wrappers.<AttrKey>lambdaQuery().in(AttrKey::getSpuId, spuIds).orderByAsc(AttrKey::getId))
                        .stream().collect(Collectors.groupingBy(AttrKey::getSpuId));
        List<Long> keyIds = keysBySpu.values().stream().flatMap(List::stream).map(AttrKey::getId).collect(Collectors.toList());
        Map<Long, List<AttrValue>> valuesByKey = keyIds.isEmpty() ? Map.of()
                : attrValueMapper.selectList(Wrappers.<AttrValue>lambdaQuery().in(AttrValue::getAttrKeyId, keyIds).orderByAsc(AttrValue::getId))
                        .stream().collect(Collectors.groupingBy(AttrValue::getAttrKeyId));
        Map<Long, Map<String, String>> attrsBySku = new HashMap<>();
        if (!skuIds.isEmpty() && !keyIds.isEmpty()) {
            Map<Long, AttrKey> keyById = keysBySpu.values().stream().flatMap(List::stream)
                    .collect(Collectors.toMap(AttrKey::getId, k -> k));
            Map<Long, AttrValue> valueById = valuesByKey.values().stream().flatMap(List::stream)
                    .collect(Collectors.toMap(AttrValue::getId, v -> v));
            for (SkuAttrRelation rel : skuAttrMapper.selectList(Wrappers.<SkuAttrRelation>lambdaQuery()
                    .in(SkuAttrRelation::getSkuId, skuIds))) {
                AttrKey key = keyById.get(rel.getAttrKeyId());
                AttrValue value = valueById.get(rel.getAttrValueId());
                if (key != null && value != null) {
                    attrsBySku.computeIfAbsent(rel.getSkuId(), k -> new LinkedHashMap<>())
                            .put(key.getAttrName(), value.getAttrValue());
                }
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (ProductCategory c : categories) {
            Map<String, Object> cat = new LinkedHashMap<>();
            cat.put("categoryId", c.getId());
            cat.put("categoryName", c.getName());
            List<Map<String, Object>> spuList = new ArrayList<>();
            for (ProductSpu spu : spus) {
                if (!spu.getCategoryId().equals(c.getId())) {
                    continue;
                }
                Map<String, Object> spuMap = new LinkedHashMap<>();
                spuMap.put("spuId", spu.getId());
                spuMap.put("name", spu.getName());
                spuMap.put("description", spu.getDescription());
                spuMap.put("image", spu.getImage());
                List<Map<String, Object>> skuList = new ArrayList<>();
                for (ProductSku sku : skus) {
                    if (!sku.getSpuId().equals(spu.getId())) {
                        continue;
                    }
                    Map<String, Object> skuMap = new LinkedHashMap<>();
                    skuMap.put("skuId", sku.getId());
                    skuMap.put("name", sku.getName());
                    skuMap.put("price", sku.getPrice());
                    skuMap.put("stock", inventoryApi.getAvailable(sku.getId()));
                    skuMap.put("sales", sku.getSales());
                    skuMap.put("status", sku.getStatus());
                    skuMap.put("attributes", attrsBySku.getOrDefault(sku.getId(), Map.of()));
                    skuList.add(skuMap);
                }
                spuMap.put("skus", skuList);
                // 规格维度（辣度/份量……）及各自可选值，前端选规格弹窗按它渲染
                List<Map<String, Object>> attrKeyList = new ArrayList<>();
                for (AttrKey key : keysBySpu.getOrDefault(spu.getId(), List.of())) {
                    Map<String, Object> keyMap = new LinkedHashMap<>();
                    keyMap.put("attrKeyId", key.getId());
                    keyMap.put("attrName", key.getAttrName());
                    keyMap.put("values", valuesByKey.getOrDefault(key.getId(), List.of()).stream()
                            .map(v -> Map.of("attrValueId", v.getId(), "attrValue", v.getAttrValue()))
                            .collect(Collectors.toList()));
                    attrKeyList.add(keyMap);
                }
                spuMap.put("attrKeys", attrKeyList);
                spuList.add(spuMap);
            }
            cat.put("spus", spuList);
            result.add(cat);
        }
        return result;
    }
}
