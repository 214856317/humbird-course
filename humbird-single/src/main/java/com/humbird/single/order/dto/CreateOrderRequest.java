package com.humbird.single.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 下单请求——注意：没有 price 字段，没有金额字段。
 * 价格不信前端（服务端拿 skuId 查库），库存不信前端（服务端条件更新），
 * 地址也不全信前端：addressId 不传就用默认地址，传了必须属于本人；
 * token 是"这次下单"的一次性通行证（先调 GET /api/orders/token 获取）。
 */
@Data
public class CreateOrderRequest {

    /** 下单幂等令牌：一次性使用，重复提交直接 4003 */
    @NotBlank(message = "token 不能为空")
    private String token;

    @NotNull(message = "skuId 不能为空")
    private Long skuId;

    @NotNull(message = "quantity 不能为空")
    @Min(value = 1, message = "quantity 至少为 1")
    private Integer quantity;

    /** 收货地址：可选。不传 = 用当前用户的默认地址；传了 = 必须是本人的地址（服务端验归属） */
    private Long addressId;
}