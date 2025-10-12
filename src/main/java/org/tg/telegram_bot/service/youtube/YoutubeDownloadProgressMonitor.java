package org.tg.telegram_bot.service.youtube;

import lombok.extern.slf4j.Slf4j;
import org.tg.telegram_bot.service.factory.AnswerFactory;
import org.tg.telegram_bot.telegram.TelegramBot;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Монитор процесса yt-dlp:
 * - читает stdout yt-dlp
 * - парсит прогресс "[download] 12.3% of 123.4MiB"
 * - каждые 10 сек отправляет сообщение в Telegram
 * - сообщает о начале и завершении загрузки
 */
@Slf4j
public class YoutubeDownloadProgressMonitor implements Runnable {

    private static final Pattern PROGRESS_PATTERN =
            Pattern.compile("\\[download\\]\\s+([0-9\\.]+)%.*?of\\s+([0-9\\.A-Za-z]+)");

    private final InputStream processStream;
    private final String client;
    private final long chatId;
    private final TelegramBot telegramBot;
    private final AnswerFactory answerFactory;

    private final AtomicReference<String> lastProgress = new AtomicReference<>("0%");
    private Instant lastNotify = Instant.now();
    private String currentPhase = "🎥 Видео"; // по умолчанию

    public YoutubeDownloadProgressMonitor(InputStream processStream,
                                          String client,
                                          long chatId,
                                          TelegramBot telegramBot,
                                          AnswerFactory answerFactory) {
        this.processStream = processStream;
        this.client = client;
        this.chatId = chatId;
        this.telegramBot = telegramBot;
        this.answerFactory = answerFactory;
    }

    @Override
    public void run() {
        try (BufferedReader reader =
                     new BufferedReader(new InputStreamReader(processStream, StandardCharsets.UTF_8))) {

            sendTelegram("🚀 Начинаю загрузку видео (720p)…");

            boolean videoStarted = false;
            boolean audioStarted = false;
            boolean mergingStarted = false;
            String lastPercent = "0%";
            String lastSize = "";

            String line;
            while ((line = reader.readLine()) != null) {

                // определяем начало этапов
                if (!videoStarted && line.contains("Destination:") && line.contains(".mp4")) {
                    videoStarted = true;
                    sendTelegram("🎬 Начата загрузка видео-потока…");
                } else if (!audioStarted && line.contains("Destination:") && line.contains(".m4a")) {
                    audioStarted = true;
                    sendTelegram("🎧 Начата загрузка аудио-потока…");
                } else if (!mergingStarted && line.contains("Merging formats")) {
                    mergingStarted = true;
                    sendTelegram("🧩 Объединение видео и аудио…");
                }

                Matcher m = PROGRESS_PATTERN.matcher(line);
                if (m.find()) {
                    lastPercent = m.group(1);
                    lastSize = m.group(2);
                    log.info("[yt-dlp][{}] {} — {}", client, lastPercent, lastSize);
                }
            }

            String finalProgress = lastPercent + "% (" + lastSize + ")";
            sendTelegram("✅ Загрузка завершена " + finalProgress);

        } catch (IOException e) {
            log.warn("Ошибка чтения потока yt-dlp [{}]: {}", client, e.getMessage());
            sendTelegram("❌ Ошибка при скачивании видео: " + e.getMessage());
        }
    }

    /**
     * Безопасно отправляет уведомление пользователю.
     */
    void sendTelegram(String text) {
        try {
            telegramBot.sendObject(answerFactory.sendMessage(chatId, text, null));
        } catch (Exception e) {
            log.warn("Не удалось отправить сообщение о прогрессе: {}", e.getMessage());
        }
    }
}
