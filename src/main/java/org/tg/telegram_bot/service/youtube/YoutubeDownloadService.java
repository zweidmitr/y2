package org.tg.telegram_bot.service.youtube;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.tg.telegram_bot.service.factory.AnswerFactory;
import org.tg.telegram_bot.telegram.TelegramBot;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class YoutubeDownloadService {
    private final TelegramBot telegramBot;
    private final AnswerFactory answerFactory;

    private static final long MIN_FILE_SIZE = 1024 * 100;        // 100 KB — отбрасываем пустые файлы
    private static final long MAX_FILE_SIZE_MB = 1800;           // 1.8 GB — лимит Telegram
    private static final String[] CLIENTS = {"tv", "android", "web"};

    public Optional<File> downloadVideo(String videoUrl, long chatId) {
        for (String client : CLIENTS) {
            Optional<File> file = tryDownload(videoUrl, client, chatId);
            if (file.isPresent()) return file;
        }
        return Optional.empty();
    }

    private Optional<File> tryDownload(String url, String client, long chatId) {
        try {
            Path tmp = Files.createTempFile("yt_video_", ".mp4");
            log.info("→ [{}] скачиваю {} (720p, ≤1.8 GB)", client, url);

            ProcessBuilder pb = new ProcessBuilder(
                    "/usr/bin/yt-dlp",
                    "--no-warnings",
                    "--newline",
                    "--force-overwrites", // обязательно, чтобы не пропускал пустые файлы
                    "--extractor-args", "youtube:player_client=" + client,
                    "--max-filesize", MAX_FILE_SIZE_MB + "M",
                    "-f", "bestvideo[height<=720]+bestaudio/best[height<=720]",
                    "--merge-output-format", "mp4",
                    "-o", tmp.toString(),
                    url
            );

            pb.redirectErrorStream(true);
            pb.environment().put("PYTHONIOENCODING", "utf-8");
            pb.environment().put("LC_ALL", "C.UTF-8");

            Process process = pb.start();

            // 🧩 отдельный поток для чтения вывода yt-dlp и уведомлений
            YoutubeDownloadProgressMonitor monitor = new YoutubeDownloadProgressMonitor(
                    process.getInputStream(),
                    client,
                    chatId,
                    telegramBot,
                    answerFactory
            );

            Thread progressThread = new Thread(monitor, "yt-dlp-progress-" + client);
            progressThread.start();

            // ждём завершения процесса с таймаутом
            boolean finished = process.waitFor(15, TimeUnit.MINUTES);
            if (!finished) {
                log.warn("yt-dlp завис — убиваю процесс [{}]", client);
                process.destroyForcibly();
                monitor.sendTelegram("⚠️ Скачивание остановлено (таймаут)");
                return Optional.empty();
            }

            progressThread.join(2000); // ждём, чтобы дочитать хвост лога
            int exitCode = process.exitValue();

            File file = tmp.toFile();
            if (exitCode != 0) {
                log.warn("yt-dlp завершился с кодом {} через {}", exitCode, client);
                Files.deleteIfExists(tmp);
                monitor.sendTelegram("❌ yt-dlp завершился с ошибкой");
                return Optional.empty();
            }

            if (!file.exists() || file.length() < MIN_FILE_SIZE) {
                log.warn("⚠ пустой файл ({} байт) через {}", file.length(), client);
                Files.deleteIfExists(tmp);
                monitor.sendTelegram("⚠️ Не удалось скачать видео (пустой файл)");
                return Optional.empty();
            }

            double mb = file.length() / 1_000_000.0;
            log.info("✔ скачано через {}: {} MB → {}", client, String.format("%.1f", mb), file.getName());
            monitor.sendTelegram(String.format("✅ Скачивание завершено: %.1f MB", mb));

            return Optional.of(file);

        } catch (Exception e) {
            log.error("Ошибка при скачивании [{}]: {}", client, e.getMessage(), e);
            try {
                new YoutubeDownloadProgressMonitor(null, client, chatId, telegramBot, answerFactory)
                        .sendTelegram("❌ Ошибка при скачивании: " + e.getMessage());
            } catch (Exception ignore) {
            }
            return Optional.empty();
        }
    }
}
