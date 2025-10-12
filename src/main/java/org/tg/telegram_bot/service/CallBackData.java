package org.tg.telegram_bot.service;

/**
 * Вспомогательный класс для генерации и разбора callbackData,
 * которые используются в кнопках бота.
 */
public class CallBackData {

    // 🔹 Префиксы для разных подсистем (если появятся новые — добавляем сюда)
    private static final String PREFIX_DELETE_CHANNEL = "delete_channel:"; // удаление канала     // пример из другой логики

    /**
     * Проверяет, относится ли callback к “нашим” типам (известным ботом).
     *
     * @param data callbackData из Telegram
     * @return true, если это известный callback (удаление, recipe и т.д.)
     */
    public static boolean isCallbackData(String data) {
        if (data == null || data.isBlank()) return false;

        return data.startsWith(PREFIX_DELETE_CHANNEL);
    }

    /**
     * Проверяет, что callback связан именно с удалением YouTube-канала.
     */
    public static boolean isDeleteChannel(String data) {
        return data != null && data.startsWith(PREFIX_DELETE_CHANNEL);
    }

    /**
     * Извлекает ID канала из callbackData формата delete_channel:<id>
     */
    public static Long extractChannelId(String data) {
        if (!isDeleteChannel(data)) return null;
        try {
            return Long.parseLong(data.substring(PREFIX_DELETE_CHANNEL.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
