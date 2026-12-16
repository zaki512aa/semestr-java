package ru.kb251.chat.client;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.kb251.chat.common.Message;
import ru.kb251.chat.common.MessageType;
import ru.kb251.chat.exception.ChatException;
import ru.kb251.chat.server.ServerConfig;

public class ChatClientApp extends Application {
    private static final Logger log = LoggerFactory.getLogger(ChatClientApp.class);

    private Stage stage;
    private final ChatConnection connection = new ChatConnection();

    private TextField hostField;
    private TextField portField;
    private TextField loginField;
    private PasswordField passwordField;
    private Label authStatusLabel;

    private final TextArea chatArea = new TextArea();
    private final Label userLabel = new Label();
    private final Label onlineLabel = new Label("Онлайн: 0");
    private TextField messageField;

    private String currentUser;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        primaryStage.setTitle("Чат — КБ-251");

        String defaultHost = "localhost";
        int defaultPort = 8080;
        try {
            ServerConfig cfg = ServerConfig.load();
            defaultHost = cfg.getHost();
            defaultPort = cfg.getPort();
        } catch (ChatException e) {
            log.error("Не удалось прочитать конфиг клиента, взяты значения по умолчанию", e);
        }

        primaryStage.setScene(buildAuthScene(defaultHost, defaultPort));
        primaryStage.setOnCloseRequest(e -> {
            connection.close();
            log.info("Клиент закрыт");
            Platform.exit();
        });
        primaryStage.show();
    }

    private Scene buildAuthScene(String defaultHost, int defaultPort) {
        Label title = new Label("Вход в общий чат");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        hostField = new TextField(defaultHost);
        hostField.setPromptText("Хост");

        portField = new TextField(String.valueOf(defaultPort));
        portField.setPromptText("Порт");
        portField.setPrefWidth(80);

        HBox serverBox = new HBox(8, hostField, portField);
        HBox.setHgrow(hostField, Priority.ALWAYS);

        loginField = new TextField();
        loginField.setPromptText("Логин");

        passwordField = new PasswordField();
        passwordField.setPromptText("Пароль");

        Button loginBtn = new Button("Войти");
        loginBtn.setMaxWidth(Double.MAX_VALUE);
        loginBtn.setOnAction(e -> sendAuth(MessageType.LOGIN));

        Button registerBtn = new Button("Регистрация");
        registerBtn.setMaxWidth(Double.MAX_VALUE);
        registerBtn.setOnAction(e -> sendAuth(MessageType.REGISTER));

        HBox buttons = new HBox(10, loginBtn, registerBtn);
        HBox.setHgrow(loginBtn, Priority.ALWAYS);
        HBox.setHgrow(registerBtn, Priority.ALWAYS);

        authStatusLabel = new Label();
        authStatusLabel.setStyle("-fx-text-fill: #c62828;");
        authStatusLabel.setWrapText(true);

        VBox root = new VBox(12,
                title,
                new Label("Сервер:"), serverBox,
                new Label("Логин:"), loginField,
                new Label("Пароль:"), passwordField,
                buttons,
                authStatusLabel
        );
        root.setPadding(new Insets(20));
        root.setAlignment(Pos.CENTER_LEFT);

        return new Scene(root, 340, 340);
    }

    private Scene buildChatScene() {
        userLabel.setText("Вы: " + currentUser);
        userLabel.setStyle("-fx-font-weight: bold;");
        onlineLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #2e7d32;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox topBar = new HBox(10, userLabel, spacer, onlineLabel);
        topBar.setPadding(new Insets(10, 12, 10, 12));
        topBar.setStyle("-fx-background-color: #f0f0f0; -fx-border-color: #d0d0d0; -fx-border-width: 0 0 1 0;");

        chatArea.setEditable(false);
        chatArea.setWrapText(true);

        messageField = new TextField();
        messageField.setPromptText("Введите сообщение...");
        messageField.setOnAction(e -> sendChatMessage());

        Button sendBtn = new Button("Отправить");
        sendBtn.setOnAction(e -> sendChatMessage());

        HBox bottomBar = new HBox(8, messageField, sendBtn);
        HBox.setHgrow(messageField, Priority.ALWAYS);
        bottomBar.setPadding(new Insets(10));

        BorderPane root = new BorderPane();
        root.setTop(topBar);
        root.setCenter(chatArea);
        root.setBottom(bottomBar);

        return new Scene(root, 560, 440);
    }

    private void sendAuth(MessageType type) {
        String login = loginField.getText().trim();
        String password = passwordField.getText();

        if (login.isEmpty() || password.isEmpty()) {
            authStatusLabel.setText("Заполните логин и пароль");
            return;
        }

        try {
            if (!connection.isConnected()) {
                String host = hostField.getText().trim();
                int port = Integer.parseInt(portField.getText().trim());
                connection.connect(host, port, this::onServerMessage, this::onDisconnect);
            }

            authStatusLabel.setText("");
            log.info("Отправка запроса {} для пользователя {}", type, login);
            connection.send(Message.authRequest(type, login, password));
        } catch (NumberFormatException e) {
            log.error("Некорректный порт: {}", portField.getText(), e);
            authStatusLabel.setText("Порт должен быть числом");
        } catch (ChatException e) {
            log.error("Ошибка подключения при авторизации", e);
            authStatusLabel.setText(e.getMessage());
        }
    }

    private void sendChatMessage() {
        String text = messageField.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        try {
            Message msg = new Message(MessageType.CHAT);
            msg.setText(text);
            connection.send(msg);
            log.info("Отправлено сообщение: {}", text);
            messageField.clear();
        } catch (ChatException e) {
            log.error("Ошибка отправки сообщения", e);
            chatArea.appendText("[Ошибка] " + e.getMessage() + "\n");
        }
    }

    private void onServerMessage(Message msg) {
        Platform.runLater(() -> {
            switch (msg.getType()) {
                case AUTH_OK -> {
                    currentUser = msg.getSender();
                    log.info("Успешный вход под логином {}", currentUser);
                    stage.setScene(buildChatScene());
                    stage.setTitle("Чат — " + currentUser);
                }
                case AUTH_ERROR -> {
                    log.error("Сервер отклонил вход: {}", msg.getText());
                    authStatusLabel.setText(msg.getText());
                }
                case CHAT -> {
                    String line = String.format("[%s] %s: %s%n", msg.getTime(), msg.getSender(), msg.getText());
                    chatArea.appendText(line);
                }
                case SYSTEM -> chatArea.appendText("*** " + msg.getText() + " ***\n");
                case USER_COUNT -> {
                    if (msg.getOnlineCount() != null) {
                        onlineLabel.setText("Онлайн: " + msg.getOnlineCount());
                    }
                }
                default -> { }
            }
        });
    }

    private void onDisconnect(String reason) {
        Platform.runLater(() -> {
            if (currentUser != null) {
                chatArea.appendText("*** " + reason + " ***\n");
                onlineLabel.setText("Онлайн: 0");
            } else {
                authStatusLabel.setText(reason);
            }
        });
    }
}