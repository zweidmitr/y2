package org.tg.telegram_bot.service.command;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Message;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@AllArgsConstructor
public class TelegramCommandDispatcher {
    private final List<TelegramCommandHandler> telegramCommandHandlers;

    public List<BotApiMethod<?>> processCommand(Message message) {
        String text = message.getText().trim();
        String command = text.split("\\s+")[0];

        var handler = telegramCommandHandlers.stream()
                .filter(c -> c.getSupportedCommands().getCommandValue().equals(command))
                .findAny();

        if (handler.isEmpty()) {
            return List.of(SendMessage.builder()
                    .chatId(message.getChatId())
                    .text("❌ Не поддерживаемая команда: %s".formatted(command))
                    .build());
        }

        return handler.orElseThrow().processCommand(message);
    }
    public boolean isCommand(Message message){
        return message.hasText()
                && message.getText().startsWith("/")
                && (isSupportedCommand(message.getText()) || message.getText().startsWith("/add"));
    }

    private boolean isSupportedCommand(String command) {
        Set<String> enumsName = Arrays.stream(TelegramCommands.values())
                .map(TelegramCommands::getCommandValue)
                .collect(Collectors.toSet());
        return enumsName.contains(command);
    }
}
