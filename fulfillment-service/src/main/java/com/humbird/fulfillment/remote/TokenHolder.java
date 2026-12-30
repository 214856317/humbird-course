package com.humbird.fulfillment.remote;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TokenHolder {

    private static String token = "";

    @Value("${humbird.internal-token:}")
    public void setToken(String configured) {
        token = configured == null ? "" : configured;
    }

    public static String token() {
        return token;
    }
}
