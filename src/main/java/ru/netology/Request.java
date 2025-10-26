package ru.netology;

import java.util.*;

public class Request {
    private final String path;
    private final Map<String, String> queryParams;
    private final Map<String, List<String>> parameters; // обычные параметры (из form-urlencoded или multipart)
    private final List<Part> parts;
    private final byte[] body;

    public Request(String fullPath) {
        this(fullPath, null, null);
    }

    public Request(String fullPath, byte[] body, String contentType) {
        String[] pathAndQuery = fullPath.split("\\?", 2);
        this.path = pathAndQuery[0];
        this.queryParams = new HashMap<>();
        if (pathAndQuery.length == 2) {
            parseQuery(pathAndQuery[1]);
        }

        this.body = body;
        this.parts = new ArrayList<>();
        this.parameters = new HashMap<>();

        if (body != null && contentType != null && contentType.startsWith("multipart/form-data")) {
            try {
                String boundary = extractBoundary(contentType);
                if (boundary != null) {
                    List<Part> parsedParts = MultipartParser.parse(body, boundary);
                    this.parts.addAll(parsedParts);

                    for (Part part : parsedParts) {
                        if (!part.isFile()) {
                            parameters.computeIfAbsent(part.getName(), k -> new ArrayList<>())
                                    .add(part.getContentAsString());
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("Error parsing multipart: " + e.getMessage());
            }
        }
    }

    private String extractBoundary(String contentType) {
        int idx = contentType.indexOf("boundary=");
        if (idx == -1) return null;
        String boundary = contentType.substring(idx + 9).trim();
        if (boundary.startsWith("\"") && boundary.endsWith("\"")) {
            boundary = boundary.substring(1, boundary.length() - 1);
        }
        return boundary;
    }

    private void parseQuery(String query) {
        if (query.isEmpty()) return;
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            String[] keyValue = pair.split("=", 2);
            String key = decode(keyValue[0]);
            String value = keyValue.length == 2 ? decode(keyValue[1]) : "";
            queryParams.put(key, value);
        }
    }

    private static String decode(String s) {
        return s.replace("+", " ").replace("%20", " ");
    }


    public String getPath() {
        return path;
    }

    public Map<String, String> getQueryParams() {
        return queryParams;
    }

    public List<Part> getParts() {
        return new ArrayList<>(parts);
    }

    public Part getPart(String name) {
        return parts.stream()
                .filter(p -> name.equals(p.getName()))
                .findFirst()
                .orElse(null);
    }

    public List<String> getParameterValues(String name) {
        return parameters.getOrDefault(name, List.of());
    }

    public String getParameter(String name) {
        List<String> values = getParameterValues(name);
        return values.isEmpty() ? null : values.get(0);
    }

    public byte[] getBody() {
        return body;
    }
}