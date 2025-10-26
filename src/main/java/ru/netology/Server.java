package ru.netology;

import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    private static final List<String> VALID_PATHS = List.of(
            "/index.html", "/spring.svg", "/spring.png", "/resources.html",
            "/styles.css", "/app.js", "/links.html", "/forms.html",
            "/classic.html", "/events.html", "/events.js", "/upload.html", "/upload"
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
        try {
            InputStream rawInput = socket.getInputStream();
            OutputStream rawOutput = socket.getOutputStream();

            BufferedReader reader = new BufferedReader(new InputStreamReader(rawInput, "ISO-8859-1"));
            BufferedOutputStream out = new BufferedOutputStream(rawOutput);

            String requestLine = reader.readLine();
            if (requestLine == null) {
                socket.close();
                return;
            }

            String[] startLine = requestLine.split(" ");
            if (startLine.length != 3) {
                sendErrorResponse(out, 400, "Bad Request");
                socket.close();
                return;
            }

            String method = startLine[0];
            String fullPath = startLine[1];
            String version = startLine[2];

            Map<String, String> headers = new HashMap<>();
            String headerLine;
            while ((headerLine = reader.readLine()) != null && !headerLine.isEmpty()) {
                String[] headerParts = headerLine.split(":", 2);
                if (headerParts.length == 2) {
                    headers.put(headerParts[0].trim().toLowerCase(), headerParts[1].trim());
                }
            }

            byte[] body = null;
            String contentType = headers.get("content-type");
            String contentLengthStr = headers.get("content-length");

            if ("POST".equalsIgnoreCase(method) && contentLengthStr != null) {
                int contentLength;
                try {
                    contentLength = Integer.parseInt(contentLengthStr);
                } catch (NumberFormatException e) {
                    sendErrorResponse(out, 400, "Invalid Content-Length");
                    socket.close();
                    return;
                }

                body = new byte[contentLength];
                int total = 0;
                while (total < contentLength) {
                    int read = rawInput.read(body, total, contentLength - total);
                    if (read == -1) break;
                    total += read;
                }
            }

            Request request = new Request(fullPath, body, contentType);

            if ("POST".equalsIgnoreCase(method)) {
                if ("/upload".equals(request.getPath())) {
                    try {
                        Path uploadDir = Path.of("uploads");
                        Files.createDirectories(uploadDir);

                        boolean hasFile = false;
                        for (Part part : request.getParts()) {
                            if (part.isFile()) {
                                part.saveTo(uploadDir);
                                hasFile = true;
                            }
                        }

                        String message = hasFile ? "Files uploaded successfully!" : "No files uploaded.";
                        String response = "HTTP/1.1 200 OK\r\n" +
                                "Content-Type: text/plain; charset=utf-8\r\n" +
                                "Content-Length: " + message.getBytes("UTF-8").length + "\r\n" +
                                "Connection: close\r\n" +
                                "\r\n" +
                                message;
                        out.write(response.getBytes("UTF-8"));
                        out.flush();
                        socket.close();
                        return;
                    } catch (Exception e) {
                        System.err.println("Upload error: " + e.getMessage());
                        sendErrorResponse(out, 500, "Internal Server Error");
                        socket.close();
                        return;
                    }
                } else {
                    sendErrorResponse(out, 404, "Not Found");
                    socket.close();
                    return;
                }
            }

            if (!"GET".equalsIgnoreCase(method)) {
                sendErrorResponse(out, 405, "Method Not Allowed");
                socket.close();
                return;
            }

            if (!VALID_PATHS.contains(request.getPath())) {
                sendErrorResponse(out, 404, "Not Found");
                socket.close();
                return;
            }

            Path filePath = Path.of(".", "public", request.getPath());
            if (!Files.exists(filePath)) {
                sendErrorResponse(out, 404, "Not Found");
                socket.close();
                return;
            }

            String mimeType = Files.probeContentType(filePath);

            if ("/classic.html".equals(request.getPath())) {
                String template = Files.readString(filePath);
                String content = template.replace("{time}", LocalDateTime.now().toString());
                byte[] contentBytes = content.getBytes("UTF-8");

                String headersStr = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: " + mimeType + "\r\n" +
                        "Content-Length: " + contentBytes.length + "\r\n" +
                        "Connection: close\r\n" +
                        "\r\n";
                out.write(headersStr.getBytes("UTF-8"));
                out.write(contentBytes);
                out.flush();
                socket.close();
                return;
            }

            long length = Files.size(filePath);
            String headersStr = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: " + mimeType + "\r\n" +
                    "Content-Length: " + length + "\r\n" +
                    "Connection: close\r\n" +
                    "\r\n";
            out.write(headersStr.getBytes("UTF-8"));
            Files.copy(filePath, out);
            out.flush();
            socket.close();

        } catch (Exception e) {
            System.err.println("Error handling connection: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void sendErrorResponse(BufferedOutputStream out, int statusCode, String statusText) {
        try {
            String response = "HTTP/1.1 " + statusCode + " " + statusText + "\r\n" +
                    "Content-Length: 0\r\n" +
                    "Connection: close\r\n" +
                    "\r\n";
            out.write(response.getBytes("UTF-8"));
            out.flush();
        } catch (IOException e) {
            System.err.println("Error sending error response: " + e.getMessage());
        }
    }
}