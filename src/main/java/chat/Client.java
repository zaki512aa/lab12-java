package chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class Client {
    private static final String HOST = "localhost";
    private static final int PORT = 8080;

    // очередь нужна, чтобы основной поток дождался списка юзеров от потока чтения
    private static final BlockingQueue<String> userListQueue = new LinkedBlockingQueue<>();

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);

        System.out.print("Введите ваш никнейм: ");
        String nickname = scanner.nextLine().trim();

        try (Socket socket = new Socket(HOST, PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {

            // отправляем ник на сервер и ждем подтверждение
            out.println(nickname);
            String response = in.readLine();
            if (response == null || !response.equals("OK")) {
                System.out.println("Не удалось подключиться: " + response);
                return;
            }

            System.out.println("Подключено к серверу как " + nickname);

            // отдельный поток для приема входящих сообщений
            Thread readerThread = new Thread(() -> {
                try {
                    String serverMsg;
                    while ((serverMsg = in.readLine()) != null) {
                        if (serverMsg.startsWith("USERS_LIST:")) {
                            userListQueue.offer(serverMsg.substring("USERS_LIST:".length()));
                        } else {
                            System.out.println("\n" + serverMsg);
                            System.out.print("> ");
                        }
                    }
                } catch (IOException e) {
                    if (!socket.isClosed()) {
                        System.out.println("\nСоединение с сервером потеряно.");
                    }
                }
            });
            readerThread.setDaemon(true);
            readerThread.start();

            // основное меню клиента
            while (true) {
                System.out.println("\nВыберите действие:");
                System.out.println("1 - Широковещательное сообщение (всем)");
                System.out.println("2 - Личное сообщение");
                System.out.println("3 - Выйти");
                System.out.print("> ");

                String choice = scanner.nextLine().trim();

                if (choice.equals("1")) {
                    System.out.print("Введите сообщение: ");
                    String text = scanner.nextLine();
                    out.println("ALL:" + text);

                } else if (choice.equals("2")) {
                    out.println("USERS");
                    String usersLine = userListQueue.take();
                    System.out.println("Подключенные пользователи: " + usersLine);

                    System.out.print("Введите ник получателя: ");
                    String recipient = scanner.nextLine().trim();
                    System.out.print("Введите сообщение: ");
                    String text = scanner.nextLine();

                    out.println("PM:" + recipient + ":" + text);

                } else if (choice.equals("3")) {
                    out.println("EXIT");
                    System.out.println("Отключение от чата...");
                    break;

                } else {
                    System.out.println("Неверный выбор, введите 1, 2 или 3.");
                }
            }
        } catch (IOException | InterruptedException e) {
            System.out.println("Ошибка клиента: " + e.getMessage());
        } finally {
            scanner.close();
        }
    }
}