package org.tg.telegram_bot.service.command.handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.tg.telegram_bot.service.command.TelegramCommandHandler;
import org.tg.telegram_bot.service.command.TelegramCommands;
import org.tg.telegram_bot.service.factory.AnswerFactory;
import org.tg.telegram_bot.service.user.TelegramUserService;
import org.tg.telegram_bot.service.youtube.YoutubeApiService;
import org.tg.telegram_bot.service.youtube.YoutubeChannelService;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AddChannelCommandHandler implements TelegramCommandHandler {

    private final TelegramUserService telegramUserService;
    private final YoutubeChannelService youtubeChannelService;
    private final YoutubeApiService youtubeApiService;
    private final AnswerFactory answerFactory;

    private static final String HELP_MESSAGE = """
        🧩 Чтобы добавить YouTube-канал для отслеживания, отправь команду в формате:
        /addchannel <ссылка_на_канал>
        
        🔹 Пример:
        /addchannel https://www.youtube.com/@EugeneSuleimanov
        """;

    @Override
    public List<BotApiMethod<?>> processCommand(Message message) {
        List<BotApiMethod<?>> result = new ArrayList<>();
        var user = telegramUserService.checkUser(message.getFrom(), message.getChatId());

        String text = message.getText().trim();
        String[] parts = text.split("\\s+");

        if (parts.length < 2) {
            result.add(answerFactory.sendMessage(message.getChatId(), HELP_MESSAGE, null));
            return result;
        }

        String channelUrl = parts[1];
        log.info("Пользователь {} добавляет канал {}", user.getUsername(), channelUrl);

        try {
            var channelInfoOpt = youtubeApiService.getChannelInfoByUrl(channelUrl);
            if (channelInfoOpt.isEmpty()) {
                result.add(answerFactory.sendMessage(
                        message.getChatId(),
                        "⚠️ Не удалось получить информацию о канале. Проверь ссылку.",
                        null
                ));
                return result;
            }

            var channelInfo = channelInfoOpt.get();
            youtubeChannelService.addChannel(user, channelUrl, channelInfo.title(), channelInfo.channelId());

            result.add(answerFactory.sendMessage(
                    message.getChatId(),
                    String.format("✅ Канал добавлен:\n*%s*\n%s",
                            channelInfo.title(), channelUrl),null
            ));
        } catch (Exception e) {
            log.warn("Ошибка при добавлении канала: {}", e.getMessage());
            result.add(answerFactory.sendMessage(
                    message.getChatId(),
                    "⚠️ Не удалось добавить канал: " + e.getMessage(),
                    null
            ));
        }

        return result;
    }

    @Override
    public TelegramCommands getSupportedCommands() {
        return TelegramCommands.ADD_CHANNEL;
    }
}
