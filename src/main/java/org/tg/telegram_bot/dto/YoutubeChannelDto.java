package org.tg.telegram_bot.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

public record YoutubeChannelDto(
        Long channelId,
        String youtubeChannelId,
        String channelUrl,
        String channelTitle,
        Long chatId
) {}
