package org.tg.telegram_bot.telegram;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.DeleteMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageCaption;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageMedia;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.tg.telegram_bot.service.message.MessageLogService;
import org.tg.telegram_bot.service.update_handler.UpdateHandler;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Slf4j
@RequiredArgsConstructor
public class TelegramBot extends TelegramLongPollingBot   implements TelegramBotApi{
    private final Executor botExecutor;
    private final List<UpdateHandler> handlers;
    private String botName;
    private MessageLogService messageLogService;

    public TelegramBot(String botToken, String botName, Executor botExecutor,
                       List<UpdateHandler> handlers, MessageLogService messageLogService) {
        super(botToken);
        this.botName = botName;
        this.handlers = handlers;
        this.botExecutor = botExecutor;
        this.messageLogService = messageLogService;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update == null) return;
        Long chatId = getChatId(update);
        if (chatId == null) return;

        handlers.stream()
                .filter(h -> h.supports(update))
                .findFirst()
                .ifPresent(h ->
                        CompletableFuture
                                .supplyAsync(() -> h.handle(update), botExecutor)
                                .thenAcceptAsync(this::sendResults, botExecutor)
                                .exceptionally(ex -> {
                                    log.error("Ошибка при обработке обновления для chatId={}", chatId, ex);
                                    sendErrorMessage(chatId);
                                    return null;
                                }));
    }

    private void sendResults(List<Object> results) {
        for (var obj : results) {
            sendObject(obj);
        }
    }

    @Override
    public void sendObject(Object obj) {
        if (obj == null) return;
        try {
            Serializable res = executeCore(obj);
            logIfMessage(obj, res); // ← лог остаётся
        } catch (TelegramApiException e) {
            // для обычных отправок — просто логируем,
            // для Delete, если хочешь ловить в Gateway, можно пробросить:
            if (obj instanceof DeleteMessage) throw new RuntimeException(e);
            log.error("Ошибка при выполнении метода", e);
        }
    }

    private Serializable executeCore(Object obj) throws TelegramApiException {
        if (obj instanceof SendPhoto sp)          return execute(sp);
        if (obj instanceof EditMessageMedia em)   return execute(em);
        if (obj instanceof EditMessageCaption ec) return execute(ec);
        if (obj instanceof DeleteMessage dm)      return execute(dm);
        if (obj instanceof BotApiMethod<?> m)     return execute(m);
        throw new IllegalArgumentException("Unknown type: " + obj.getClass());
    }

    private void logIfMessage(Object req, Serializable res) {
        if (!(req instanceof DeleteMessage) && res instanceof org.telegram.telegrambots.meta.api.objects.Message sent) {
            messageLogService.logSentMessage(sent);
        }
    }

    @Override
    public Serializable executeRaw(Object obj) throws TelegramApiException {
        Serializable res = executeCore(obj);
        logIfMessage(obj, res); // ← лог тоже есть для не-Delete
        return res;
    }

    @Override
    public boolean deleteMessage(long chatId, long messageId) throws TelegramApiException {
        Boolean ok = (Boolean) executeCore(new DeleteMessage(String.valueOf(chatId), (int) messageId));
        return Boolean.TRUE.equals(ok);
    }

    private void sendErrorMessage(Long chatId) {
        var msg = new SendMessage();
        msg.setChatId(chatId.toString());
        msg.setText("Извините произошла внутренняя ошибка. Попробуйте чуть позже");
        try {
            execute(msg);
        } catch (TelegramApiException e) {
            log.error("Не смогли отправить сообщение об ошибке в chatId: {}", chatId);
        }
    }

    private Long getChatId(Update update) {
        if (Objects.nonNull(update.getMessage())) {
            return update.getMessage().getChatId();
        } else if (Objects.nonNull(update.getCallbackQuery())
                && Objects.nonNull(update.getCallbackQuery().getMessage())) {
            return update.getCallbackQuery().getMessage().getChatId();
        }
        return null;
    }

    /**
     * Обязательный ненужный метод
     */
    @Override
    public String getBotUsername() {
        return botName;
    }
}
