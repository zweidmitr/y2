package org.tg.telegram_bot.service;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tg.telegram_bot.entity.DownloadJob;
import org.tg.telegram_bot.entity.DownloadStatus;
import org.tg.telegram_bot.repository.DownloadJobRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class DownloadJobServiceImpl implements DownloadJobService {

    private static final Logger LOGGER = Logger.getLogger(DownloadJobServiceImpl.class.getName());

    private final DownloadJobRepository downloadJobRepository;
    private final YouTubeDownloadService youTubeDownloadService;

    public DownloadJobServiceImpl(DownloadJobRepository downloadJobRepository,
                                  YouTubeDownloadService youTubeDownloadService) {
        this.downloadJobRepository = downloadJobRepository;
        this.youTubeDownloadService = youTubeDownloadService;
    }

    @Override
    @Transactional
    public DownloadJob createJob(String username, DownloadRequest request) {
        DownloadJob job = new DownloadJob();
        job.setUsername(username);
        job.setSourceUrl(request.getVideoUrl());
        job.setMode(request.getMode());
        job.setQuality(request.getQuality());
        job.setStatus(DownloadStatus.QUEUED);
        job.setProgressPercent(0);
        job.setProgressMessage("Задача поставлена в очередь");
        job.setCreatedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());

        DownloadJob saved = downloadJobRepository.save(job);
        processJobAsync(saved.getId());
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DownloadJob> getHistory(String username) {
        return downloadJobRepository.findTop20ByUsernameOrderByCreatedAtDesc(username);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DownloadJobView> getHistoryView(String username) {
        return getHistory(username).stream()
                .map(job -> DownloadJobView.from(job, isDownloadable(job)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DownloadJob getOwnedJob(Long id, String username) {
        return downloadJobRepository.findByIdAndUsername(id, username)
                .orElseThrow(() -> new VideoDownloadException("Задача не найдена"));
    }

    @Override
    @Transactional(readOnly = true)
    public Resource getDownloadResource(Long id, String username) {
        DownloadJob job = getOwnedJob(id, username);
        if (!isDownloadable(job)) {
            throw new VideoDownloadException("Файл еще не готов к скачиванию");
        }

        return new FileSystemResource(job.getStoredFilePath());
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
        job.setCompletedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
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
    }

    private boolean isDownloadable(DownloadJob job) {
        return job.getStatus() == DownloadStatus.COMPLETED
                && job.getStoredFilePath() != null
                && Files.exists(Path.of(job.getStoredFilePath()));
    }
}
