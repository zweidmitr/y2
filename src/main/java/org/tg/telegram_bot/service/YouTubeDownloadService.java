package org.tg.telegram_bot.service;

import org.springframework.stereotype.Service;
import org.tg.telegram_bot.entity.DownloadJob;
import org.tg.telegram_bot.entity.DownloadMode;
import org.tg.telegram_bot.entity.VideoQuality;
import org.tg.telegram_bot.repository.DownloadJobRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class YouTubeDownloadService {

    private static final Pattern SAFE_FILENAME = Pattern.compile("[^a-zA-Z0-9._-]");
    private static final Pattern PROGRESS_PATTERN = Pattern.compile("\\[download\\]\\s+(\\d+(?:\\.\\d+)?)%");
    private static final Logger LOGGER = Logger.getLogger(YouTubeDownloadService.class.getName());
    private static final int MAX_ERROR_TEXT_LENGTH = 500;
    private static final String PROTECTED_VIDEO_MESSAGE =
            "Это видео сейчас недоступно для скачивания без авторизации YouTube. Попробуй другой ролик.";
    private static final String DRM_VIDEO_MESSAGE =
            "Это видео защищено DRM и не поддерживается для скачивания.";
    private static final String[] YOUTUBE_CLIENTS = {"tv", "android", "web"};

    private final DownloadJobRepository downloadJobRepository;
    private final DownloadJobProgressService downloadJobProgressService;

    public YouTubeDownloadService(DownloadJobRepository downloadJobRepository,
                                  DownloadJobProgressService downloadJobProgressService) {
        this.downloadJobRepository = downloadJobRepository;
        this.downloadJobProgressService = downloadJobProgressService;
    }

    public DownloadedVideo download(Long jobId) {
        DownloadJob job = downloadJobRepository.findById(jobId)
                .orElseThrow(() -> new VideoDownloadException("Задача не найдена"));
        String url = job.getSourceUrl();
        validateUrl(url);

        try {
            ensureYtDlpInstalled();
            Path workDir = Files.createDirectories(Path.of("downloads", "job-" + jobId + "-" + Instant.now().toEpochMilli()));
            String template = workDir.resolve("%(title)s.%(ext)s").toString();
            String lastOutput = "";

            for (String client : YOUTUBE_CLIENTS) {
                downloadJobProgressService.updateProgress(jobId, 3, "Пробуем источник YouTube: " + client);

                cleanupDownloadedFiles(workDir);
                ProcessBuilder processBuilder = new ProcessBuilder(buildCommand(job.getMode(), job.getQuality(), template, url, client));
                processBuilder.redirectErrorStream(true);

                Process process = processBuilder.start();
                String output = readOutput(jobId, process);
                int exitCode = process.waitFor();
                lastOutput = output;

                if (exitCode != 0) {
                    LOGGER.info("yt-dlp failed for client " + client + " with output: " + truncate(output));
                    if (isDrmProtectedError(output)) {
                        cleanupQuietly(workDir);
                        throw new VideoDownloadException(DRM_VIDEO_MESSAGE);
                    }
                    if (isProtectedVideoError(output)) {
                        cleanupQuietly(workDir);
                        throw new VideoDownloadException(PROTECTED_VIDEO_MESSAGE);
                    }
                    continue;
                }

                Path file = findDownloadedFile(workDir);
                if (file != null) {
                    String fileName = SAFE_FILENAME.matcher(file.getFileName().toString()).replaceAll("_");
                    return new DownloadedVideo(file, fileName);
                }
            }

            cleanupQuietly(workDir);
            throw new VideoDownloadException(formatYtDlpError(lastOutput));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new VideoDownloadException("Скачивание было прервано", e);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "yt-dlp execution failed", e);
            throw new VideoDownloadException("Не удалось запустить скачивание: " + e.getMessage(), e);
        }
    }

    private void validateUrl(String url) {
        if (url == null || (!url.contains("youtube.com/") && !url.contains("youtu.be/"))) {
            throw new VideoDownloadException("Поддерживаются только ссылки YouTube");
        }
    }

    private void ensureYtDlpInstalled() {
        try {
            Process process = new ProcessBuilder("yt-dlp", "--version")
                    .redirectErrorStream(true)
                    .start();
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new VideoDownloadException("yt-dlp установлен некорректно. Запусти приложение через Docker или установи yt-dlp локально.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new VideoDownloadException("Проверка yt-dlp была прервана", e);
        } catch (IOException e) {
            throw new VideoDownloadException("yt-dlp не найден. Запусти приложение через Docker или установи yt-dlp локально.", e);
        }
    }

    private List<String> buildCommand(DownloadMode mode, VideoQuality quality, String template, String url, String client) {
        List<String> command = new ArrayList<>();
        command.add("yt-dlp");
        command.add("--no-playlist");
        command.add("--restrict-filenames");
        command.add("--newline");
        command.add("--no-warnings");
        command.add("--extractor-args");
        command.add("youtube:player_client=" + client);
        command.add("-o");
        command.add(template);

        if (mode == DownloadMode.AUDIO) {
            command.add("-x");
            command.add("--audio-format");
            command.add("mp3");
            command.add("-f");
            command.add("bestaudio/best");
        } else {
            command.add("--merge-output-format");
            command.add("mp4");
            command.add("-f");
            command.add(buildVideoFormat(quality));
        }

        command.add(url);
        return command;
    }

    private String buildVideoFormat(VideoQuality quality) {
        if (quality == null || quality.getMaxHeight() == null) {
            return "bestvideo+bestaudio/best";
        }
        int maxHeight = quality.getMaxHeight();
        return "bestvideo[height<=" + maxHeight + "]+bestaudio/best[height<=" + maxHeight + "]/best";
    }

    private String readOutput(Long jobId, Process process) throws IOException {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
                updateProgressFromLine(jobId, line);
            }
        }
        return builder.toString();
    }

    private void updateProgressFromLine(Long jobId, String line) {
        Matcher matcher = PROGRESS_PATTERN.matcher(line);
        if (matcher.find()) {
            int percent = Math.min(99, (int) Math.round(Double.parseDouble(matcher.group(1))));
            downloadJobProgressService.updateProgress(jobId, percent, "Скачивание: " + percent + "%");
            return;
        }

        if (line.contains("Merging formats")) {
            downloadJobProgressService.updateProgress(jobId, 97, "Склеивание видео и аудио");
        } else if (line.contains("Extracting audio")) {
            downloadJobProgressService.updateProgress(jobId, 97, "Обработка аудио");
        } else if (line.contains("Destination")) {
            downloadJobProgressService.updateProgress(jobId, 5, "Получаем файл от YouTube");
        }
    }

    private String formatYtDlpError(String output) {
        if (output == null || output.isBlank()) {
            return "yt-dlp завершился с ошибкой без сообщения";
        }

        String normalized = output.replace('\r', '\n').trim();
        if (isDrmProtectedError(normalized)) {
            return DRM_VIDEO_MESSAGE;
        }
        if (isProtectedVideoError(normalized)) {
            return PROTECTED_VIDEO_MESSAGE;
        }

        String[] lines = normalized.split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (!line.isEmpty()) {
                return truncate("yt-dlp: " + line);
            }
        }
        return truncate("yt-dlp: " + normalized);
    }

    private String truncate(String text) {
        if (text.length() <= MAX_ERROR_TEXT_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_ERROR_TEXT_LENGTH - 3) + "...";
    }

    private boolean isProtectedVideoError(String text) {
        String lower = text.toLowerCase();
        return lower.contains("sign in to confirm you’re not a bot")
                || lower.contains("sign in to confirm you're not a bot")
                || lower.contains("use --cookies")
                || lower.contains("cookies-from-browser")
                || lower.contains("this video is age-restricted")
                || lower.contains("members-only")
                || lower.contains("private video");
    }

    private boolean isDrmProtectedError(String text) {
        return text != null && text.toLowerCase().contains("drm protected");
    }

    private long safeSize(Path path) {
        try {
            return Files.size(path);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Cannot read file size for " + path, e);
            return -1L;
        }
    }

    private Path findDownloadedFile(Path workDir) throws IOException {
        try (var files = Files.list(workDir)) {
            return files
                    .filter(Files::isRegularFile)
                    .max(Comparator.comparingLong(this::safeSize))
                    .orElse(null);
        }
    }

    private void cleanupDownloadedFiles(Path workDir) throws IOException {
        try (var files = Files.list(workDir)) {
            for (Path file : files.toList()) {
                if (Files.isRegularFile(file)) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

    private void cleanupQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    LOGGER.log(Level.WARNING, "Cannot delete " + path, e);
                }
            });
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Cannot cleanup " + dir, e);
        }
    }
}
