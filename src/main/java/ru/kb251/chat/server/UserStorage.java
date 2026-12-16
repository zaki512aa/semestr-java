package ru.kb251.chat.server;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.kb251.chat.exception.AuthException;
import ru.kb251.chat.exception.StorageException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UserStorage {
    private final Path filePath;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, User> users = new HashMap<>();

    public UserStorage(String fileName) throws StorageException {
        this.filePath = Path.of(fileName);
        load();
    }

    private void load() throws StorageException {
        if (!Files.exists(filePath)) {
            return;
        }
        try {
            if (Files.size(filePath) == 0) {
                return;
            }
            List<User> list = mapper.readValue(filePath.toFile(), new TypeReference<>() {});
            for (User u : list) {
                users.put(u.getUsername().toLowerCase(), u);
            }
        } catch (IOException e) {
            throw new StorageException("Не удалось прочитать файл пользователей: " + filePath, e);
        }
    }

    private void save() throws StorageException {
        try {
            if (filePath.getParent() != null) {
                Files.createDirectories(filePath.getParent());
            }
            mapper.writerWithDefaultPrettyPrinter()
                    .writeValue(filePath.toFile(), new ArrayList<>(users.values()));
        } catch (IOException e) {
            throw new StorageException("Не удалось сохранить файл пользователей: " + filePath, e);
        }
    }

    public synchronized User register(String username, String password) throws AuthException, StorageException {
        validateCredentials(username, password);
        String key = username.trim().toLowerCase();

        if (users.containsKey(key)) {
            throw new AuthException("Логин уже занят");
        }

        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash(password, salt);
        User user = new User(username.trim(), hash, salt);

        users.put(key, user);
        save();
        return user;
    }

    public synchronized User authenticate(String username, String password) throws AuthException {
        validateCredentials(username, password);
        User user = users.get(username.trim().toLowerCase());

        if (user == null || !PasswordUtil.verify(password, user.getSalt(), user.getPasswordHash())) {
            throw new AuthException("Неверный логин или пароль");
        }
        return user;
    }

    private void validateCredentials(String username, String password) throws AuthException {
        if (username == null || username.isBlank()) {
            throw new AuthException("Логин не может быть пустым");
        }
        if (username.trim().length() < 3) {
            throw new AuthException("Логин должен быть от 3 символов");
        }
        if (password == null || password.length() < 4) {
            throw new AuthException("Пароль должен быть от 4 символов");
        }
    }
}