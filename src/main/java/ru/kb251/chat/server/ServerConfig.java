package ru.kb251.chat.server;

import ru.kb251.chat.exception.ConfigException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class ServerConfig {
    private final String host;
    private final int port;
    private final String usersFile;

    private ServerConfig(String host, int port, String usersFile) {
        this.host = host;
        this.port = port;
        this.usersFile = usersFile;
    }

    public static ServerConfig load() throws ConfigException {
        Properties props = new Properties();
        Path externalFile = Path.of("application.properties");

        // сначала ищем конфиг рядом с проектом, если нет — берём из resources
        try (InputStream in = Files.exists(externalFile)
                ? Files.newInputStream(externalFile)
                : ServerConfig.class.getResourceAsStream("/application.properties")) {

            if (in == null) {
                throw new ConfigException("Файл application.properties не найден");
            }
            props.load(in);
        } catch (IOException e) {
            throw new ConfigException("Ошибка чтения application.properties", e);
        }

        String host = props.getProperty("server.host", "localhost").trim();
        String usersFile = props.getProperty("storage.users-file", "users.json").trim();

        int port;
        try {
            port = Integer.parseInt(props.getProperty("server.port", "8080").trim());
        } catch (NumberFormatException e) {
            throw new ConfigException("Порт в application.properties должен быть числом", e);
        }

        if (port < 1 || port > 65535) {
            throw new ConfigException("Порт вне допустимого диапазона: " + port);
        }

        return new ServerConfig(host, port, usersFile);
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getUsersFile() {
        return usersFile;
    }
}