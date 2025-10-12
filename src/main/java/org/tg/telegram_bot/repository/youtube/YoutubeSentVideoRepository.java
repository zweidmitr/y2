package org.tg.telegram_bot.repository.youtube;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.tg.telegram_bot.entity.YoutubeSentVideo;

import java.util.List;

@Repository
public interface YoutubeSentVideoRepository extends JpaRepository<YoutubeSentVideo, Long> {

    boolean existsByChatIdAndVideoId(Long chatId, String videoId);

    List<YoutubeSentVideo> findAllByChatId(Long chatId);

    @Query("""
            
            SELECT COUNT(v) > 0\s
            FROM YoutubeSentVideo v
            WHERE v.chatId = :chatId AND v.videoId = :videoId
            """)
    boolean existsByUserChatIdAndVideoId(@Param("chatId") Long chatId, @Param("videoId") String videoId);

}
