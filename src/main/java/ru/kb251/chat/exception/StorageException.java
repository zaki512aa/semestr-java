package ru.kb251.chat.exception;

public class StorageException extends ChatException {
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}