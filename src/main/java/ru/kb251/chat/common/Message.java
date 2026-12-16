package ru.kb251.chat.common;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class Message {
    private MessageType type;
    private String sender;
    private String password;
    private String text;
    private String time;
    private Integer onlineCount;

    public Message() {
    }

    public Message(MessageType type) {
        this.type = type;
    }

    public static Message authRequest(MessageType type, String login, String password) {
        Message msg = new Message(type);
        msg.setSender(login);
        msg.setPassword(password);
        return msg;
    }

    public static Message chat(String sender, String text, String time) {
        Message msg = new Message(MessageType.CHAT);
        msg.setSender(sender);
        msg.setText(text);
        msg.setTime(time);
        return msg;
    }

    public static Message system(String text) {
        Message msg = new Message(MessageType.SYSTEM);
        msg.setText(text);
        return msg;
    }

    public static Message userCount(int count) {
        Message msg = new Message(MessageType.USER_COUNT);
        msg.setOnlineCount(count);
        return msg;
    }

    public MessageType getType() {
        return type;
    }

    public void setType(MessageType type) {
        this.type = type;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public Integer getOnlineCount() {
        return onlineCount;
    }

    public void setOnlineCount(Integer onlineCount) {
        this.onlineCount = onlineCount;
    }
}