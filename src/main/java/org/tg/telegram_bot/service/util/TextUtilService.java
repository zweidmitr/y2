package org.tg.telegram_bot.service.util;

import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TextUtilService {

    /**
     * Экранирует специальные символы в тексте согласно правилам MarkdownV2,
     * кроме содержимого внутри кодовых блоков (```...```) и ссылок ([текст](url)).
     */
    public String escapeMarkdown(String text) {
        StringBuilder result = new StringBuilder();
        boolean isCodeBlock = false;
        String escapeChars = "_*[]()~`>#+-=|{}!.";
        Pattern pattern = Pattern.compile("[" + Pattern.quote(escapeChars) + "]");

        String[] lines = text.split("\n");
        for (String line : lines) {
            if (line.trim().startsWith("```")) {
                isCodeBlock = !isCodeBlock;
                result.append(line).append("\n");
                continue;
            }

            if (!isCodeBlock) {
                // Экранируем вне ссылок
                StringBuilder escaped = new StringBuilder();
                int i = 0;
                while (i < line.length()) {
                    char ch = line.charAt(i);
                    // если встречаем '[', пытаемся найти конструкцию [текст](ссылка)
                    if (ch == '[') {
                        int closingBracket = line.indexOf(']', i);
                        int openingParen = (closingBracket != -1) ? line.indexOf('(', closingBracket) : -1;
                        int closingParen = (openingParen != -1) ? findClosingParen(line, openingParen) : -1;

                        if (closingBracket != -1 && openingParen != -1 && closingParen != -1) {
                            // добавляем всё как есть, без экранирования
                            escaped.append(line, i, closingParen + 1);
                            i = closingParen + 1;
                            continue;
                        }
                    }

                    // обычное экранирование
                    if (escapeChars.indexOf(ch) >= 0) {
                        escaped.append("\\").append(ch);
                    } else if (ch == '\\') {
                        escaped.append("\\\\");
                    } else {
                        escaped.append(ch);
                    }
                    i++;
                }
                line = escaped.toString();
            }

            result.append(line).append("\n");
        }

        return result.toString();
    }

    /**
     * Находит позицию закрывающей круглой скобки, учитывая возможные вложенные.
     */
    private int findClosingParen(String text, int openIndex) {
        int depth = 0;
        for (int i = openIndex; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') depth++;
            if (c == ')') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }
}
