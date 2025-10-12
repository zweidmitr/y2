package org.tg.telegram_bot.service.update_handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.tg.telegram_bot.service.CallBackData;
import org.tg.telegram_bot.service.user.TelegramUserService;
import org.tg.telegram_bot.service.factory.AnswerFactory;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateCallbackHandler implements UpdateHandler {
    private final TelegramUserService telegramUserService;
    private final AnswerFactory answerFactory;

    private static final String BLOCKED_TEXT = """
            Ваш доступ к чату был временно приостановлен.
            Если у вас есть вопросы, пожалуйста, свяжитесь с нами.
            """;

    @Override
    public boolean supports(Update update) {
        if (!update.hasCallbackQuery()) return false;
        String data = update.getCallbackQuery().getData();
        // ловим всё, что **не** по recipe — просто инвертируем
        return !CallBackData.isCallbackData(data);
    }

    @Override
    public List<Object> handle(Update update) {
        CallbackQuery cb = update.getCallbackQuery();
        Long chatId = cb.getMessage().getChatId();

        var tgUser = telegramUserService.getByChatId(chatId);
        if (tgUser != null && Boolean.TRUE.equals(tgUser.getBlocked())) {
            return List.of(answerFactory.sendMessage(chatId, BLOCKED_TEXT, null));
        }

        // логика обработки «остальных» callback-запросов
        // Например: switch по cb.getData() и т.д.
        return List.of();
    }
}
