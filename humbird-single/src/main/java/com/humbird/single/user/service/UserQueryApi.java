package com.humbird.single.user.service;

import com.humbird.single.user.dto.UserBrief;

public interface UserQueryApi {

    UserBrief getRider(Long riderId);

}
