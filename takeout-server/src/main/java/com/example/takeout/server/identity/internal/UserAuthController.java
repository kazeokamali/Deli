package com.example.takeout.server.identity.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.user.UserLoginRequest;
import com.example.takeout.model.user.UserRegisterRequest;
import com.example.takeout.model.user.UserSessionResponse;
import com.example.takeout.server.identity.internal.UserAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/auth")
public class UserAuthController {
    private final UserAuthService userAuthService;

    public UserAuthController(UserAuthService userAuthService) {
        this.userAuthService = userAuthService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserSessionResponse> register(
            @Valid @RequestBody UserRegisterRequest request
    ) {
        return ApiResponse.success(userAuthService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<UserSessionResponse> login(
            @Valid @RequestBody UserLoginRequest request
    ) {
        return ApiResponse.success(userAuthService.login(request));
    }
}
