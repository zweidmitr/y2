package org.tg.telegram_bot.service.command;

public enum TelegramCommands {
    START_COMMAND("/start"),
    INFO_COMMAND("/info");

    private final String commandValue;

    TelegramCommands(String commandValue) {
        this.commandValue = commandValue;
    }

    public String getCommandValue() {
        return commandValue;
    }
}
