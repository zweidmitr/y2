package org.tg.telegram_bot.service.command.handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.tg.telegram_bot.entity.YoutubeChannel;
import org.tg.telegram_bot.service.command.TelegramCommandHandler;
import org.tg.telegram_bot.service.command.TelegramCommands;
import org.tg.telegram_bot.service.factory.AnswerFactory;
import org.tg.telegram_bot.service.user.TelegramUserService;
import org.tg.telegram_bot.service.youtube.YoutubeChannelService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteChannelCommandHandler implements TelegramCommandHandler {

    private final TelegramUserService telegramUserService;
    private final YoutubeChannelService youtubeChannelService;
    private final AnswerFactory answerFactory;

    private static final String EMPTY_LIST_MESSAGE = """
        📭 У тебя пока нет добавленных каналов.
        
        Добавь первый канал командой:
        /addchannel <ссылка_на_канал>
        """;

    @Override
    public List<BotApiMethod<?>> processCommand(Message message) {
        List<BotApiMethod<?>> result = new ArrayList<>();

        var user = telegramUserService.checkUser(message.getFrom(), message.getChatId());
        var channels = youtubeChannelService.getUserChannels(user);

        if (channels.isEmpty()) {
            result.add(answerFactory.sendMessage(message.getChatId(), EMPTY_LIST_MESSAGE, null));
            return result;
        }

        StringBuilder sb = new StringBuilder("🗑 *Выбери канал для удаления:*\n\n");
        InlineKeyboardMarkup keyboard = buildDeleteKeyboard(channels);

        for (int i = 0; i < channels.size(); i++) {
            var ch = channels.get(i);
            sb.append(i + 1)
                    .append(". ")
                    .append(ch.getChannelTitle() != null ? ch.getChannelTitle() : "Без названия")
                    .append("\n")
                    .append(ch.getChannelUrl())
                    .append("\n\n");
        }

        result.add(answerFactory.sendMessage(message.getChatId(), sb.toString(), keyboard));
        return result;
    }

    @Override
    public TelegramCommands getSupportedCommands() {
        return TelegramCommands.DELETE_CHANNEL;
    }

    private InlineKeyboardMarkup buildDeleteKeyboard(List<YoutubeChannel> channels) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (YoutubeChannel channel : channels) {
            InlineKeyboardButton button = InlineKeyboardButton.builder()
                    .text("🗑 Удалить " + (channel.getChannelTitle() != null
                            ? channel.getChannelTitle()
                            : channel.getChannelUrl()))
                    .callbackData("delete_channel:" + channel.getId()) // 👈 callback
                    .build();

            rows.add(Collections.singletonList(button));
        }

        return InlineKeyboardMarkup.builder().keyboard(rows).build();
    }
}
