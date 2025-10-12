package org.tg.telegram_bot.service.command;

import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.objects.Message;

import java.util.List;

public interface TelegramCommandHandler {
    List<BotApiMethod<?>> processCommand(Message message);

    TelegramCommands getSupportedCommands();
}
