package org.tg.telegram_bot.service.command.handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.tg.telegram_bot.service.user.TelegramUserService;
import org.tg.telegram_bot.service.command.TelegramCommandHandler;
import org.tg.telegram_bot.service.command.TelegramCommands;
import org.tg.telegram_bot.service.factory.AnswerFactory;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class StartCommandHandler implements TelegramCommandHandler {
    private final TelegramUserService telegramUserService;
    private final AnswerFactory answerFactory;
    private final String START_MESSAGE = """
        👋 Привет! Этот бот сделан как хобби и доступен «как есть».

        ⚠️ Используя этого бота, ты соглашаешься с тем, что делаешь это на свой страх и риск. 
        Автор не несёт ответственности за возможные последствия использования.

        Если всё ок — просто продолжай
        """;

    @Override
    public List<BotApiMethod<?>> processCommand(Message message) {
        List<BotApiMethod<?>> result = new ArrayList<>();
        telegramUserService.checkUser(message.getFrom(), message.getChatId());

        result.add(answerFactory.sendMessage(message.getChatId(), START_MESSAGE, null));
        return result;
    }

    @Override
    public TelegramCommands getSupportedCommands() {
        return TelegramCommands.START_COMMAND;
    }
}
