package com.humbird.single.merchant.controller;

import com.humbird.common.result.R;
import com.humbird.single.merchant.service.BrowseService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 浏览侧接口（1B-02 预置）：登录即可看门店与菜单，未做角色限制——
 * 浏览是四端共用的能力，写操作（入驻/商品管理）才需要 @RequireRole("merchant")，1B-02 带写。
 * 分层纪律：控制器只做转发，读模型拼装在 BrowseService——控制器里看不到任何一个 mapper。
 */
@RestController
@RequestMapping("/api/shops")
public class BrowseController {

    private final BrowseService browseService;

    public BrowseController(BrowseService browseService) {
        this.browseService = browseService;
    }

    /** 门店列表：只出"审核通过且营业中"的店——上架状态是业务过滤，不是权限过滤。 */
    @GetMapping
    public R<List<Map<String, Object>>> shops() {
        return R.ok(browseService.shops());
    }

    /** 门店菜单：分类 → 菜品（SPU）→ 规格（SKU），只出上架数据；价格单位是分，前端负责显示成元。 */
    @GetMapping("/{merchantId}/menu")
    public R<List<Map<String, Object>>> menu(@PathVariable Long merchantId) {
        return R.ok(browseService.menu(merchantId));
    }
}
