package com.example.takeout.server.identity.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.admin.AdminPasswordResetRequest;
import com.example.takeout.model.admin.AdminUserCreateRequest;
import com.example.takeout.model.admin.AdminUserResponse;
import com.example.takeout.model.admin.AdminUserUpdateRequest;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.identity.internal.AdminUserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/employees")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class AdminUserController {
    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ApiResponse<List<AdminUserResponse>> findAll() {
        return ApiResponse.success(adminUserService.findAll());
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminUserResponse> findById(@PathVariable long id) {
        return ApiResponse.success(adminUserService.findById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminUserResponse> create(
            @Valid @RequestBody AdminUserCreateRequest request
    ) {
        return ApiResponse.success(adminUserService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AdminUserResponse> update(
            @PathVariable long id,
            @Valid @RequestBody AdminUserUpdateRequest request
    ) {
        return ApiResponse.success(adminUserService.update(id, request));
    }

    @PutMapping("/{id}/password")
    public ApiResponse<Void> resetPassword(
            @PathVariable long id,
            @Valid @RequestBody AdminPasswordResetRequest request
    ) {
        adminUserService.resetPassword(id, request);
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @PathVariable long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        adminUserService.delete(id, Long.parseLong(jwt.getClaimAsString("uid")));
        return ApiResponse.success();
    }
}
