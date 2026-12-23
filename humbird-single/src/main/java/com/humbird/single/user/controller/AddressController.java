package com.humbird.single.user.controller;

import com.humbird.common.result.R;
import com.humbird.single.auth.RequireRole;
import com.humbird.single.auth.UserContext;
import com.humbird.single.user.entity.Address;
import com.humbird.single.user.service.AddressService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 收货地址接口：下单的前置数据（下单只传 addressId，文案以查库为准）。
 * 分层纪律：控制器只做收参/校验/转发，默认地址唯一性维护在 AddressService——控制器里看不到 mapper。
 * 只查自己的地址——数据隔离靠 userId = UserContext.get()，不靠前端传 id。
 */
@RestController
@RequestMapping("/api/user/addresses")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @Data
    public static class SaveAddressRequest {
        @NotBlank(message = "收件人不能为空")
        private String receiver;
        @NotBlank(message = "联系电话不能为空")
        private String phone;
        private String province;
        private String city;
        @NotBlank(message = "详细地址不能为空")
        private String detail;
        @NotNull(message = "isDefault 不能为空")
        private Integer isDefault;
    }

    @GetMapping
    @RequireRole("user")
    public R<List<Address>> list() {
        return R.ok(addressService.list(UserContext.get()));
    }

    @PostMapping
    @RequireRole("user")
    public R<Long> save(@Valid @RequestBody SaveAddressRequest req) {
        Address address = new Address();
        address.setReceiver(req.getReceiver());
        address.setPhone(req.getPhone());
        address.setProvince(req.getProvince() == null ? "" : req.getProvince());
        address.setCity(req.getCity() == null ? "" : req.getCity());
        address.setDetail(req.getDetail());
        address.setIsDefault(req.getIsDefault());
        return R.ok(addressService.save(UserContext.get(), address));
    }
}
