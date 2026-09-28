package com.example.takeout.server.identity.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.admin.AdminUser;
import com.example.takeout.model.auth.AdminLoginRequest;
import com.example.takeout.model.auth.LoginResponse;
import com.example.takeout.server.identity.internal.AdminUserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AdminAuthService {
    private final AdminUserMapper adminUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AdminAuthService(
            AdminUserMapper adminUserMapper,
            PasswordEncoder passwordEncoder,
            TokenService tokenService
    ) {
        this.adminUserMapper = adminUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    public LoginResponse login(AdminLoginRequest request) {
        AdminUser user = adminUserMapper.selectOne(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, request.username().trim()));

        if (user == null
                || !Boolean.TRUE.equals(user.getEnabled())
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(
                    ErrorCode.UNAUTHORIZED,
                    "username or password is incorrect"
            );
        }

        return tokenService.createAdminSession(user);
    }
}
