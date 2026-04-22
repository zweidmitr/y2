package org.tg.telegram_bot.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.tg.telegram_bot.entity.AppUser;
import org.tg.telegram_bot.repository.AppUserRepository;

@Component
public class BootstrapAdminInitializer implements CommandLineRunner {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppBootstrapProperties properties;

    public BootstrapAdminInitializer(AppUserRepository appUserRepository,
                                     PasswordEncoder passwordEncoder,
                                     AppBootstrapProperties properties) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    public void run(String... args) {
        if (appUserRepository.existsByUsername(properties.getUsername())) {
            return;
        }

        AppUser user = new AppUser();
        user.setUsername(properties.getUsername());
        user.setPasswordHash(passwordEncoder.encode(properties.getPassword()));
        user.setEnabled(true);
        appUserRepository.save(user);
    }
}
