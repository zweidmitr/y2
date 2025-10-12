package org.tg.telegram_bot.service.message;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.tg.telegram_bot.repository.MessageRepository;
import org.tg.telegram_bot.telegram.TelegramGateway;

@Slf4j
@Component
@RequiredArgsConstructor
public class MessageCleanupListener {
    private final TelegramGateway telegramGateway;
    private final MessageRepository messageRepository;

    @EventListener
    @Transactional
    public void onCleanup(MessagesCleanupRequestedEvent e) {

        for (Long id : e.messageIds()) {
            telegramGateway.delete(e.chatId(), id);
        }
        messageRepository.markDeletedByIds(e.chatId(), e.messageIds());
    }
}
