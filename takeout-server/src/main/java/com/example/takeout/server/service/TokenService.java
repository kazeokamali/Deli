package com.example.takeout.server.service;

import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.auth.AdminLoginRequest;
import com.example.takeout.model.auth.LoginResponse;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TokenService {
    private static final long DEMO_TOKEN_TTL_SECONDS = 7200;

    public LoginResponse createAdminSession(AdminLoginRequest request) {
        if (!"admin".equals(request.username()) || !"123456".equals(request.password())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "username or password is incorrect");
        }
        String token = "demo-admin-token-" + UUID.randomUUID();
        return new LoginResponse(token, DEMO_TOKEN_TTL_SECONDS, request.username());
    }
}

