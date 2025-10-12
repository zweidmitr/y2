package org.tg.telegram_bot.repository.youtube;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.tg.telegram_bot.dto.YoutubeChannelDto;
import org.tg.telegram_bot.entity.TelegramUser;
import org.tg.telegram_bot.entity.YoutubeChannel;

import java.util.List;
import java.util.Optional;

@Repository
public interface YoutubeChannelRepository extends JpaRepository<YoutubeChannel, Long> {

    List<YoutubeChannel> findAllByUser(TelegramUser user);

    Optional<YoutubeChannel> findByUserAndChannelUrl(TelegramUser user, String channelUrl);

    boolean existsByUserAndChannelUrl(TelegramUser user, String channelUrl);

    @Query("""
        SELECT new org.tg.telegram_bot.dto.YoutubeChannelDto(
            c.id,
            c.channelId,
            c.channelUrl,
            c.channelTitle,
            u.chatId
        )
        FROM YoutubeChannel c
        JOIN c.user u
        """)
    List<YoutubeChannelDto> findAllWithUserChat();
}
