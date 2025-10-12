package org.tg.telegram_bot.telegram;

import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.Serializable;

public interface TelegramBotApi {
    void sendObject(Object obj);
    Serializable executeRaw(Object obj) throws TelegramApiException;
    boolean deleteMessage(long chatId, long messageId) throws TelegramApiException;
}
