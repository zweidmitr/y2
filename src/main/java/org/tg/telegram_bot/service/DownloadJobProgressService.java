package org.tg.telegram_bot.service;

public interface DownloadJobProgressService {
    void updateProgress(Long jobId, Integer percent, String message);
    void updateVideoMetadata(Long jobId, String videoTitle, String channelName);
}
