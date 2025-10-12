package org.tg.telegram_bot.service;

/**
 * Вспомогательный класс для генерации и разбора callbackData,
 * которые используются в кнопках бота.
 */
public class CallBackData {
    /**
     * “Наш” callback — любой из
     */
    public static boolean isCallbackData(String data) {
        if (data == null) return false;
        return true;
    }
}
