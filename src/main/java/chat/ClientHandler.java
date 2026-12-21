package chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientHandler implements Runnable {
    private static final Logger logger = LoggerFactory.getLogger(ClientHandler.class);

    private final Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String nickname;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);

            // первым сообщением клиент присылает свой ник
            nickname = in.readLine();
            if (!Server.addClient(nickname, this)) {
                out.println("ERROR: Никнейм пустой или уже занят");
                return;
            }
            out.println("OK");

            String line;
            while ((line = in.readLine()) != null) {
                if (line.equals("EXIT")) {
                    break;
                } else if (line.equals("USERS")) {
                    String list = String.join(",", Server.getUsernames());
                    out.println("USERS_LIST:" + list);
                } else if (line.startsWith("ALL:")) {
                    String text = line.substring(4);
                    Server.broadcast(nickname, text);
                } else if (line.startsWith("PM:")) {
                    // формат: PM:получатель:текст
                    String[] parts = line.split(":", 3);
                    if (parts.length < 3) {
                        logger.warn("Некорректный формат личного сообщения от {}: {}", nickname, line);
                        out.println("Сервер: неверный формат сообщения");
                        continue;
                    }
                    String recipient = parts[1];
                    String text = parts[2];
                    boolean sent = Server.sendPrivate(nickname, recipient, text);
                    if (!sent) {
                        out.println("Сервер: пользователь '" + recipient + "' не найден");
                    }
                } else {
                    logger.warn("Неизвестная команда от {}: {}", nickname, line);
                }
            }
        } catch (IOException e) {
            logger.error("Ошибка соединения с клиентом {}", nickname, e);
        } finally {
            closeResources();
        }
    }

    public void sendMessage(String msg) {
        if (out != null) {
            out.println(msg);
        }
    }

    private void closeResources() {
        Server.removeClient(nickname);
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            logger.error("Ошибка при закрытии ресурсов клиента {}", nickname, e);
        }
    }
}