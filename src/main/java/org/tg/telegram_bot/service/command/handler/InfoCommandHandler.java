package org.tg.telegram_bot.service.command.handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.User;
import org.tg.telegram_bot.service.command.TelegramCommandHandler;
import org.tg.telegram_bot.service.command.TelegramCommands;
import org.tg.telegram_bot.service.factory.AnswerFactory;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InfoCommandHandler implements TelegramCommandHandler {
    private final AnswerFactory answerFactory;

    @Override
    public List<BotApiMethod<?>> processCommand(Message message) {
        List<BotApiMethod<?>> result = new ArrayList<>();
        User user = message.getFrom();
        String userInfo = String.format("""
                        👤 Информация о пользователе:
                        - ID: %d
                        - Имя: %s
                        - Фамилия: %s
                        - Username: @%s
                        - Язык: %s
                        - Является ботом: %s
                        - Telegram Premium: %s
                        """,
                user.getId(),
                user.getFirstName() != null ? user.getFirstName() : "—",
                user.getLastName() != null ? user.getLastName() : "—",
                user.getUserName() != null ? user.getUserName() : "—",
                user.getLanguageCode() != null ? user.getLanguageCode() : "—",
                user.getIsBot(),
                user.getIsPremium() != null && user.getIsPremium() ? "✅ Да" : "❌ Нет"
        );
        result.add(answerFactory.sendMessage(message.getChatId(), userInfo, null));

        return result;
    }

    @Override
    public TelegramCommands getSupportedCommands() {
        return TelegramCommands.INFO_COMMAND;
    }
}
