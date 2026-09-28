package com.example.takeout.server.ordering.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.address.UserAddressRequest;
import com.example.takeout.model.address.UserAddressResponse;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.identity.CurrentUser;
import com.example.takeout.server.ordering.internal.UserAddressService;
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
@RequestMapping("/api/user/addresses")
@PreAuthorize("hasRole('USER')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class UserAddressController {
    private final UserAddressService userAddressService;
    private final CurrentUser currentUser;

    public UserAddressController(
            UserAddressService userAddressService,
            CurrentUser currentUser
    ) {
        this.userAddressService = userAddressService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public ApiResponse<List<UserAddressResponse>> findAll(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ApiResponse.success(userAddressService.findAll(currentUser.id(jwt)));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserAddressResponse> findById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id
    ) {
        return ApiResponse.success(userAddressService.findById(currentUser.id(jwt), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserAddressResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UserAddressRequest request
    ) {
        return ApiResponse.success(userAddressService.create(currentUser.id(jwt), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<UserAddressResponse> update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody UserAddressRequest request
    ) {
        return ApiResponse.success(userAddressService.update(currentUser.id(jwt), id, request));
    }

    @PutMapping("/{id}/default")
    public ApiResponse<UserAddressResponse> setDefault(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id
    ) {
        return ApiResponse.success(userAddressService.setDefault(currentUser.id(jwt), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id
    ) {
        userAddressService.delete(currentUser.id(jwt), id);
        return ApiResponse.success();
    }
}
