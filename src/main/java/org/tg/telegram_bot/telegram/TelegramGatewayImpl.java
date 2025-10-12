package org.tg.telegram_bot.telegram;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;

@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramGatewayImpl implements TelegramGateway {
    private final TelegramBotApi telegramBotApi; // твой бот

    @Override
    public void delete(long chatId, long messageId) {
        try {
            telegramBotApi.deleteMessage(chatId, messageId);
        } catch (TelegramApiRequestException e) {
            String resp = e.getApiResponse();
            if (resp != null && resp.contains("message to delete not found")) {
                log.error("Already deleted: chatId={}, messageId={}", chatId, messageId);
                return;
            }
            log.error("Delete failed: chatId={}, messageId={}, resp={}", chatId, messageId, resp, e);
        } catch (TelegramApiException e) {
            log.error("Telegram API error on delete: chatId={}, messageId={}", chatId, messageId, e);
        } catch (RuntimeException e) {
            // если ты решил пробрасывать из sendObject для Delete
            log.error("Delete failed (runtime): chatId={}, messageId={}", chatId, messageId, e);
        }
    }
}
