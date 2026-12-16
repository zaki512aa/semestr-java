package ru.kb251.chat.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.kb251.chat.exception.ChatException;

public final class JsonUtil {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonUtil() {
    }

    public static String toJson(Message message) throws ChatException {
        try {
            return MAPPER.writeValueAsString(message);
        } catch (JsonProcessingException e) {
            throw new ChatException("Не удалось сериализовать сообщение в JSON", e);
        }
    }

    public static Message fromJson(String json) throws ChatException {
        try {
            return MAPPER.readValue(json, Message.class);
        } catch (JsonProcessingException e) {
            throw new ChatException("Некорректный JSON от удалённой стороны", e);
        }
    }
}