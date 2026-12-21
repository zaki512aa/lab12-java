package chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class Server {
    private static final int PORT = 8080;
    private static final Logger logger = LoggerFactory.getLogger(Server.class);

    // храним подключенных клиентов: ник -> обработчик
    private static final ConcurrentHashMap<String, ClientHandler> clients = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        logger.info("Сервер запущен на порту {}", PORT);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            logger.error("Ошибка работы сервера", e);
        }
    }

    public static boolean addClient(String nickname, ClientHandler handler) {
        if (nickname == null || nickname.isBlank()) {
            logger.warn("Попытка подключения с пустым ником");
            return false;
        }
        if (clients.putIfAbsent(nickname, handler) != null) {
            logger.warn("Никнейм уже занят: {}", nickname);
            return false;
        }
        logger.info("Пользователь подключился: {}", nickname);
        return true;
    }

    public static void removeClient(String nickname) {
        if (nickname != null && clients.remove(nickname) != null) {
            logger.info("Пользователь отключился: {}", nickname);
        }
    }

    public static Set<String> getUsernames() {
        return clients.keySet();
    }

    public static void broadcast(String sender, String text) {
        logger.info("Входящее сообщение | От: {} | Кому: ALL | Текст: {}", sender, text);
        String formatted = "[" + sender + " -> ALL]: " + text;

        for (ClientHandler client : clients.values()) {
            client.sendMessage(formatted);
        }
    }

    public static boolean sendPrivate(String sender, String recipient, String text) {
        logger.info("Входящее сообщение | От: {} | Кому: {} | Текст: {}", sender, recipient, text);
        ClientHandler target = clients.get(recipient);

        if (target == null) {
            logger.warn("Получатель '{}' не найден (отправитель: {})", recipient, sender);
            return false;
        }

        String formatted = "[" + sender + " -> " + recipient + "]: " + text;
        target.sendMessage(formatted);
        return true;
    }
}