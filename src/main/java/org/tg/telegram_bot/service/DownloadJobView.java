package org.tg.telegram_bot.service;

import org.tg.telegram_bot.entity.DownloadJob;

import java.time.LocalDateTime;

public record DownloadJobView(
        Long id,
        String sourceUrl,
        String mode,
        String quality,
        String status,
        Integer progressPercent,
        String progressMessage,
        String outputFileName,
        Long fileSizeBytes,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime completedAt,
        boolean downloadable
) {
    public static DownloadJobView from(DownloadJob job, boolean downloadable) {
        return new DownloadJobView(
                job.getId(),
                job.getSourceUrl(),
                job.getMode().name(),
                job.getQuality().name(),
                job.getStatus().name(),
                job.getProgressPercent(),
                job.getProgressMessage(),
                job.getOutputFileName(),
                job.getFileSizeBytes(),
                job.getErrorMessage(),
                job.getCreatedAt(),
                job.getCompletedAt(),
                downloadable
        );
    }
}
