package org.tg.telegram_bot.service.youtube;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tg.telegram_bot.entity.TelegramUser;
import org.tg.telegram_bot.entity.YoutubeChannel;
import org.tg.telegram_bot.repository.youtube.YoutubeChannelRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class YoutubeChannelService {

    private final YoutubeChannelRepository repository;

    @Transactional
    public YoutubeChannel addChannel(TelegramUser user, String channelUrl, String title, String channelId) {
        if (repository.existsByUserAndChannelUrl(user, channelUrl)) {
            throw new IllegalStateException("Пользователь уже отслеживает этот канал");
        }

        var channel = YoutubeChannel.builder()
                .user(user)
                .channelId(channelId)
                .channelUrl(channelUrl)
                .channelTitle(title)
                .addedAt(LocalDateTime.now())
                .build();

        return repository.save(channel);
    }

    public List<YoutubeChannel> getUserChannels(TelegramUser user) {
        return repository.findAllByUser(user);
    }

    @Transactional
    public void removeChannelById(TelegramUser user, Long id) {
        repository.findById(id)
                .filter(ch -> ch.getUser().getId().equals(user.getId()))
                .ifPresent(repository::delete);
    }

    public Optional<YoutubeChannel> getChannelByIdAndUser(Long id, TelegramUser user) {
        return repository.findById(id)
                .filter(ch -> ch.getUser().getId().equals(user.getId()));
    }
}
