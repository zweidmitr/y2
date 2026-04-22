package org.tg.telegram_bot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.tg.telegram_bot.entity.AppUser;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);
    boolean existsByUsername(String username);
}
