package com.humbird.single.controller;

import com.humbird.common.api.UserQueryApi;
import com.humbird.common.result.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/users")
public class InternalUserController {

    private final UserQueryApi userQueryApi;

    public InternalUserController(UserQueryApi userQueryApi) {
        this.userQueryApi = userQueryApi;
    }

    @GetMapping("/riders/{id}")
    public R<com.humbird.common.api.dto.UserBrief> rider(@PathVariable Long id) {
        return R.ok(userQueryApi.getRider(id));
    }
}
