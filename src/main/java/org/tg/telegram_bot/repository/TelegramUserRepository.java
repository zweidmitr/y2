package org.tg.telegram_bot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.tg.telegram_bot.entity.TelegramUser;

public interface TelegramUserRepository extends JpaRepository<TelegramUser, Long> {
    @Query("""
            select u from TelegramUser u
                            where u.chatId = :chatId
            """)
    TelegramUser findByChatId(@Param("chatId") Long chatId);
}
