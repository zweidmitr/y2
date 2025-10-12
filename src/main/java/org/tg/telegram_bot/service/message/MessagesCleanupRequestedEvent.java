package org.tg.telegram_bot.service.message;

import java.util.List;

public record MessagesCleanupRequestedEvent(Object source, Long chatId, List<Long> messageIds) {
}
