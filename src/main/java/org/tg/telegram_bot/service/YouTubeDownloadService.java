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
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class YouTubeDownloadService {

    private static final Pattern INVALID_FILENAME_CHARS = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final int MAX_FILE_NAME_LENGTH = 96;
    private static final Pattern PROGRESS_PATTERN = Pattern.compile("\\[download\\]\\s+(\\d+(?:\\.\\d+)?)%");
    private static final Logger LOGGER = Logger.getLogger(YouTubeDownloadService.class.getName());
    private static final int MAX_ERROR_TEXT_LENGTH = 500;
    private static final long MIN_FILE_SIZE = 1024 * 100;
    private static final long MAX_FILE_SIZE_MB = 1800;
    private static final long DOWNLOAD_TIMEOUT_MINUTES = 15;
    private static final String PROTECTED_VIDEO_MESSAGE =
            "Это видео сейчас недоступно для скачивания без авторизации YouTube. Попробуй другой ролик.";
    private static final String DRM_VIDEO_MESSAGE =
            "Это видео защищено DRM и не поддерживается для скачивания.";
    private static final String LOW_QUALITY_FALLBACK_MESSAGE =
            "Пробуем скачать доступную версию в более низком качестве";
    private static final String[] YOUTUBE_CLIENTS = {"android", "tv", "web"};
    private static final String VIDEO_PREFIX = "video_source";
    private static final String AUDIO_PREFIX = "audio_source";
    private static final String MERGED_FILE_NAME = "merged_result.mp4";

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
            VideoMetadata metadata = updateVideoMetadata(jobId, url);
            String videoTitle = metadata != null ? metadata.title() : null;
            Path workDir = Files.createDirectories(Path.of("downloads", "job-" + jobId + "-" + Instant.now().toEpochMilli()));
            String template = workDir.resolve("%(title)s.%(ext)s").toString();
            String lastOutput = "";
            boolean drmDetected = false;
            boolean protectedVideoDetected = false;

            for (String client : YOUTUBE_CLIENTS) {
                LOGGER.info("Starting download attempt for client " + client + " and url " + url);
                downloadJobProgressService.updateProgress(jobId, 3, "Пробуем источник YouTube: " + client);

                cleanupDownloadedFiles(workDir);
                DownloadAttempt attempt;
                if (job.getMode() == DownloadMode.AUDIO) {
                    attempt = downloadAudioOnly(jobId, job.getQuality(), url, client, workDir, template);
                } else {
                    attempt = downloadVideoAndAudio(jobId, job.getQuality(), url, client, workDir);
                }

                lastOutput = attempt.output();
                drmDetected = drmDetected || attempt.drmDetected();
                protectedVideoDetected = protectedVideoDetected || attempt.protectedVideoDetected();
                if (attempt.file() != null && safeSize(attempt.file()) >= MIN_FILE_SIZE) {
                    Path finalFile = normalizeFileName(attempt.file(), videoTitle);
                    String fileName = finalFile.getFileName().toString();
                    LOGGER.info("Download succeeded for client " + client + " -> " + fileName);
                    return new DownloadedVideo(finalFile, fileName);
                }

                LOGGER.info("Client " + client + " did not produce a valid file. Trying next option if available");
            }

            cleanupQuietly(workDir);
            LOGGER.warning("All download attempts failed for url " + url);
            if (drmDetected) {
                throw new VideoDownloadException(DRM_VIDEO_MESSAGE);
            }
            if (protectedVideoDetected) {
                throw new VideoDownloadException(PROTECTED_VIDEO_MESSAGE);
            }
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

    private VideoMetadata updateVideoMetadata(Long jobId, String url) {
        try {
            VideoMetadata metadata = fetchVideoMetadata(url);
            if (metadata != null && (metadata.title() != null || metadata.channelName() != null)) {
                downloadJobProgressService.updateVideoMetadata(jobId, metadata.title(), metadata.channelName());
                return metadata;
            }
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Cannot fetch video title for job " + jobId, e);
        }
        return null;
    }

    private VideoMetadata fetchVideoMetadata(String url) throws IOException, InterruptedException {
        String separator = "|||CODexYtMeta|||";
        ProcessBuilder processBuilder = new ProcessBuilder(
                "yt-dlp",
                "--no-warnings",
                "--print",
                "%(channel)s" + separator + "%(title)s",
                "--skip-download",
                url
        );
        processBuilder.redirectErrorStream(true);
        processBuilder.environment().put("PYTHONIOENCODING", "utf-8");
        processBuilder.environment().put("LC_ALL", "C.UTF-8");

        Process process = processBuilder.start();
        String output = readOutputWithoutProgress(process);
        boolean finished = process.waitFor(1, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            return null;
        }
        if (process.exitValue() != 0) {
            return null;
        }

        String[] lines = output.replace('\r', '\n').split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i];
            String trimmed = line.trim();
            if (!trimmed.isEmpty()
                    && !trimmed.startsWith("[youtube]")
                    && !trimmed.startsWith("WARNING:")
                    && !trimmed.startsWith("ERROR:")) {
                String[] parts = trimmed.split(Pattern.quote(separator), 2);
                if (parts.length == 2) {
                    String channelName = parts[0].trim();
                    String title = parts[1].trim();
                    return new VideoMetadata(
                            title.isBlank() ? null : title,
                            channelName.isBlank() ? null : channelName
                    );
                }
            }
        }
        return null;
    }

    private DownloadAttempt downloadAudioOnly(Long jobId,
                                              VideoQuality quality,
                                              String url,
                                              String client,
                                              Path workDir,
                                              String template) throws IOException, InterruptedException {
        downloadJobProgressService.updateProgress(jobId, 8, "Начинаем скачивание аудио через " + client);
        ProcessResult result = runProcess(jobId, buildAudioCommand(template, url, client));
        if (!result.success()) {
            LOGGER.info("Audio download failed for client " + client + " with output: " + truncate(result.output()));
            return failedAttempt(result.output(), workDir);
        }

        Path file = findDownloadedFile(workDir);
        if (file == null) {
            return failedAttempt(result.output(), workDir);
        }
        downloadJobProgressService.updateProgress(jobId, 85, "Аудио скачано, подготавливаем файл");
        return new DownloadAttempt(file, file.getFileName().toString(), result.output(), false, false);
    }

    private DownloadAttempt downloadVideoAndAudio(Long jobId,
                                                  VideoQuality quality,
                                                  String url,
                                                  String client,
                                                  Path workDir) throws IOException, InterruptedException {
        Path videoTemplate = workDir.resolve(VIDEO_PREFIX + "_%(title)s.%(ext)s");
        Path audioTemplate = workDir.resolve(AUDIO_PREFIX + "_%(title)s.%(ext)s");
        Path mergedFile = workDir.resolve(MERGED_FILE_NAME);

        downloadJobProgressService.updateProgress(jobId, 8, "Скачиваем видеопоток через " + client);
        ProcessResult videoResult = runProcess(jobId, buildVideoOnlyCommand(quality, videoTemplate.toString(), url, client));
        if (!videoResult.success()) {
            LOGGER.info("Video stream download failed for client " + client + " with output: " + truncate(videoResult.output()));
            DownloadAttempt progressiveFallback = tryProgressiveFallback(jobId, quality, url, client, workDir);
            if (progressiveFallback.file() != null) {
                return progressiveFallback;
            }
            return failedAttempt(videoResult.output(), workDir, progressiveFallback);
        }

        downloadJobProgressService.updateProgress(jobId, 42, "Видеопоток скачан, скачиваем аудио через " + client);
        ProcessResult audioResult = runProcess(jobId, buildAudioOnlyStreamCommand(audioTemplate.toString(), url, client));
        if (!audioResult.success()) {
            LOGGER.info("Audio stream download failed for client " + client + " with output: " + truncate(audioResult.output()));
            DownloadAttempt progressiveFallback = tryProgressiveFallback(jobId, quality, url, client, workDir);
            if (progressiveFallback.file() != null) {
                return progressiveFallback;
            }
            return failedAttempt(audioResult.output(), workDir, progressiveFallback);
        }

        Path videoFile = findFileByPrefix(workDir, VIDEO_PREFIX);
        Path audioFile = findFileByPrefix(workDir, AUDIO_PREFIX);
        if (videoFile == null || audioFile == null) {
            DownloadAttempt progressiveFallback = tryProgressiveFallback(jobId, quality, url, client, workDir);
            if (progressiveFallback.file() != null) {
                return progressiveFallback;
            }
            return failedAttempt(audioResult.output(), workDir, progressiveFallback);
        }

        downloadJobProgressService.updateProgress(jobId, 97, "Склеивание видео и аудио");
        ProcessResult mergeResult = runProcessWithoutProgress(buildMergeCommand(videoFile, audioFile, mergedFile));
        if (!mergeResult.success()) {
            LOGGER.info("FFmpeg merge failed for client " + client + " with output: " + truncate(mergeResult.output()));
            cleanupDownloadedFiles(workDir);
            DownloadAttempt progressiveFallback = tryProgressiveFallback(jobId, quality, url, client, workDir);
            if (progressiveFallback.file() != null) {
                return progressiveFallback;
            }
            return failedAttempt(mergeResult.output(), workDir, progressiveFallback);
        }

        Files.deleteIfExists(videoFile);
        Files.deleteIfExists(audioFile);
        String mergedName = buildMergedFileName(videoFile);
        Path finalPath = workDir.resolve(mergedName);
        Files.move(mergedFile, finalPath);
        LOGGER.info("Downloaded via separate video/audio merge using client " + client + " -> " + finalPath.getFileName());
        return new DownloadAttempt(finalPath, finalPath.getFileName().toString(), audioResult.output(), false, false);
    }

    private DownloadAttempt tryProgressiveFallback(Long jobId,
                                                   VideoQuality quality,
                                                   String url,
                                                   String client,
                                                   Path workDir) throws IOException, InterruptedException {
        LOGGER.info("Trying progressive low-quality fallback for client " + client);
        downloadJobProgressService.updateProgress(jobId, 12, LOW_QUALITY_FALLBACK_MESSAGE);
        Path progressiveTemplate = workDir.resolve("progressive_fallback_%(title)s.%(ext)s");
        ProcessResult result = runProcess(jobId, buildProgressiveFallbackCommand(quality, progressiveTemplate.toString(), url, client));
        if (!result.success()) {
            LOGGER.info("Progressive fallback failed for client " + client + " with output: " + truncate(result.output()));
            return failedAttempt(result.output(), workDir);
        }

        Path file = findFileByPrefix(workDir, "progressive_fallback");
        if (file == null || safeSize(file) < MIN_FILE_SIZE) {
            if (file != null) {
                Files.deleteIfExists(file);
            }
            return failedAttempt(result.output(), workDir);
        }

        Path renamedFile = renameToTitleBasedName(file, "progressive_fallback_");
        LOGGER.info("Progressive fallback succeeded for client " + client + " -> " + renamedFile.getFileName());
        downloadJobProgressService.updateProgress(jobId, 88, "Скачана доступная версия в низком качестве");
        return new DownloadAttempt(renamedFile, renamedFile.getFileName().toString(), result.output(), false, false);
    }

    private List<String> buildAudioCommand(String template, String url, String client) {
        List<String> command = new ArrayList<>();
        command.add("yt-dlp");
        command.add("--no-playlist");
        command.add("--restrict-filenames");
        command.add("--newline");
        command.add("--no-warnings");
        command.add("--force-overwrites");
        command.add("--extractor-args");
        command.add("youtube:player_client=" + client);
        command.add("--max-filesize");
        command.add(MAX_FILE_SIZE_MB + "M");
        command.add("-o");
        command.add(template);
        command.add("-x");
        command.add("--audio-format");
        command.add("mp3");
        command.add("-f");
        command.add("bestaudio/best");
        command.add(url);
        return command;
    }

    private List<String> buildVideoOnlyCommand(VideoQuality quality, String template, String url, String client) {
        List<String> command = baseCommand(template, client);
        command.add("-f");
        command.add(buildVideoOnlyFormat(quality));
        command.add(url);
        return command;
    }

    private List<String> buildAudioOnlyStreamCommand(String template, String url, String client) {
        List<String> command = baseCommand(template, client);
        command.add("-f");
        command.add("bestaudio/best");
        command.add(url);
        return command;
    }

    private List<String> buildProgressiveFallbackCommand(VideoQuality quality, String template, String url, String client) {
        List<String> command = baseCommand(template, client);
        command.add("-f");
        command.add(buildProgressiveFormat(quality));
        command.add(url);
        return command;
    }

    private List<String> buildMergeCommand(Path videoFile, Path audioFile, Path mergedFile) {
        List<String> command = new ArrayList<>();
        command.add("ffmpeg");
        command.add("-y");
        command.add("-i");
        command.add(videoFile.toString());
        command.add("-i");
        command.add(audioFile.toString());
        command.add("-c:v");
        command.add("copy");
        command.add("-c:a");
        command.add("aac");
        command.add("-movflags");
        command.add("+faststart");
        command.add(mergedFile.toString());
        return command;
    }

    private List<String> baseCommand(String template, String client) {
        List<String> command = new ArrayList<>();
        command.add("yt-dlp");
        command.add("--no-playlist");
        command.add("--restrict-filenames");
        command.add("--newline");
        command.add("--no-warnings");
        command.add("--force-overwrites");
        command.add("--extractor-args");
        command.add("youtube:player_client=" + client);
        command.add("--max-filesize");
        command.add(MAX_FILE_SIZE_MB + "M");
        command.add("-o");
        command.add(template);
        return command;
    }

    private String buildVideoOnlyFormat(VideoQuality quality) {
        if (quality == null || quality.getMaxHeight() == null) {
            return "bestvideo/best";
        }
        int maxHeight = quality.getMaxHeight();
        return "bestvideo[height<=" + maxHeight + "]/best[height<=" + maxHeight + "]";
    }

    private String buildProgressiveFormat(VideoQuality quality) {
        int maxHeight = quality != null && quality.getMaxHeight() != null
                ? Math.min(quality.getMaxHeight(), 480)
                : 480;
        return "best[height<=" + maxHeight + "][vcodec!=none][acodec!=none]/best[height<=360][vcodec!=none][acodec!=none]/worst";
    }

    private ProcessResult runProcess(Long jobId, List<String> command) throws IOException, InterruptedException {
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectErrorStream(true);
        processBuilder.environment().put("PYTHONIOENCODING", "utf-8");
        processBuilder.environment().put("LC_ALL", "C.UTF-8");

        Process process = processBuilder.start();
        String output = readOutput(jobId, process);
        boolean finished = process.waitFor(DOWNLOAD_TIMEOUT_MINUTES, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            return new ProcessResult(false, "yt-dlp timeout");
        }
        return new ProcessResult(process.exitValue() == 0, output);
    }

    private ProcessResult runProcessWithoutProgress(List<String> command) throws IOException, InterruptedException {
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectErrorStream(true);
        processBuilder.environment().put("PYTHONIOENCODING", "utf-8");
        processBuilder.environment().put("LC_ALL", "C.UTF-8");

        Process process = processBuilder.start();
        String output = readOutputWithoutProgress(process);
        boolean finished = process.waitFor(DOWNLOAD_TIMEOUT_MINUTES, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            return new ProcessResult(false, "ffmpeg timeout");
        }
        return new ProcessResult(process.exitValue() == 0, output);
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

    private String readOutputWithoutProgress(Process process) throws IOException {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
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

    private DownloadAttempt failedAttempt(String output, Path workDir) {
        return failedAttempt(output, workDir, null);
    }

    private DownloadAttempt failedAttempt(String output, Path workDir, DownloadAttempt nestedAttempt) {
        boolean drmDetected = isDrmProtectedError(output);
        boolean protectedVideoDetected = isProtectedVideoError(output);
        if (nestedAttempt != null) {
            drmDetected = drmDetected || nestedAttempt.drmDetected();
            protectedVideoDetected = protectedVideoDetected || nestedAttempt.protectedVideoDetected();
        }
        cleanupDownloadedFilesQuietly(workDir);
        return new DownloadAttempt(null, null, output, drmDetected, protectedVideoDetected);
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

    private Path findFileByPrefix(Path workDir, String prefix) throws IOException {
        try (var files = Files.list(workDir)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith(prefix))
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

    private void cleanupDownloadedFilesQuietly(Path workDir) {
        try {
            cleanupDownloadedFiles(workDir);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Cannot cleanup downloaded files in " + workDir, e);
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

    private String buildMergedFileName(Path videoFile) {
        String name = videoFile.getFileName().toString();
        String prefix = VIDEO_PREFIX + "_";
        if (name.startsWith(prefix)) {
            name = name.substring(prefix.length());
        }
        int dotIndex = name.lastIndexOf('.');
        String stem = dotIndex > 0 ? name.substring(0, dotIndex) : name;
        return buildSafeFileName(stem, ".mp4");
    }

    private Path renameToTitleBasedName(Path file, String prefix) throws IOException {
        String name = file.getFileName().toString();
        if (!name.startsWith(prefix)) {
            return file;
        }

        String strippedName = name.substring(prefix.length());
        Path renamed = file.resolveSibling(strippedName);
        Files.move(file, renamed);
        return renamed;
    }

    private Path normalizeFileName(Path file, String videoTitle) throws IOException {
        if (videoTitle == null || videoTitle.isBlank()) {
            return file;
        }

        String currentName = file.getFileName().toString();
        int dotIndex = currentName.lastIndexOf('.');
        String extension = dotIndex >= 0 ? currentName.substring(dotIndex) : "";
        String targetName = buildSafeFileName(videoTitle, extension);
        if (targetName.isBlank() || targetName.equals(currentName)) {
            return file;
        }

        Path renamed = file.resolveSibling(targetName);
        if (Files.exists(renamed)) {
            return renamed;
        }
        Files.move(file, renamed);
        return renamed;
    }

    private String buildSafeFileName(String rawTitle, String extension) {
        String sanitized = INVALID_FILENAME_CHARS.matcher(rawTitle == null ? "" : rawTitle.trim()).replaceAll(" ");
        sanitized = WHITESPACE.matcher(sanitized).replaceAll(" ").trim();
        sanitized = sanitized.replace(".", " ");
        sanitized = WHITESPACE.matcher(sanitized).replaceAll(" ").trim();

        if (sanitized.isBlank()) {
            sanitized = "audio";
        }

        int maxStemLength = Math.max(16, MAX_FILE_NAME_LENGTH - extension.length());
        if (sanitized.length() > maxStemLength) {
            sanitized = sanitized.substring(0, maxStemLength).trim();
        }

        sanitized = sanitized.replace(' ', '_');
        return sanitized + extension;
    }

    private record ProcessResult(boolean success, String output) {
    }

    private record DownloadAttempt(Path file, String fileName, String output, boolean drmDetected, boolean protectedVideoDetected) {
    }

    private record VideoMetadata(String title, String channelName) {
    }
}
