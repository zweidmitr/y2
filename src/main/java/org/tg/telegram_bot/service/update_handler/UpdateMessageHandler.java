package org.tg.telegram_bot.service.update_handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.tg.telegram_bot.service.user.TelegramUserService;
import org.tg.telegram_bot.service.command.TelegramCommandDispatcher;
import org.tg.telegram_bot.service.factory.AnswerFactory;
import org.tg.telegram_bot.service.message.MessageLogService;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateMessageHandler implements UpdateHandler {
    private final TelegramCommandDispatcher commandDispatcher;
    private final TelegramUserService telegramUserService;
    private final AnswerFactory answerFactory;
    private final MessageLogService messageLogService;
    private final String MESSAGE = """
            Ваш доступ к чату был временно приостановлен. 
            Если у вас есть вопросы, пожалуйста, свяжитесь с нами.
            """;

    @Override
    public boolean supports(Update update) {
        return update.hasMessage();
    }

    @Override
    public List<Object> handle(Update update) {
        Message message = update.getMessage();
        messageLogService.logSentMessage(message);
        User user = message.getFrom();
        Long chatId = message.getChatId();
        var tgUser = telegramUserService.checkUser(user, chatId);

        // Если пользователь заблокирован, возвращаем сообщение о блокировке
        if (Boolean.TRUE.equals(tgUser.getBlocked())) {
            return List.of(answerFactory.sendMessage(chatId, MESSAGE, null));
        }

        // Проверяем на команду
        if (commandDispatcher.isCommand(message)) {
            List<BotApiMethod<?>> cmds = commandDispatcher.processCommand(message);
            return new ArrayList<>(cmds);
        }
        return List.of();
    }
}
