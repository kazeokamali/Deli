package com.example.takeout.server.identity.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.user.AppUser;
import com.example.takeout.model.user.UserLoginRequest;
import com.example.takeout.model.user.UserRegisterRequest;
import com.example.takeout.model.user.UserSessionResponse;
import com.example.takeout.server.identity.internal.AppUserMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAuthService {
    private final AppUserMapper appUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public UserAuthService(
            AppUserMapper appUserMapper,
            PasswordEncoder passwordEncoder,
            TokenService tokenService
    ) {
        this.appUserMapper = appUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public UserSessionResponse register(UserRegisterRequest request) {
        validatePasswordByteLength(request.password());
        String username = request.username().trim();
        if (appUserMapper.selectCount(Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getUsername, username)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "username already exists");
        }

        LocalDateTime now = LocalDateTime.now();
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setEnabled(true);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        try {
            appUserMapper.insert(user);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "username already exists");
        }
        return tokenService.createUserSession(user);
    }

    private void validatePasswordByteLength(String password) {
        if (passwordByteLength(password) > 72) {
            throw new BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "password must not exceed 72 UTF-8 bytes"
            );
        }
    }

    public UserSessionResponse login(UserLoginRequest request) {
        if (passwordByteLength(request.password()) > 72) {
            throw invalidCredentials();
        }
        AppUser user = appUserMapper.selectOne(Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getUsername, request.username().trim()));
        if (user == null
                || !Boolean.TRUE.equals(user.getEnabled())
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw invalidCredentials();
        }
        return tokenService.createUserSession(user);
    }

    private BusinessException invalidCredentials() {
        return new BusinessException(
                ErrorCode.UNAUTHORIZED,
                "username or password is incorrect"
        );
    }

    private int passwordByteLength(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length;
    }
}
