package ru.kb251.chat.server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.kb251.chat.common.JsonUtil;
import ru.kb251.chat.common.Message;
import ru.kb251.chat.common.MessageType;
import ru.kb251.chat.exception.AuthException;
import ru.kb251.chat.exception.ChatException;
import ru.kb251.chat.exception.StorageException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ClientHandler implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(ClientHandler.class);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final Socket socket;
    private final ChatServer server;
    private final UserStorage storage;

    private BufferedReader in;
    private PrintWriter out;
    private String username;

    public ClientHandler(Socket socket, ChatServer server, UserStorage storage) {
        this.socket = socket;
        this.server = server;
        this.storage = storage;
    }

    public String getUsername() {
        return username;
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            if (!handleAuthLoop()) {
                return;
            }

            handleChatLoop();
        } catch (IOException e) {
            if (username != null) {
                log.info("Соединение с пользователем {} разорвано", username);
            }
        } finally {
            disconnect();
        }
    }

    private boolean handleAuthLoop() throws IOException {
        String line;
        while ((line = in.readLine()) != null) {
            try {
                Message req = JsonUtil.fromJson(line);
                if (req.getType() != MessageType.LOGIN && req.getType() != MessageType.REGISTER) {
                    sendAuthError("Сначала нужно войти или зарегистрироваться");
                    continue;
                }

                User user = (req.getType() == MessageType.REGISTER)
                        ? storage.register(req.getSender(), req.getPassword())
                        : storage.authenticate(req.getSender(), req.getPassword());

                if (!server.registerOnlineClient(user.getUsername(), this)) {
                    throw new AuthException("Пользователь уже в сети");
                }

                this.username = user.getUsername();

                Message ok = new Message(MessageType.AUTH_OK);
                ok.setSender(username);
                send(ok);

                if (req.getType() == MessageType.REGISTER) {
                    log.info("Зарегистрирован новый пользователь: {}", username);
                }
                log.info("Пользователь {} вошёл в чат", username);

                server.broadcast(Message.system(username + " подключился к чату"));
                server.broadcastUserCount();
                return true;

            } catch (AuthException e) {
                log.error("Ошибка авторизации: {}", e.getMessage());
                sendAuthError(e.getMessage());
            } catch (StorageException e) {
                log.error("Ошибка хранилища пользователей", e);
                sendAuthError("Внутренняя ошибка сервера при сохранении данных");
            } catch (ChatException e) {
                log.error("Ошибка протокола при авторизации", e);
                sendAuthError("Некорректный формат запроса");
            }
        }
        return false;
    }

    private void handleChatLoop() throws IOException {
        String line;
        while ((line = in.readLine()) != null) {
            try {
                Message msg = JsonUtil.fromJson(line);
                if (msg.getType() == MessageType.CHAT && msg.getText() != null && !msg.getText().isBlank()) {
                    String text = msg.getText().trim();
                    String time = LocalTime.now().format(TIME_FMT);
                    log.info("Сообщение от {}: {}", username, text);
                    server.broadcast(Message.chat(username, text, time));
                }
            } catch (ChatException e) {
                log.error("Ошибка разбора сообщения от {}", username, e);
            }
        }
    }

    private void sendAuthError(String reason) {
        Message err = new Message(MessageType.AUTH_ERROR);
        err.setText(reason);
        send(err);
    }

    public synchronized void send(Message msg) {
        try {
            out.println(JsonUtil.toJson(msg));
        } catch (ChatException e) {
            log.error("Не удалось отправить сообщение клиенту {}", username, e);
        }
    }

    private void disconnect() {
        if (username != null) {
            server.removeClient(username, this);
            log.info("Пользователь {} вышел из чата", username);
            server.broadcast(Message.system(username + " покинул чат"));
            server.broadcastUserCount();
        }
        try {
            socket.close();
        } catch (IOException e) {
            log.error("Ошибка при закрытии сокета", e);
        }
    }
}