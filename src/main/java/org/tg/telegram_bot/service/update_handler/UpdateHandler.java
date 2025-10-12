package org.tg.telegram_bot.service.update_handler;

import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;

public interface UpdateHandler {
    /**
     * Проверяет, может ли этот обработчик обработать данное обновление
     */
    boolean supports(Update update);

    /**
     * Обрабатывает обновление и возвращает список ответов
     * — для фотографий: SendPhoto, EditMessageMedia, EditMessageCaption, DeleteMessage
     * — для текстовых ответов: BotApiMethod<?>
     */
    List<Object> handle(Update update);
}
