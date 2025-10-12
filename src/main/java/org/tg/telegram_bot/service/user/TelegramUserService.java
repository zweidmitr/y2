package org.tg.telegram_bot.service.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.User;
import org.tg.telegram_bot.entity.TelegramUser;
import org.tg.telegram_bot.repository.TelegramUserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramUserService {
    private final TelegramUserRepository telegramUserRepository;

    public TelegramUser getByChatId(Long chatId) {
        return telegramUserRepository.findByChatId(chatId);
    }

    public TelegramUser saveUser(User user, Long chatId) {
        if (user == null) {
            log.warn("Попытка сохранить null-пользователя");
            return null;
        }

        TelegramUser telegramUser = TelegramUser.builder()
                .id(user.getId())
                .chatId(chatId)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .username(user.getUserName())
                .languageCode(user.getLanguageCode())
                .isBot(user.getIsBot())
                .isPremium(user.getIsPremium() != null && user.getIsPremium())
                .blocked(true) // по умолчанию заблокирован
                .build();

        var saved =  telegramUserRepository.save(telegramUser);
        log.info("Сохранён Telegram-пользователь: id={}, username={}", user.getId(), user.getUserName());
        return saved;
    }

    public TelegramUser checkUser (User user, Long chatId) {
        TelegramUser userFromBase = telegramUserRepository.findByChatId(chatId);
        if (userFromBase == null) {
            return saveUser(user, chatId);
        }
        return userFromBase;
    }

}
