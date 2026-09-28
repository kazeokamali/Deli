package com.example.takeout.server.identity.internal;

import com.example.takeout.model.admin.AdminUser;
import com.example.takeout.model.auth.LoginResponse;
import com.example.takeout.model.user.AppUser;
import com.example.takeout.model.user.UserSessionResponse;
import com.example.takeout.server.shared.JwtProperties;
import java.time.Instant;
import java.util.List;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class TokenService {
    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;

    public TokenService(JwtEncoder jwtEncoder, JwtProperties jwtProperties) {
        this.jwtEncoder = jwtEncoder;
        this.jwtProperties = jwtProperties;
    }

    public LoginResponse createAdminSession(AdminUser user) {
        String accessToken = createToken(
                user.getId(),
                user.getUsername(),
                user.getRole().name()
        );
        return new LoginResponse(
                accessToken,
                jwtProperties.ttl().toSeconds(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole()
        );
    }

    public UserSessionResponse createUserSession(AppUser user) {
        String accessToken = createToken(user.getId(), user.getUsername(), "USER");
        return new UserSessionResponse(
                accessToken,
                jwtProperties.ttl().toSeconds(),
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                "USER"
        );
    }

    private String createToken(long userId, String username, String role) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(jwtProperties.ttl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(username)
                .claim("uid", Long.toString(userId))
                .claim("roles", List.of(role))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder
                .encode(JwtEncoderParameters.from(header, claims))
                .getTokenValue();
    }
}
