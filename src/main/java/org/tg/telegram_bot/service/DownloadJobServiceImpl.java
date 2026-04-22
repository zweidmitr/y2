package org.tg.telegram_bot.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.tg.telegram_bot.entity.DownloadJob;
import org.tg.telegram_bot.entity.DownloadStatus;
import org.tg.telegram_bot.repository.DownloadJobRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DownloadJobServiceImpl implements DownloadJobService {

    private final DownloadJobRepository downloadJobRepository;
    private final DownloadJobProcessor downloadJobProcessor;

    public DownloadJobServiceImpl(DownloadJobRepository downloadJobRepository,
                                  DownloadJobProcessor downloadJobProcessor) {
        this.downloadJobRepository = downloadJobRepository;
        this.downloadJobProcessor = downloadJobProcessor;
    }

    @Override
    @Transactional
    public DownloadJob createJob(String username, DownloadRequest request) {
        DownloadJob job = new DownloadJob();
        job.setUsername(username);
        job.setSourceUrl(request.getVideoUrl());
        job.setMode(DownloadRequest.DEFAULT_MODE);
        job.setQuality(DownloadRequest.DEFAULT_QUALITY);
        job.setStatus(DownloadStatus.QUEUED);
        job.setProgressPercent(0);
        job.setProgressMessage("Задача поставлена в очередь");
        job.setCreatedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());

        DownloadJob saved = downloadJobRepository.save(job);
        Long jobId = saved.getId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                downloadJobProcessor.processJobAsync(jobId);
            }
        });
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
    @Transactional
    public DownloadFilePayload consumeDownload(Long id, String username) {
        DownloadJob job = getOwnedJob(id, username);
        if (!isDownloadable(job)) {
            throw new VideoDownloadException("Файл еще не готов к скачиванию");
        }

        try {
            Path file = Path.of(job.getStoredFilePath());
            byte[] content = Files.readAllBytes(file);
            String fileName = job.getOutputFileName();
            long contentLength = content.length;

            job.setStatus(DownloadStatus.DOWNLOADED);
            job.setProgressPercent(100);
            job.setProgressMessage("Аудио скачано");
            job.setStoredFilePath(null);
            job.setUpdatedAt(LocalDateTime.now());
            downloadJobRepository.save(job);

            deleteStoredFile(file.toString());
            return new DownloadFilePayload(content, fileName, contentLength);
        } catch (IOException e) {
            throw new VideoDownloadException("Не удалось отдать скачанный файл", e);
        }
    }

    @Override
    @Transactional
    public DownloadJob retryJob(Long id, String username) {
        DownloadJob job = getOwnedJob(id, username);
        DownloadRequest request = new DownloadRequest();
        request.setVideoUrl(job.getSourceUrl());
        return createJob(username, request);
    }

    @Override
    @Transactional
    public void clearHistory(String username) {
        List<DownloadJob> jobs = downloadJobRepository.findByUsernameOrderByCreatedAtDesc(username);
        for (DownloadJob job : jobs) {
            deleteStoredFile(job.getStoredFilePath());
        }
        downloadJobRepository.deleteAllByUsername(username);
    }

    private boolean isDownloadable(DownloadJob job) {
        return job.getStatus() == DownloadStatus.COMPLETED
                && job.getStoredFilePath() != null
                && Files.exists(Path.of(job.getStoredFilePath()));
    }

    private void deleteStoredFile(String storedFilePath) {
        if (storedFilePath == null || storedFilePath.isBlank()) {
            return;
        }

        try {
            Path file = Path.of(storedFilePath);
            Files.deleteIfExists(file);
            Path parent = file.getParent();
            if (parent != null && Files.exists(parent) && isDirectoryEmpty(parent)) {
                Files.deleteIfExists(parent);
            }
        } catch (IOException ignored) {
        }
    }

    private boolean isDirectoryEmpty(Path path) throws IOException {
        try (var files = Files.list(path)) {
            return files.findAny().isEmpty();
        }
    }
}
