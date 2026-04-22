package org.tg.telegram_bot.service;

public record DownloadFilePayload(byte[] content, String fileName, long contentLength) {
}
