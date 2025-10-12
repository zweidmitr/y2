package org.tg.telegram_bot.service.update_handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.tg.telegram_bot.entity.TelegramUser;
import org.tg.telegram_bot.service.CallBackData;
import org.tg.telegram_bot.service.user.TelegramUserService;
import org.tg.telegram_bot.service.factory.AnswerFactory;
import org.tg.telegram_bot.service.youtube.YoutubeChannelService;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateCallbackHandler implements UpdateHandler {

    private final TelegramUserService telegramUserService;
    private final YoutubeChannelService youtubeChannelService;
    private final AnswerFactory answerFactory;

    private static final String BLOCKED_TEXT = """
            Ваш доступ к чату был временно приостановлен.
            Если у вас есть вопросы, пожалуйста, свяжитесь с нами.
            """;

    @Override
    public boolean supports(Update update) {
        if (!update.hasCallbackQuery()) return false;
        String data = update.getCallbackQuery().getData();
        return CallBackData.isCallbackData(data);
    }

    @Override
    public List<Object> handle(Update update) {
        CallbackQuery cb = update.getCallbackQuery();
        Long chatId = cb.getMessage().getChatId();
        String data = cb.getData();

        var tgUser = telegramUserService.getByChatId(chatId);
        if (tgUser != null && Boolean.TRUE.equals(tgUser.getBlocked())) {
            return List.of(answerFactory.sendMessage(chatId, BLOCKED_TEXT, null));
        }

        // 🔹 Обработка удаления канала
        if (data.startsWith("delete_channel:")) {
            return handleDeleteChannelCallback(tgUser, chatId, data);
        }

        // 🔹 тут можно добавить другие callback-ветки при необходимости
        return List.of();
    }

    private List<Object> handleDeleteChannelCallback(TelegramUser user, Long chatId, String data) {
        try {
            Long channelId = Long.parseLong(data.split(":")[1]);

            var channelOpt = youtubeChannelService.getChannelByIdAndUser(channelId, user);
            if (channelOpt.isEmpty()) {
                return List.of(answerFactory.sendMessage(
                        chatId,
                        "⚠️ Канал не найден или уже удалён.",
                        null
                ));
            }

            var channel = channelOpt.get();
            youtubeChannelService.removeChannelById(user, channelId);
            log.info("Пользователь {} удалил канал {} ({})",
                    user.getUsername(),
                    channel.getChannelTitle(),
                    channel.getChannelUrl()
            );

            String message = String.format("""
            ✅ Канал удалён:
            *%s*
            %s
            """,
                    textUtilSafe(channel.getChannelTitle()),
                    channel.getChannelUrl()
            );

            return List.of(answerFactory.sendMessage(chatId, message, null));

        } catch (Exception e) {
            log.error("Ошибка при удалении канала: {}", e.getMessage());
            return List.of(answerFactory.sendMessage(
                    chatId,
                    "⚠️ Ошибка при удалении канала.",
                    null
            ));
        }
    }

    private String textUtilSafe(String text) {
        return text == null ? "" : text.replaceAll("([_*\\[\\]()~`>#+\\-=|{}.!])", "\\\\$1");
    }
}
