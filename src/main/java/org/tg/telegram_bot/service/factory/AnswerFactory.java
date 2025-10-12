package org.tg.telegram_bot.service.factory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.methods.ParseMode;
import org.telegram.telegrambots.meta.api.methods.send.SendDocument;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.methods.send.SendVideo;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.DeleteMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageCaption;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageMedia;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.media.InputMediaPhoto;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.tg.telegram_bot.service.util.TextUtilService;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerFactory {
    private final TextUtilService textUtilService;

    public SendMessage sendMessage(Long chatId, String text, InlineKeyboardMarkup keyboardMarkup) {
        return SendMessage.builder()
                .chatId(chatId)
                .parseMode(ParseMode.MARKDOWNV2)
                .disableWebPagePreview(true)
                .replyMarkup(keyboardMarkup)
                .text(textUtilService.escapeMarkdown(text))
                .build();
    }

    public SendVideo sendVideo(Long chatId, File videoFile, String caption, InlineKeyboardMarkup keyboardMarkup) {
        return SendVideo.builder()
                .chatId(chatId)
                .video(new InputFile(videoFile))
                .caption(textUtilService.escapeMarkdown(caption))
                .parseMode(ParseMode.MARKDOWNV2)
                .replyMarkup(keyboardMarkup)
                .build();
    }

    /**
     * Отправка больших файлов (до 2 ГБ), в том числе видео как документа.
     */
    public SendDocument sendDocument(Long chatId, File documentFile, String caption, InlineKeyboardMarkup keyboardMarkup) {
        return SendDocument.builder()
                .chatId(chatId)
                .document(new InputFile(documentFile))
                .caption(textUtilService.escapeMarkdown(caption))
                .parseMode(ParseMode.MARKDOWNV2)
                .replyMarkup(keyboardMarkup)
                .build();
    }
}