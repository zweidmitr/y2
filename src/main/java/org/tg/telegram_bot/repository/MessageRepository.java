package org.tg.telegram_bot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.tg.telegram_bot.entity.TelegramMessage;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<TelegramMessage, Long> {

    @Query("""
            FROM TelegramMessage tm 
                        WHERE tm.messageId = :messageId
                                    AND tm.isDeleted = FALSE
            """)
    Optional<TelegramMessage> findByMessageId(@Param("messageId") Integer messageId);

    @Query(value = """
            SELECT tm.message_id
            FROM telegram_messages tm
            WHERE tm.chat_id = :chatId
              AND tm.message_id <> :excludeMessageId AND tm.is_deleted = FALSE AND tm.is_video = FALSE
              ORDER BY tm.date DESC
            """, nativeQuery = true)
    List<Long> findAllNotDeletedIdsInChatExcept(
            @Param("chatId") Long chatId,
            @Param("excludeMessageId") Long excludeMessageId);

    @Modifying
    @Query("""
               update TelegramMessage tm
               set tm.isDeleted = true
               where tm.chatId = :chatId
                 and tm.messageId in :ids
            """)
    int markDeletedByIds(
            @Param("chatId") Long chatId,
            @Param("ids") List<Long> ids
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
               delete from TelegramMessage tm
               where tm.isDeleted = true
                 and tm.date < :threshold
            """)
    int deleteAllDeletedBefore(@Param("threshold") LocalDateTime threshold);
}
