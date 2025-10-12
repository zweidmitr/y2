package org.tg.telegram_bot.service.update_handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.meta.api.objects.Update;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdatePhotoHandler implements UpdateHandler {
    @Override
    public boolean supports(Update update) {
        return false;
    }

    @Override
    public List<Object> handle(Update update) {
        return List.of();
    }
}
