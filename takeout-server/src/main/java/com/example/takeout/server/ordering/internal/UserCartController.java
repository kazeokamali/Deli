package com.example.takeout.server.ordering.internal;

import com.example.takeout.common.ApiResponse;
import com.example.takeout.model.cart.CartItemAddRequest;
import com.example.takeout.model.cart.CartItemUpdateRequest;
import com.example.takeout.model.cart.CartResponse;
import com.example.takeout.model.cart.CartSelectionRequest;
import com.example.takeout.server.shared.OpenApiConfig;
import com.example.takeout.server.identity.CurrentUser;
import com.example.takeout.server.ordering.internal.CartService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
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
@RequestMapping("/api/user/cart")
@PreAuthorize("hasRole('USER')")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class UserCartController {
    private final CartService cartService;
    private final CurrentUser currentUser;

    public UserCartController(CartService cartService, CurrentUser currentUser) {
        this.cartService = cartService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public ApiResponse<CartResponse> findCart(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success(cartService.findCart(currentUser.id(jwt)));
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CartResponse> addItem(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CartItemAddRequest request
    ) {
        return ApiResponse.success(cartService.addItem(currentUser.id(jwt), request));
    }

    @PutMapping("/items/{id}")
    public ApiResponse<CartResponse> updateItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody CartItemUpdateRequest request
    ) {
        return ApiResponse.success(cartService.updateItem(currentUser.id(jwt), id, request));
    }

    @PutMapping("/selection")
    public ApiResponse<CartResponse> updateSelection(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CartSelectionRequest request
    ) {
        return ApiResponse.success(
                cartService.updateSelection(currentUser.id(jwt), request.selected())
        );
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<CartResponse> deleteItem(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id
    ) {
        return ApiResponse.success(cartService.deleteItem(currentUser.id(jwt), id));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal Jwt jwt) {
        cartService.clear(currentUser.id(jwt));
    }
}
