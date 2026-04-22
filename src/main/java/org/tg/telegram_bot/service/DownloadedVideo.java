package org.tg.telegram_bot.service;

import java.nio.file.Path;

public record DownloadedVideo(Path path, String fileName) {
}
