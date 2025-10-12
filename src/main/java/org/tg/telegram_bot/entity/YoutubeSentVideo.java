package org.tg.telegram_bot.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "youtube_sent_videos")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class YoutubeSentVideo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "video_id", nullable = false)
    private String videoId; // Уникальный ID видео на YouTube

    @Column(name = "video_title")
    private String videoTitle;

    @Column(name = "video_url", nullable = false)
    private String videoUrl; // https://youtu.be/<id>

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;

    @Column(name = "chat_id", nullable = false)
    private Long chatId;

    @Column(name = "file_id")
    private String fieldId;
}
