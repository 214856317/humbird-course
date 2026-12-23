package com.humbird.single.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 商家入驻申请（1B-02 正课链路第一步）。 */
@Data
public class ApplyStoreRequest {
    @NotBlank(message = "门店名不能为空")
    private String storeName;
    @NotBlank(message = "门店地址不能为空")
    private String address;
    /** 门店 logo 的访问 URL（先调 /api/merchant/upload 拿到），可空 */
    private String logo;
}
