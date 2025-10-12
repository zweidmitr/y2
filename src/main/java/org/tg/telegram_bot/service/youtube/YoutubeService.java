package org.tg.telegram_bot.service.youtube;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.tg.telegram_bot.dto.VideoInfo;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.time.OffsetDateTime;
import java.util.Optional;

@Slf4j
@Service
public class YoutubeService {

    private static final String FEED_URL = "https://www.youtube.com/feeds/videos.xml?channel_id=";

    public Optional<VideoInfo> getLatestVideo(String channelId) {
        try {
            if (channelId == null || channelId.isBlank()) {
                log.warn("channelId пустой, пропускаем проверку");
                return Optional.empty();
            }

            String url = FEED_URL + channelId;

            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(url);

            NodeList entries = doc.getElementsByTagName("entry");
            if (entries.getLength() == 0) {
                log.info("Нет новых видео для канала {}", channelId);
                return Optional.empty();
            }

            Element entry = (Element) entries.item(0);

            String videoId = getText(entry, "yt:videoId");
            String title = getText(entry, "title");
            String publishedStr = getText(entry, "published");

            OffsetDateTime published = null;
            try {
                published = OffsetDateTime.parse(publishedStr);
            } catch (Exception e) {
                log.warn("Не удалось распарсить дату публикации: {}", publishedStr);
            }

            return Optional.of(VideoInfo.builder()
                    .id(videoId)
                    .title(title)
                    .published(published)
                    .build());

        } catch (Exception e) {
            log.error("Ошибка получения RSS для канала {}: {}", channelId, e.getMessage());
            return Optional.empty();
        }
    }

    private String getText(Element parent, String tagName) {
        NodeList nodeList = parent.getElementsByTagName(tagName);
        if (nodeList.getLength() > 0) {
            return nodeList.item(0).getTextContent();
        }
        return null;
    }
}
