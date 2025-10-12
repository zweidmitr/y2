package org.tg.telegram_bot.service.message;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.tg.telegram_bot.entity.TelegramMessage;
import org.tg.telegram_bot.repository.MessageRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageLogServiceImpl implements MessageLogService {

    private final MessageRepository messageRepository;
    private final ApplicationEventPublisher publisher;

    @Override
    public void logSentMessage(Message message) {
        Long chatId = message.getChatId();
        Integer messageId = message.getMessageId();
        LocalDateTime date = message.getDate() != null
                ? LocalDateTime.ofEpochSecond(message.getDate(), 0, ZoneOffset.UTC)
                : LocalDateTime.now();

        TelegramMessage entity = messageRepository.findByMessageId(messageId)
                .orElseGet(TelegramMessage::new);

        entity.setChatId(chatId);
        entity.setMessageId(messageId.longValue());
        entity.setText(message.getCaption() != null ? message.getCaption() : message.getText());
        entity.setDate(date);
        entity.setIsDeleted(false);
        entity.setFirstName(message.getFrom().getFirstName());
        entity.setIsVideo(message.hasVideo());

        messageRepository.save(entity);

        List<Long> idsToDelete = messageRepository.findAllNotDeletedIdsInChatExcept(chatId, Long.valueOf(messageId));
        if (!idsToDelete.isEmpty()) {
            publisher.publishEvent(new MessagesCleanupRequestedEvent(this, chatId, idsToDelete));
        }
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 12 * 60 * 60_000)
    @Transactional
    public void purgeSoftDeleted() {
        LocalDateTime threshold = LocalDate.now().atStartOfDay(); // «сегодня 00:00»
        int removed = messageRepository.deleteAllDeletedBefore(threshold);
        log.info("Purged {} messages older than {}", removed, threshold);
    }
}
