package com.humbird.common.api;


import com.humbird.common.api.dto.UserBrief;

public interface UserQueryApi {

    UserBrief getRider(Long riderId);

}
