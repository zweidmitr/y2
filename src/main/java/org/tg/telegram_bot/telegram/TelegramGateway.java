package org.tg.telegram_bot.telegram;

public interface TelegramGateway {
    void delete(long chatId, long messageId);
}
