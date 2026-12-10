package com.reliableplugins.genbucket.util;

public enum Message {

    ERROR_PERMISSION("error-permission", "&cNot enough permissions."),
    NOT_ENOUGH_MONEY("error-no-money", "&cYou do not have enough money to place a GenBucket!"),
    ERROR_NO_ECONOMY("error-no-economy", "&cNo economy plugin is available - paid GenBuckets are disabled."),
    ERROR_WITHDRAW_FAILED("error-withdraw-failed", "&cYour payment could not be processed - please try again."),
    WORLD_NOT_WHITELISTED("error-whitelist", "&cThis world is currently not whitelisted for the /gen test command!"),
    ERROR_NOT_PLAYER("error-not-player", "&cOnly players may execute this command"),
    GEN_WILDERNESS("gen-wilderness", "&c You cannot use a GenBucket in Wilderness!"),
    PLAYER_CANT_GEN_HERE("player-cant-gen-here", "&c You cannot use a GenBucket here!"),
    PLAYER_CANT_GEN_IN_COMBAT("player-cant-gen-in-combat", "&c You cannot use a GenBucket while in combat!"),
    GEN_REPAID("gen-refunded", "&aYour GenBucket could not be placed and has been refunded."),
    GEN_REFUND_FAILED("gen-refund-failed", "&cYour GenBucket could not be placed and the refund failed - contact an administrator.");

    private final String config;
    private String text;

    Message(String config, String text) {
        this.config = config;
        this.text = text;
    }

    public String getMessage() {
        return Util.color(this.text == null ? "" : this.text);
    }

    public void setMessage(String text) {
        this.text = text;
    }

    public String getConfig() {
        return config;
    }

    /** Message for a config key, falling back when the key is unknown or blank. */
    public static String byConfig(String key, String fallback) {
        if (key != null) {
            for (Message message : values()) {
                if (message.config.equalsIgnoreCase(key) && message.text != null && !message.text.isEmpty()) {
                    return message.getMessage();
                }
            }
        }
        return fallback;
    }
}
