package org.tg.telegram_bot.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@Entity
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "telegram_messages")
public class TelegramMessage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", unique = true, nullable = false)
    private Long id;
    @Column(name = "chat_id")
    private Long chatId;
    @Column(name = "message_id")
    private Long messageId;
    @Column(name = "first_name")
    private String firstName;
    @Column(name = "text", columnDefinition = "text")
    private String text;
    @Column(name = "date")
    private LocalDateTime date;
    @Column(name = "is_deleted")
    private Boolean isDeleted;
    @Column(name = "is_video", nullable = false)
    private Boolean isVideo = false;
}
