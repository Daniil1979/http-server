package ru.netology;

import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    private static final List<String> VALID_PATHS = List.of(
            "/index.html", "/spring.svg", "/spring.png", "/resources.html",
            "/styles.css", "/app.js", "/links.html", "/forms.html",
            "/classic.html", "/events.html", "/events.js"
    );

    private final int port;
    private final ExecutorService threadPool;

    public Server(int port) {
        this.port = port;
        this.threadPool = Executors.newFixedThreadPool(64);
    }

    public void start() {
        try (var serverSocket = new java.net.ServerSocket(port)) {
            System.out.println("Server started on port " + port);

            while (true) {
                var socket = serverSocket.accept();
                threadPool.submit(() -> handleConnection(socket));
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            threadPool.shutdown();
        }
    }

    private void handleConnection(Socket socket) {
        try (
                var in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                var out = new BufferedOutputStream(socket.getOutputStream())
        ) {
            String requestLine = in.readLine();
            if (requestLine == null) return;

            String[] parts = requestLine.split(" ");
            if (parts.length != 3) {
                sendErrorResponse(out, 400, "Bad Request");
                return;
            }

            Request request = new Request(parts[1]);

            if (!VALID_PATHS.contains(request.getPath())) {
                sendErrorResponse(out, 404, "Not Found");
                return;
            }

            Path filePath = Path.of(".", "public", request.getPath());
            if (!Files.exists(filePath)) {
                sendErrorResponse(out, 404, "Not Found");
                return;
            }

            String mimeType = Files.probeContentType(filePath);

            if ("/classic.html".equals(request.getPath())) {
                String template = Files.readString(filePath);
                String time = LocalDateTime.now().toString();
                // Можно расширить: if (request.getQueryParams().containsKey("tz")) ...
                String content = template.replace("{time}", time);
                byte[] contentBytes = content.getBytes();
                sendResponse(out, 200, "OK", mimeType, contentBytes);
                return;
            }

            long length = Files.size(filePath);
            sendResponse(out, 200, "OK", mimeType, length, filePath);

        } catch (IOException e) {
            System.err.println("Error handling connection: " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                System.err.println("Error closing socket: " + e.getMessage());
            }
        }
    }

    private void sendErrorResponse(BufferedOutputStream out, int statusCode, String statusText) throws IOException {
        String response = "HTTP/1.1 " + statusCode + " " + statusText + "\r\n" +
                "Content-Length: 0\r\n" +
                "Connection: close\r\n" +
                "\r\n";
        out.write(response.getBytes());
        out.flush();
    }

    private void sendResponse(BufferedOutputStream out, int statusCode, String statusText,
                              String mimeType, byte[] content) throws IOException {
        String headers = "HTTP/1.1 " + statusCode + " " + statusText + "\r\n" +
                "Content-Type: " + mimeType + "\r\n" +
                "Content-Length: " + content.length + "\r\n" +
                "Connection: close\r\n" +
                "\r\n";
        out.write(headers.getBytes());
        out.write(content);
        out.flush();
    }

    private void sendResponse(BufferedOutputStream out, int statusCode, String statusText,
                              String mimeType, long contentLength, Path filePath) throws IOException {
        String headers = "HTTP/1.1 " + statusCode + " " + statusText + "\r\n" +
                "Content-Type: " + mimeType + "\r\n" +
                "Content-Length: " + contentLength + "\r\n" +
                "Connection: close\r\n" +
                "\r\n";
        out.write(headers.getBytes());
        Files.copy(filePath, out);
        out.flush();
    }
}