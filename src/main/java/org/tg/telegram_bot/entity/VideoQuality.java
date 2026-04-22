package org.tg.telegram_bot.entity;

public enum VideoQuality {
    BEST("Лучшее доступное", null),
    P1080("1080p", 1080),
    P720("720p", 720),
    P480("480p", 480),
    P360("360p", 360);

    private final String label;
    private final Integer maxHeight;

    VideoQuality(String label, Integer maxHeight) {
        this.label = label;
        this.maxHeight = maxHeight;
    }

    public String getLabel() {
        return label;
    }

    public Integer getMaxHeight() {
        return maxHeight;
    }
}
