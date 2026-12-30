package com.humbird.fulfillment.auth;

import com.humbird.common.auth.RequireRole;
import com.humbird.common.auth.UserContext;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class IdentityInterceptor implements HandlerInterceptor {


    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String userId = request.getHeader("X-User-Id");
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        UserContext.set(Long.valueOf(userId), request.getHeader("X-User-Roles"));
        if (handler instanceof org.springframework.web.method.HandlerMethod hm) {
            RequireRole rr = hm.getMethodAnnotation(RequireRole.class);
            if (rr != null && !UserContext.hasAnyRole(rr.value())) {
                throw new BusinessException(ErrorCode.FORBIDDEN);
            }
        }

        return true;
    }


    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        UserContext.clear();
    }
}
