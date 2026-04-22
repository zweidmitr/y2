package org.tg.telegram_bot.service;

public interface DownloadJobProgressService {
    void updateProgress(Long jobId, Integer percent, String message);
}
