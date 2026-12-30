package com.humbird.single.user.service;

import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.auth.JwtUtil;
import com.humbird.single.user.dto.LoginRequest;
import com.humbird.single.user.dto.RegisterRequest;
import com.humbird.single.user.dto.TokenResponse;
import com.humbird.single.user.entity.Role;
import com.humbird.single.user.entity.User;
import com.humbird.single.user.entity.UserRole;
import com.humbird.single.user.enums.UserStatus;
import com.humbird.single.user.mapper.RoleMapper;
import com.humbird.single.user.mapper.UserMapper;
import com.humbird.single.user.mapper.UserRoleMapper;
import io.jsonwebtoken.Claims;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 注册 / 登录 / 刷新 Token（1B-01，ADR-02）。
 */
@Service
public class AuthService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;

    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(UserMapper userMapper, RoleMapper roleMapper,UserRoleMapper userRoleMapper, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public void register(RegisterRequest req) {
        User user = new User();
        user.setUsername(req.getUsername());
        // BCrypt 自带随机盐：同一密码每次密文都不同，防彩虹表
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setNickname(req.getNickname() == null ? req.getUsername() : req.getNickname());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发注册同一用户名：靠 uk_username 唯一键兜底，比"先查后插"可靠
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "用户名已被占用");
        }

        grantDefaultRole(user.getId());
    }

    private void grantDefaultRole(Long userId) {
        Role role = roleMapper.selectOne(Wrappers.<Role>lambdaQuery().eq(Role::getRoleCode, "user"));
        if (role == null) {
            return;   // RBAC 表未初始化时降级为无角色，不阻断注册
        }
        UserRole userRole = new UserRole();
        userRole.setUserId(userId);
        userRole.setRoleId(role.getId());
        try {
            userRoleMapper.insert(userRole);
        } catch (DuplicateKeyException e) {
            // 已有同角色关系则忽略（uk_user_role 唯一键保证幂等）
        }
    }

    public TokenResponse login(LoginRequest req) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, req.getUsername()));
        // 账号不存在与密码错误返回同一提示，不给撞库者任何反馈
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_ERROR);
        }
        if (user.getStatus() != UserStatus.ENABLED.getCode()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "账号已被禁用");
        }
        List<String> roles = userRoleMapper.selectRoleCodesByUserId(user.getId());
        return issueTokens(user.getId(),roles);
    }

    /** refreshToken 换发新双 Token；旧 accessToken 不作废（无状态 JWT 的明确简化，第 2 季网关统一治理） */
    public TokenResponse refresh(String refreshToken) {
        Claims claims = jwtUtil.parse(refreshToken);
        if (claims == null || !JwtUtil.TYPE_REFRESH.equals(claims.get(JwtUtil.CLAIM_TYPE))) {
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
        }
        Long userId = Long.valueOf(claims.getSubject());
        User user = userMapper.selectById(userId);
        if (user == null || user.getStatus() != UserStatus.ENABLED.getCode()) {
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
        }
        List<String> roles = userRoleMapper.selectRoleCodesByUserId(user.getId());
        return issueTokens(userId, roles);
    }

    private TokenResponse issueTokens(Long userId, List<String> roles) {

       String rolesStr = "";
        if(!CollectionUtils.isEmpty(roles)) {
            rolesStr = String.join(",", roles);
        }

        return new TokenResponse(
                jwtUtil.issue(userId, JwtUtil.TYPE_ACCESS, rolesStr),
                jwtUtil.issue(userId, JwtUtil.TYPE_REFRESH,rolesStr));
    }
}
