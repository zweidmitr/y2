package org.tg.telegram_bot.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tg.telegram_bot.entity.DownloadJob;
import org.tg.telegram_bot.entity.DownloadStatus;
import org.tg.telegram_bot.repository.DownloadJobRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class DownloadJobProcessor {

    private static final Logger LOGGER = Logger.getLogger(DownloadJobProcessor.class.getName());

    private final DownloadJobRepository downloadJobRepository;
    private final YouTubeDownloadService youTubeDownloadService;

    public DownloadJobProcessor(DownloadJobRepository downloadJobRepository,
                                YouTubeDownloadService youTubeDownloadService) {
        this.downloadJobRepository = downloadJobRepository;
        this.youTubeDownloadService = youTubeDownloadService;
    }

    @Async("downloadTaskExecutor")
    public void processJobAsync(Long jobId) {
        try {
            markRunning(jobId);
            DownloadedVideo downloadedVideo = youTubeDownloadService.download(jobId);
            markCompleted(jobId, downloadedVideo);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Download job failed: " + jobId, ex);
            markFailed(jobId, ex.getMessage());
        }
    }

    @Transactional
    public void markRunning(Long jobId) {
        DownloadJob job = downloadJobRepository.findById(jobId)
                .orElseThrow(() -> new VideoDownloadException("Задача не найдена"));
        job.setStatus(DownloadStatus.RUNNING);
        job.setProgressPercent(2);
        job.setProgressMessage("Подготовка к скачиванию");
        job.setUpdatedAt(LocalDateTime.now());
        downloadJobRepository.save(job);
    }

    @Transactional
    public void markCompleted(Long jobId, DownloadedVideo downloadedVideo) {
        DownloadJob job = downloadJobRepository.findById(jobId)
                .orElseThrow(() -> new VideoDownloadException("Задача не найдена"));
        job.setStatus(DownloadStatus.COMPLETED);
        job.setProgressPercent(100);
        job.setProgressMessage("Файл готов к скачиванию");
        job.setOutputFileName(downloadedVideo.fileName());
        job.setStoredFilePath(downloadedVideo.path().toString());
        try {
            job.setFileSizeBytes(Files.size(downloadedVideo.path()));
        } catch (Exception ignored) {
            job.setFileSizeBytes(null);
        }
        job.setDurationSeconds(readDurationSeconds(downloadedVideo.path()));
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        downloadJobRepository.save(job);
    }

    @Transactional
    public void markFailed(Long jobId, String errorMessage) {
        DownloadJob job = downloadJobRepository.findById(jobId)
                .orElseThrow(() -> new VideoDownloadException("Задача не найдена"));
        job.setStatus(DownloadStatus.FAILED);
        job.setProgressMessage("Ошибка");
        job.setErrorMessage(errorMessage != null && !errorMessage.isBlank()
                ? errorMessage
                : "Неизвестная ошибка при скачивании");
        job.setUpdatedAt(LocalDateTime.now());
        job.setCompletedAt(LocalDateTime.now());
        downloadJobRepository.save(job);
    }

    private Long readDurationSeconds(Path file) {
        try {
            Process process = new ProcessBuilder(
                    "ffprobe",
                    "-v", "error",
                    "-show_entries", "format=duration",
                    "-of", "default=noprint_wrappers=1:nokey=1",
                    file.toString()
            ).start();

            String output = new String(process.getInputStream().readAllBytes()).trim();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished || process.exitValue() != 0 || output.isBlank()) {
                return null;
            }
            return Math.round(Double.parseDouble(output));
        } catch (Exception ignored) {
            return null;
        }
    }
}
