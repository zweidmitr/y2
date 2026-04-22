package org.tg.telegram_bot.service;

import org.springframework.core.io.Resource;
import org.tg.telegram_bot.entity.DownloadJob;

import java.util.List;

public interface DownloadJobService {
    DownloadJob createJob(String username, DownloadRequest request);
    List<DownloadJob> getHistory(String username);
    List<DownloadJobView> getHistoryView(String username);
    DownloadJob getOwnedJob(Long id, String username);
    Resource getDownloadResource(Long id, String username);
}
