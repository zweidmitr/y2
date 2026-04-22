package org.tg.telegram_bot.service;

import jakarta.validation.constraints.NotBlank;
import org.tg.telegram_bot.entity.DownloadMode;
import org.tg.telegram_bot.entity.VideoQuality;

public class DownloadRequest {

    @NotBlank(message = "Укажи ссылку на YouTube видео")
    private String videoUrl;
    private DownloadMode mode = DownloadMode.VIDEO;
    private VideoQuality quality = VideoQuality.P720;

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    public DownloadMode getMode() {
        return mode;
    }

    public void setMode(DownloadMode mode) {
        this.mode = mode;
    }

    public VideoQuality getQuality() {
        return quality;
    }

    public void setQuality(VideoQuality quality) {
        this.quality = quality;
    }
}
