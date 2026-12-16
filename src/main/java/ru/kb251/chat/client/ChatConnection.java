package ru.kb251.chat.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.kb251.chat.common.JsonUtil;
import ru.kb251.chat.common.Message;
import ru.kb251.chat.exception.ChatException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class ChatConnection {
    private static final Logger log = LoggerFactory.getLogger(ChatConnection.class);

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private volatile boolean connected;

    public void connect(String host, int port,
                        Consumer<Message> onMessage,
                        Consumer<String> onDisconnect) throws ChatException {
        try {
            socket = new Socket(host, port);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            connected = true;

            // отдельный поток на чтение, чтобы не вешать JavaFX UI
            Thread reader = new Thread(() -> listen(onMessage, onDisconnect));
            reader.setDaemon(true);
            reader.start();
        } catch (IOException e) {
            throw new ChatException("Не удалось подключиться к серверу " + host + ":" + port, e);
        }
    }

    private void listen(Consumer<Message> onMessage, Consumer<String> onDisconnect) {
        try {
            String line;
            while (connected && (line = in.readLine()) != null) {
                try {
                    Message msg = JsonUtil.fromJson(line);
                    onMessage.accept(msg);
                } catch (ChatException e) {
                    log.error("Ошибка чтения JSON от сервера", e);
                }
            }
        } catch (IOException e) {
            if (connected) {
                log.error("Потеряно соединение с сервером", e);
                onDisconnect.accept("Соединение с сервером потеряно");
            }
        } finally {
            connected = false;
        }
    }

    public void send(Message msg) throws ChatException {
        if (!connected || out == null) {
            throw new ChatException("Нет активного подключения к серверу");
        }
        out.println(JsonUtil.toJson(msg));
        if (out.checkError()) {
            throw new ChatException("Ошибка отправки данных на сервер");
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public void close() {
        connected = false;
        if (socket != null && !socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException e) {
                log.error("Ошибка при закрытии клиентского сокета", e);
            }
        }
    }
}