package ru.kb251.chat.server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.kb251.chat.common.Message;
import ru.kb251.chat.exception.ChatException;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ChatServer {
    private static final Logger log = LoggerFactory.getLogger(ChatServer.class);

    private final ServerConfig config;
    private final UserStorage storage;
    private final Map<String, ClientHandler> onlineClients = new ConcurrentHashMap<>();

    public ChatServer(ServerConfig config, UserStorage storage) {
        this.config = config;
        this.storage = storage;
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(config.getPort())) {
            log.info("Сервер запущен на порту {}", config.getPort());

            while (true) {
                Socket clientSocket = serverSocket.accept();
                log.info("Новое подключение с адреса {}", clientSocket.getRemoteSocketAddress());
                ClientHandler handler = new ClientHandler(clientSocket, this, storage);
                Thread thread = new Thread(handler);
                thread.start();
            }
        } catch (IOException e) {
            log.error("Критическая ошибка сервера", e);
        }
    }

    public boolean registerOnlineClient(String username, ClientHandler handler) {
        return onlineClients.putIfAbsent(username.toLowerCase(), handler) == null;
    }

    public void removeClient(String username, ClientHandler handler) {
        onlineClients.remove(username.toLowerCase(), handler);
    }

    public void broadcast(Message msg) {
        for (ClientHandler client : onlineClients.values()) {
            client.send(msg);
        }
    }

    public void broadcastUserCount() {
        broadcast(Message.userCount(onlineClients.size()));
    }

    public static void main(String[] args) {
        try {
            ServerConfig config = ServerConfig.load();
            UserStorage storage = new UserStorage(config.getUsersFile());
            new ChatServer(config, storage).start();
        } catch (ChatException e) {
            log.error("Не удалось запустить сервер: {}", e.getMessage(), e);
        }
    }
}