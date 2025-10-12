package org.tg.telegram_bot.telegram;

import lombok.SneakyThrows;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;
import org.tg.telegram_bot.service.message.MessageLogService;
import org.tg.telegram_bot.service.update_handler.UpdateHandler;

import java.util.List;
import java.util.concurrent.Executor;

@Configuration
public class TelegramBotConfig {

    @Bean
    @SneakyThrows
    public TelegramBot telegramBot(@Value("${bot.token}") String botToken,
                                   @Value("${bot.name}") String botName,
                                   Executor botExecutor,
                                   List<UpdateHandler> handlers,
                                   MessageLogService messageLogService) {
        var bot = new TelegramBot(botToken, botName, botExecutor, handlers, messageLogService);
        telegramBotsApi().registerBot(bot);
        return bot;
    }

    @SneakyThrows
    public TelegramBotsApi telegramBotsApi() {
        return new TelegramBotsApi(DefaultBotSession.class);
    }
}
