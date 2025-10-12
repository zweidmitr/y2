package org.tg.telegram_bot.service.command;

public enum TelegramCommands {
    START_COMMAND("/start"),
    INFO_COMMAND("/info"),
    ADD_CHANNEL("/add"),
    MY_CHANNELS("/my"),
    DELETE_CHANNEL("/delete");

    private final String commandValue;

    TelegramCommands(String commandValue) {
        this.commandValue = commandValue;
    }

    public String getCommandValue() {
        return commandValue;
    }
}
