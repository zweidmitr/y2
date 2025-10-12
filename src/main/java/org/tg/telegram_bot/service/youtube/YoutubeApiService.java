package org.tg.telegram_bot.service.youtube;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.tg.telegram_bot.dto.YoutubeChannelInfo;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class YoutubeApiService {

    @Value("${youtube.api-key}")
    private String apiKey;

    private static final String BASE_URL = "https://www.googleapis.com/youtube/v3";

    /**
     * Получает информацию о канале по ссылке.
     * Поддерживаются ссылки формата:
     * - https://www.youtube.com/@username
     * - https://www.youtube.com/channel/<id>
     */
    public Optional<YoutubeChannelInfo> getChannelInfoByUrl(String channelUrl) {
        try {
            if (channelUrl.contains("/channel/")) {
                // если ссылка уже содержит channelId
                String channelId = channelUrl.substring(channelUrl.indexOf("/channel/") + 9);
                return getChannelInfoById(channelId);
            }

            if (channelUrl.contains("/@")) {
                String handle = channelUrl.substring(channelUrl.indexOf("/@") + 2);
                return getChannelInfoByHandle(handle);
            }

            log.warn("Неподдерживаемый формат ссылки: {}", channelUrl);
            return Optional.empty();

        } catch (Exception e) {
            log.error("Ошибка при разборе ссылки {}: {}", channelUrl, e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<YoutubeChannelInfo> getChannelInfoById(String channelId) {
        String url = String.format(
                "%s/channels?part=snippet&id=%s&key=%s",
                BASE_URL, channelId, apiKey
        );
        return fetchChannelInfo(url);
    }

    private Optional<YoutubeChannelInfo> getChannelInfoByHandle(String handle) {
        String url = String.format(
                "%s/channels?part=snippet&forHandle=%s&key=%s",
                BASE_URL, handle, apiKey
        );
        return fetchChannelInfo(url);
    }

    private Optional<YoutubeChannelInfo> fetchChannelInfo(String url) {
        try {
            var response = new RestTemplate().getForObject(url, Map.class);
            var items = (List<Map<String, Object>>) response.get("items");
            if (items == null || items.isEmpty()) return Optional.empty();

            var snippet = (Map<String, Object>) items.get(0).get("snippet");
            String title = (String) snippet.get("title");
            String channelId = (String) ((Map<String, Object>) items.get(0)).get("id");

            return Optional.of(new YoutubeChannelInfo(channelId, title));
        } catch (Exception e) {
            log.error("Ошибка при запросе YouTube API: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
