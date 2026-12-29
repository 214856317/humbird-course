package com.humbird.single.merchant.controller;

import com.humbird.common.result.R;
import com.humbird.single.auth.RequireRole;
import com.humbird.single.auth.UserContext;
import com.humbird.single.merchant.dto.ApplyStoreRequest;
import com.humbird.single.merchant.dto.CreateCategoryRequest;
import com.humbird.single.merchant.dto.CreateSkuRequest;
import com.humbird.single.merchant.dto.CreateSpuRequest;
import com.humbird.single.merchant.entity.Merchant;
import com.humbird.single.merchant.service.MerchantCatalogService;
import com.humbird.single.merchant.service.MerchantOrderService;
import com.humbird.single.merchant.service.MerchantStoreService;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.merchant.storage.OssStorageService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 商家端接口：Controller 只做三件事——收参数、@Valid 挡格式、调 Service、包 R。
 * 分层纪律：控制器里看不到任何一个 mapper——数据访问与业务编排一律在 service：
 * 门店（MerchantStoreService）/ 商品目录（MerchantCatalogService）/
 * 订单处理与查询（MerchantOrderService）。
 * 数据隔离只认"登录账号绑定的门店"（humbird_merchant.user_id = UserContext），
 * 由 MerchantStoreService.requireOwnStore 统一裁决——别人的店一个字节都拿不到。
 */
@RestController
@RequestMapping("/api/merchant")
public class MerchantController {

    private final OssStorageService ossStorageService;
    private final MerchantStoreService storeService;
    private final MerchantCatalogService catalogService;
    private final MerchantOrderService merchantOrderService;

    public MerchantController(OssStorageService ossStorageService,
                              MerchantStoreService storeService,
                              MerchantCatalogService catalogService,
                              MerchantOrderService merchantOrderService) {
        this.ossStorageService = ossStorageService;
        this.storeService = storeService;
        this.catalogService = catalogService;
        this.merchantOrderService = merchantOrderService;
    }

    /* ---------- 门店 ---------- */

    /**
     * 图片上传（1B-02 对象存储链路）：multipart 交给 OssStorageService 校验+转存，
     * 返回访问 URL——DB 只存 URL，图片本体永远不进数据库。
     * biz 是业务前缀（logo/spu/...），对象 key 的第一段，方便按业务治理。
     * 登录即可调（无 @RequireRole）：入驻申请者还没有 merchant 角色，但申请表单要先传 logo。
     */
    @PostMapping("/upload")
    public R<Map<String, String>> upload(@RequestParam("file") MultipartFile file,
                                         @RequestParam(defaultValue = "misc") String biz) {
        String url = ossStorageService.uploadImage(biz, file);
        return R.ok(Map.of("url", url));
    }

    /** 商家入驻申请：登录即可调（申请者此刻还不是商家）；审核通过才有 merchant 角色。 */
    @PostMapping("/apply")
    public R<Long> apply(@Valid @RequestBody ApplyStoreRequest req) {
        return R.ok(storeService.apply(req, UserContext.get()));
    }

    /** 当前登录账号绑定的门店列表：门店上下文走 RESTful 路径定位（门店是资源归属，放路径才可寻址）。 */
    @GetMapping("/stores")
    @RequireRole("merchant")
    public R<List<Map<String, Object>>> stores() {
        return R.ok(storeService.stores(UserContext.get()));
    }

    /** 工作台：门店信息 + 各状态订单数（状态轴来自 OrderStatus 枚举，9 态一个不漏）。 */
    @GetMapping("/stores/{storeId}/workbench")
    @RequireRole("merchant")
    public R<Map<String, Object>> workbench(@PathVariable Long storeId) {
        Merchant store = storeService.requireOwnStore(storeId);
        return R.ok(merchantOrderService.workbench(store));
    }

    /* ---------- 商品管理（SPU / SKU / 分类） ---------- */

    /** 新建分类（商品管理前置步骤）：SPU 必须挂分类，本店没有分类时先建分类再建 SPU。 */
    @PostMapping("/stores/{storeId}/categories")
    @RequireRole("merchant")
    public R<Long> createCategory(@PathVariable Long storeId,
                                  @Valid @RequestBody CreateCategoryRequest req) {
        return R.ok(catalogService.createCategory(storeId, req));
    }

    /** 全量菜单（含下架/售罄）——管理视图和浏览视图（BrowseController）的区别就在这。 */
    @GetMapping("/stores/{storeId}/menu")
    @RequireRole("merchant")
    public R<List<Map<String, Object>>> menu(@PathVariable Long storeId) {
        return R.ok(catalogService.menu(storeId));
    }

    @PostMapping("/stores/{storeId}/spus")
    @RequireRole("merchant")
    public R<Long> createSpu(@PathVariable Long storeId, @Valid @RequestBody CreateSpuRequest req) {
        return R.ok(catalogService.createSpu(storeId, req));
    }

    @PostMapping("/stores/{storeId}/skus")
    @RequireRole("merchant")
    public R<Long> createSku(@PathVariable Long storeId, @Valid @RequestBody CreateSkuRequest req) {
        return R.ok(catalogService.createSku(storeId, req));
    }

    /** SPU 上下架：status 1 上架 / 0 下架。 */
    @PutMapping("/stores/{storeId}/spus/{id}/status/{status}")
    @RequireRole("merchant")
    public R<Void> setSpuStatus(@PathVariable Long storeId, @PathVariable Long id, @PathVariable Integer status) {
        catalogService.setSpuStatus(storeId, id, status);
        return R.ok();
    }

    /** SKU 状态：1 上架 / 0 下架 / 2 售罄。 */
    @PutMapping("/stores/{storeId}/skus/{id}/status/{status}")
    @RequireRole("merchant")
    public R<Void> setSkuStatus(@PathVariable Long storeId, @PathVariable Long id, @PathVariable Integer status) {
        catalogService.setSkuStatus(storeId, id, status);
        return R.ok();
    }

    /* ---------- 订单处理 ---------- */

    /** 本店订单（可按 status 过滤），带明细快照。 */
    @GetMapping("/stores/{storeId}/orders")
    @RequireRole("merchant")
    public R<List<Map<String, Object>>> orders(@PathVariable Long storeId,
                                               @RequestParam(required = false) Integer status) {
        Merchant store = storeService.requireOwnStore(storeId);
        return R.ok(merchantOrderService.listOrders(store, status));
    }

    /** 商家接单：1 已支付 → 2 商家接单（只处理本店的单）。 */
    @PostMapping("/stores/{storeId}/orders/{id}/accept")
    @RequireRole("merchant")
    public R<Void> accept(@PathVariable Long storeId, @PathVariable Long id) {
        Merchant store = storeService.requireOwnStore(storeId);
        merchantOrderService.accept(id, store, UserContext.get());
        return R.ok();
    }

    /** 商家出餐：2 已接单 → 8 已出餐（待取餐）；出餐后才进骑手抢单大厅。 */
    @PostMapping("/stores/{storeId}/orders/{id}/ready")
    @RequireRole("merchant")
    public R<Void> ready(@PathVariable Long storeId, @PathVariable Long id) {
        Merchant store = storeService.requireOwnStore(storeId);
        merchantOrderService.ready(id, store, UserContext.get());
        return R.ok();
    }

    /** 商家拒单：1 已支付 → 6 退款中（退款审核"通过"那一刻才回库存）。 */
    @PostMapping("/stores/{storeId}/orders/{id}/reject")
    @RequireRole("merchant")
    public R<Void> reject(@PathVariable Long storeId, @PathVariable Long id) {
        Merchant store = storeService.requireOwnStore(storeId);
        merchantOrderService.reject(id, store, UserContext.get());
        return R.ok();
    }

    /** 退款审核：approve=true 通过（6→7，CAS 赢了才还库存）/ false 驳回（6→1）。 */
    @PostMapping("/stores/{storeId}/orders/{id}/refund/audit")
    @RequireRole("merchant")
    public R<Void> auditRefund(@PathVariable Long storeId, @PathVariable Long id,
                               @RequestParam boolean approve) {
        Merchant store = storeService.requireOwnStore(storeId);
        merchantOrderService.auditRefund(id, store, UserContext.get(), approve);
        return R.ok();
    }
}
