package org.tg.telegram_bot.service.message;

import org.telegram.telegrambots.meta.api.objects.Message;

public interface MessageLogService {
    void logSentMessage(Message message);
}
