package org.tg.telegram_bot.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "youtube_channels")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class YoutubeChannel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "telegram_user_id", nullable = false)
    private TelegramUser user;

    @Column(name = "channel_id")
    private String channelId;

    @Column(name = "channel_url", nullable = false)
    private String channelUrl;

    @Column(name = "channel_title")
    private String channelTitle;

    @Column(name = "added_at", nullable = false)
    private LocalDateTime addedAt;
}
