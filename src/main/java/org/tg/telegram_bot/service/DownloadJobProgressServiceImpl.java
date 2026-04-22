package org.tg.telegram_bot.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tg.telegram_bot.repository.DownloadJobRepository;

import java.time.LocalDateTime;

@Service
public class DownloadJobProgressServiceImpl implements DownloadJobProgressService {

    private final DownloadJobRepository downloadJobRepository;

    public DownloadJobProgressServiceImpl(DownloadJobRepository downloadJobRepository) {
        this.downloadJobRepository = downloadJobRepository;
    }

    @Override
    @Transactional
    public void updateProgress(Long jobId, Integer percent, String message) {
        var job = downloadJobRepository.findById(jobId)
                .orElseThrow(() -> new VideoDownloadException("Задача не найдена"));
        job.setProgressPercent(percent);
        job.setProgressMessage(message);
        job.setUpdatedAt(LocalDateTime.now());
    }

    @Override
    @Transactional
    public void updateVideoMetadata(Long jobId, String videoTitle, String channelName) {
        if ((videoTitle == null || videoTitle.isBlank()) && (channelName == null || channelName.isBlank())) {
            return;
        }

        var job = downloadJobRepository.findById(jobId)
                .orElseThrow(() -> new VideoDownloadException("Задача не найдена"));
        if (videoTitle != null && !videoTitle.isBlank()) {
            job.setVideoTitle(videoTitle);
        }
        if (channelName != null && !channelName.isBlank()) {
            job.setChannelName(channelName);
        }
        job.setUpdatedAt(LocalDateTime.now());
    }
}
