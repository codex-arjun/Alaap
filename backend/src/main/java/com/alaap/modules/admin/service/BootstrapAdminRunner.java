package com.alaap.modules.admin.service;

import com.alaap.modules.admin.entity.AdminUser;
import com.alaap.modules.admin.repository.AdminUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BootstrapAdminRunner implements ApplicationRunner {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${alaap.bootstrap-admin.username:superadmin}")
    private String username;

    @Value("${alaap.bootstrap-admin.full-name:Alaap Super Administrator}")
    private String fullName;

    @Value("${alaap.bootstrap-admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (password == null || password.isBlank()) {
            log.info("BOOTSTRAP_ADMIN_PASSWORD not set; skipping automatic admin user seeding");
            return;
        }
        if (adminUserRepository.existsByUsernameIgnoreCase(username)) {
            return;
        }
        adminUserRepository.save(AdminUser.builder()
                .username(username.trim().toLowerCase())
                .fullName(fullName.trim())
                .passwordHash(passwordEncoder.encode(password))
                .role(AdminUser.Role.SUPER_ADMIN)
                .active(true)
                .build());
        log.info("Bootstrapped initial admin user '{}'", username);
    }
}
