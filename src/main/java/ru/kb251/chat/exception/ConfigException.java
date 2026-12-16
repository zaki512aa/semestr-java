package ru.kb251.chat.exception;

public class ConfigException extends ChatException {
    public ConfigException(String message) {
        super(message);
    }

    public ConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}