package com.example.takeout.server.identity;

import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    public long id(Jwt jwt) {
        String userId = jwt.getClaimAsString("uid");
        try {
            return Long.parseLong(userId);
        } catch (NumberFormatException exception) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "invalid user identity");
        }
    }
}
