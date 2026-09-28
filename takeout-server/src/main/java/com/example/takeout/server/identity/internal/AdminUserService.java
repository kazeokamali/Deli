package com.example.takeout.server.identity.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.admin.AdminPasswordResetRequest;
import com.example.takeout.model.admin.AdminRole;
import com.example.takeout.model.admin.AdminUser;
import com.example.takeout.model.admin.AdminUserCreateRequest;
import com.example.takeout.model.admin.AdminUserResponse;
import com.example.takeout.model.admin.AdminUserUpdateRequest;
import com.example.takeout.server.identity.internal.AdminUserMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminUserService {
    private final AdminUserMapper adminUserMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(AdminUserMapper adminUserMapper, PasswordEncoder passwordEncoder) {
        this.adminUserMapper = adminUserMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public List<AdminUserResponse> findAll() {
        return adminUserMapper.selectList(Wrappers.<AdminUser>lambdaQuery()
                        .orderByAsc(AdminUser::getId))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public AdminUserResponse findById(long id) {
        return toResponse(requireUser(id));
    }

    @Transactional
    public AdminUserResponse create(AdminUserCreateRequest request) {
        String username = request.username().trim();
        ensureUsernameAvailable(username);

        LocalDateTime now = LocalDateTime.now();
        AdminUser user = new AdminUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setRole(request.role());
        user.setEnabled(true);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        adminUserMapper.insert(user);
        return toResponse(requireUser(user.getId()));
    }

    @Transactional
    public AdminUserResponse update(long id, AdminUserUpdateRequest request) {
        AdminUser user = requireUser(id);
        protectLastAdministrator(user, request.role(), request.enabled());

        user.setDisplayName(request.displayName().trim());
        user.setRole(request.role());
        user.setEnabled(request.enabled());
        user.setUpdatedAt(LocalDateTime.now());
        adminUserMapper.updateById(user);
        return toResponse(requireUser(id));
    }

    @Transactional
    public void resetPassword(long id, AdminPasswordResetRequest request) {
        AdminUser user = requireUser(id);
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        adminUserMapper.updateById(user);
    }

    @Transactional
    public void delete(long id, long currentUserId) {
        if (id == currentUserId) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "cannot delete current user");
        }
        AdminUser user = requireUser(id);
        protectLastAdministrator(user, AdminRole.STAFF, false);
        adminUserMapper.deleteById(id);
    }

    private AdminUser requireUser(long id) {
        AdminUser user = adminUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "employee not found");
        }
        return user;
    }

    private void ensureUsernameAvailable(String username) {
        Long count = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, username));
        if (count > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "username already exists");
        }
    }

    private void protectLastAdministrator(
            AdminUser existingUser,
            AdminRole targetRole,
            boolean targetEnabled
    ) {
        boolean removesEnabledAdmin = existingUser.getRole() == AdminRole.ADMIN
                && Boolean.TRUE.equals(existingUser.getEnabled())
                && (targetRole != AdminRole.ADMIN || !targetEnabled);
        if (!removesEnabledAdmin) {
            return;
        }

        Long enabledAdminCount = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getRole, AdminRole.ADMIN)
                .eq(AdminUser::getEnabled, true));
        if (enabledAdminCount <= 1) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "at least one enabled administrator is required"
            );
        }
    }

    private AdminUserResponse toResponse(AdminUser user) {
        return new AdminUserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole(),
                user.getEnabled(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
