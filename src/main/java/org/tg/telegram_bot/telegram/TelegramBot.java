package org.tg.telegram_bot.telegram;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.BotApiMethod;
import org.telegram.telegrambots.meta.api.methods.send.*;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.*;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.tg.telegram_bot.service.message.MessageLogService;
import org.tg.telegram_bot.service.update_handler.UpdateHandler;

import java.io.*;
import java.io.Serializable;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Slf4j
@RequiredArgsConstructor
public class TelegramBot extends TelegramLongPollingBot implements TelegramBotApi {
    private final Executor botExecutor;
    private final List<UpdateHandler> handlers;
    private String botName;
    private MessageLogService messageLogService;

    public TelegramBot(DefaultBotOptions options, String botToken, String botName, Executor botExecutor,
                       List<UpdateHandler> handlers, MessageLogService messageLogService) {
        super(options, botToken);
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
        for (var obj : results) sendObject(obj);
    }

    @Override
    public void sendObject(Object obj) {
        if (obj == null) return;
        try {
            Serializable res = executeCore(obj);
            logIfMessage(obj, res);
        } catch (TelegramApiException e) {
            if (obj instanceof DeleteMessage) throw new RuntimeException(e);
            log.error("Ошибка при выполнении метода", e);
        }
    }

    private Serializable executeCore(Object obj) throws TelegramApiException {
        if (obj instanceof SendPhoto sp) return execute(sp);
        if (obj instanceof EditMessageMedia em) return execute(em);
        if (obj instanceof EditMessageCaption ec) return execute(ec);
        if (obj instanceof DeleteMessage dm) return execute(dm);
        if (obj instanceof BotApiMethod<?> m) return execute(m);
        if (obj instanceof SendVideo sv) return execute(sv);
        if (obj instanceof SendDocument sd) return execute(sd);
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
        logIfMessage(obj, res);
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
        msg.setText("Извините, произошла внутренняя ошибка. Попробуйте чуть позже.");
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

    @Override
    public String getBotUsername() {
        return botName;
    }

    // =============================================================
    // ✅ Новый метод: потоковая отправка больших файлов
    // =============================================================
    public String sendLargeDocument(Long chatId, File file, String caption) throws IOException {
        String url = "https://api.telegram.org/bot" + getBotToken() + "/sendDocument";
        String boundary = "----TG" + System.currentTimeMillis();

        int attempts = 2;
        IOException last = null;

        while (attempts-- > 0) {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setDoOutput(true);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            connection.setRequestProperty("Connection", "keep-alive");
            connection.setChunkedStreamingMode(256 * 1024); // 🔹 256 KB чанки — меньше шанс обрыва

            try (OutputStream output = connection.getOutputStream();
                 PrintWriter writer = new PrintWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8), true)) {

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"chat_id\"\r\n\r\n")
                        .append(chatId.toString()).append("\r\n");

                if (caption != null && !caption.isBlank()) {
                    writer.append("--").append(boundary).append("\r\n");
                    writer.append("Content-Disposition: form-data; name=\"caption\"\r\n\r\n")
                            .append(caption).append("\r\n");
                }

                writer.append("--").append(boundary).append("\r\n");
                writer.append("Content-Disposition: form-data; name=\"document\"; filename=\"")
                        .append(file.getName()).append("\"\r\n");
                writer.append("Content-Type: video/mp4\r\n\r\n");
                writer.flush();

                try (InputStream input = new FileInputStream(file)) {
                    input.transferTo(output);
                }
                output.flush();

                writer.append("\r\n--").append(boundary).append("--\r\n");
                writer.flush();
            }

            int code = connection.getResponseCode();
            String response = readStream(code == 200 ? connection.getInputStream() : connection.getErrorStream());
            if (code == 200 && response.contains("\"ok\":true")) {
                JSONObject json = new JSONObject(response);
                return json.getJSONObject("result").getJSONObject("document").getString("file_id");
            } else {
                last = new IOException("Telegram response " + code + ": " + response);
                log.warn("⚠️ Попытка отправки не удалась ({}), повтор...", code);
            }
        }

        throw last != null ? last : new IOException("Не удалось отправить документ");
    }

    private String readStream(InputStream stream) throws IOException {
        if (stream == null) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        }
    }
}
