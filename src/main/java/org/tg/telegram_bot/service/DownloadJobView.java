package org.tg.telegram_bot.service;

import org.tg.telegram_bot.entity.DownloadJob;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public record DownloadJobView(
        Long id,
        String displayTitle,
        String channelName,
        String sourceUrl,
        String mode,
        String quality,
        String mediaInfo,
        String status,
        String statusLabel,
        Integer progressPercent,
        String progressMessage,
        String outputFileName,
        Long fileSizeBytes,
        String errorMessage,
        LocalDateTime createdAt,
        String createdAtLabel,
        LocalDateTime completedAt,
        boolean downloadable,
        boolean repeatable
) {
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public static DownloadJobView from(DownloadJob job, boolean downloadable) {
        String effectiveStatus = resolveEffectiveStatus(job, downloadable);
        return new DownloadJobView(
                job.getId(),
                toDisplayTitle(job),
                job.getChannelName(),
                job.getSourceUrl(),
                job.getMode().name(),
                job.getQuality().name(),
                formatMediaInfo(job),
                effectiveStatus,
                formatStatusLabel(effectiveStatus),
                job.getProgressPercent(),
                effectiveStatus.equals("DOWNLOADED") ? "Аудио скачано" : job.getProgressMessage(),
                job.getOutputFileName(),
                job.getFileSizeBytes(),
                job.getErrorMessage(),
                job.getCreatedAt(),
                formatDateTime(job.getCreatedAt()),
                job.getCompletedAt(),
                downloadable,
                effectiveStatus.equals("DOWNLOADED")
        );
    }

    private static String toDisplayTitle(DownloadJob job) {
        if (job.getVideoTitle() != null && !job.getVideoTitle().isBlank()) {
            if (job.getChannelName() != null && !job.getChannelName().isBlank()) {
                return job.getChannelName() + " - " + job.getVideoTitle();
            }
            return job.getVideoTitle();
        }

        if (job.getOutputFileName() == null || job.getOutputFileName().isBlank()) {
            return job.getSourceUrl();
        }

        String fileName = job.getOutputFileName();
        int dotIndex = fileName.lastIndexOf('.');
        String stem = dotIndex > 0 ? fileName.substring(0, dotIndex) : fileName;
        return stem.replace('_', ' ');
    }

    private static String formatDateTime(LocalDateTime value) {
        return value != null ? value.format(DATE_TIME_FORMATTER) : "";
    }

    private static String formatMediaInfo(DownloadJob job) {
        if (job.getDurationSeconds() == null && job.getFileSizeBytes() == null) {
            return "";
        }

        String duration = job.getDurationSeconds() != null ? formatDuration(job.getDurationSeconds()) : null;
        String size = job.getFileSizeBytes() != null ? String.format("%.1f MB", job.getFileSizeBytes() / 1_000_000.0) : null;

        if (duration != null && size != null) {
            return duration + " / " + size;
        }
        return duration != null ? duration : size;
    }

    private static String formatDuration(long totalSeconds) {
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (hours > 0) {
            return String.format("%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format("%d:%02d", minutes, seconds);
    }

    private static String formatStatusLabel(String status) {
        return switch (status) {
            case "QUEUED" -> "В очереди";
            case "RUNNING" -> "Скачивается";
            case "COMPLETED" -> "Готово";
            case "DOWNLOADED" -> "Скачано";
            case "FAILED" -> "Ошибка";
            default -> status;
        };
    }

    private static String resolveEffectiveStatus(DownloadJob job, boolean downloadable) {
        String status = job.getStatus().name();
        if (status.equals("COMPLETED") && !downloadable) {
            return "DOWNLOADED";
        }
        return status;
    }
}
