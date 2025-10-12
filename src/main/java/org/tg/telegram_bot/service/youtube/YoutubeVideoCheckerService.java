package org.tg.telegram_bot.service.youtube;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.tg.telegram_bot.dto.VideoInfo;
import org.tg.telegram_bot.dto.YoutubeChannelDto;
import org.tg.telegram_bot.entity.YoutubeSentVideo;
import org.tg.telegram_bot.repository.youtube.YoutubeChannelRepository;
import org.tg.telegram_bot.repository.youtube.YoutubeSentVideoRepository;
import org.tg.telegram_bot.service.factory.AnswerFactory;
import org.tg.telegram_bot.service.util.TextUtilService;
import org.tg.telegram_bot.telegram.TelegramBot;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class YoutubeVideoCheckerService {


    private final YoutubeChannelRepository channelRepository;
    private final YoutubeSentVideoRepository sentRepository;
    private final YoutubeService youtubeService;
    private final YoutubeDownloadService youtubeDownloadService;
    private final AnswerFactory answerFactory;
    private final TelegramBot telegramBot;
    private final TextUtilService textUtilService;

    @Scheduled(fixedRate = 15 * 60 * 1000, initialDelay = 5 * 1000) // каждые 15 минут
    public void checkNewVideos() {
        var channels = channelRepository.findAllWithUserChat();
        for (YoutubeChannelDto channel : channels) {
            try {
                checkChannel(channel);
            } catch (Exception e) {
                log.error("Ошибка проверки канала {}: {}", channel.channelUrl(), e.getMessage());
            }
        }
    }

    private void checkChannel(YoutubeChannelDto channel) {
        var latestVideo = youtubeService.getLatestVideo(channel.youtubeChannelId());
        if (latestVideo.isEmpty()) return;

        var video = latestVideo.get();

        // Проверяем, не было ли уже отправлено
        if (sentRepository.existsByChatIdAndVideoId(channel.chatId(), video.getId())) return;

        log.info("Найдено новое видео [{}] для канала {}", video.getTitle(), channel.channelTitle());

        // Пытаемся скачать видео
        Optional<File> downloadedFile = youtubeDownloadService.downloadVideo("https://youtu.be/" + video.getId(), channel.chatId());

        if (downloadedFile.isPresent()) {
            sendVideoFile(channel.chatId(), channel.channelTitle(), video, downloadedFile.get());
        } else {
            sendVideoLink(channel.chatId(), channel.channelTitle(), video);
        }

        // Сохраняем факт отправки
        sentRepository.save(YoutubeSentVideo.builder()
                .chatId(channel.chatId())
                .videoId(video.getId())
                .videoTitle(video.getTitle())
                .videoUrl("https://youtu.be/" + video.getId())
                .sentAt(LocalDateTime.now())
                .build());
    }

    private void sendVideoFile(Long chatId, String channelTitle, VideoInfo video, File videoFile) {
        String caption = String.format("""
                🎬 *Новое видео на канале* _%s_:
                *%s*
                """,
                channelTitle,
                video.getTitle()
        );

        try {
            long sizeMb = videoFile.length() / 1_000_000;
            String sendText = String.format("📤 Отправка видео %s размером %d MB в Telegram…", videoFile.getName(), sizeMb);
            log.info(sendText);
            telegramBot.sendObject(answerFactory.sendMessage(chatId, sendText, null));

            // напрямую отправляем через SendDocument (без MinIO)
            var msg = answerFactory.sendDocument(chatId, videoFile, caption, null);
            String fileId = telegramBot.sendLargeDocument(chatId, videoFile, caption);


            log.info("✅ Отправлено видео {} пользователю {}", video.getTitle(), chatId);

        } catch (Exception e) {
            log.error("❌ Ошибка при отправке видео {} пользователю {}: {}", video.getTitle(), chatId, e.getMessage());
            sendVideoLink(chatId, channelTitle, video); // fallback на YouTube ссылку
        } finally {
            // очищаем временный файл после отправки
            if (videoFile.exists() && videoFile.delete()) {
                log.info("🧹 Исходный файл {} удалён", videoFile.getName());
            }
        }
    }

    /**
     * Отправляем fallback — обычную ссылку, если видео не удалось скачать
     */
    private void sendVideoLink(Long chatId, String channelTitle, VideoInfo video) {
        String text = String.format("""
                        🎬 *Новое видео на канале* _%s_:
                        *%s*
                        https://youtu.be/%s
                        """,
                channelTitle,
                video.getTitle(),
                video.getId()
        );

        var msg = answerFactory.sendMessage(chatId, text, null);
        telegramBot.sendObject(msg);
    }
}
