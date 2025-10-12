package org.tg.telegram_bot.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;


@Entity
@Table(name = "telegram_users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
public class TelegramUser {

    @Id
    private Long id; // Telegram user ID (уникальный идентификатор пользователя)

    private Long chatId; // ID чата, в котором пользователь взаимодействует с ботом

    private String firstName;

    private String lastName;

    private String username;

    private String languageCode;

    private Boolean isBot;

    private Boolean isPremium;

    private Boolean blocked = true; // по умолчанию пользователь считается заблокированным

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<YoutubeChannel> youtubeChannels = new ArrayList<>();
}
