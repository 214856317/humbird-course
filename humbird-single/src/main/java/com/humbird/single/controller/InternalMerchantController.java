package com.humbird.single.controller;

import com.humbird.common.api.MerchantQueryApi;
import com.humbird.common.result.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/merchants")
public class InternalMerchantController {

    private final MerchantQueryApi merchantQueryApi;

    public InternalMerchantController(MerchantQueryApi merchantQueryApi) {
        this.merchantQueryApi = merchantQueryApi;
    }

    @GetMapping("/{id}")
    public R<com.humbird.common.api.dto.MerchantBrief> get(@PathVariable Long id) {
        return R.ok(merchantQueryApi.getMerchant(id));
    }
}
