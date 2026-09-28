package com.example.takeout.server.identity.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.model.admin.AdminRole;
import com.example.takeout.model.admin.AdminUser;
import com.example.takeout.server.shared.BootstrapAdminProperties;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final AdminUserMapper adminUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final BootstrapAdminProperties properties;

    public AdminBootstrapRunner(
            AdminUserMapper adminUserMapper,
            PasswordEncoder passwordEncoder,
            BootstrapAdminProperties properties
    ) {
        this.adminUserMapper = adminUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Long count = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, properties.username()));
        if (count > 0) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        AdminUser user = new AdminUser();
        user.setUsername(properties.username());
        user.setPasswordHash(passwordEncoder.encode(properties.password()));
        user.setDisplayName(properties.displayName());
        user.setRole(AdminRole.ADMIN);
        user.setEnabled(true);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        try {
            adminUserMapper.insert(user);
            log.info("Created bootstrap administrator account: {}", properties.username());
        } catch (DuplicateKeyException exception) {
            log.info("Bootstrap administrator already created by another instance");
        }
    }
}
