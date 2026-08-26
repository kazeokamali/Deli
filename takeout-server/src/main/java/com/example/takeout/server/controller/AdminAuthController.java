package com.example.takeout.server.controller;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.auth.AdminLoginRequest;
import com.example.takeout.model.auth.LoginResponse;
import com.example.takeout.server.service.TokenService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {
    private final TokenService tokenService;

    public AdminAuthController(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody AdminLoginRequest request) {
        return ApiResponse.success(tokenService.createAdminSession(request));
    }
}

