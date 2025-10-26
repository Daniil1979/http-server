package ru.netology;

import java.util.HashMap;
import java.util.Map;

public class Request {
    private final String path;
    private final Map<String, String> queryParams;

    public Request(String fullPath) {
        String[] parts = fullPath.split("\\?", 2);
        this.path = parts[0];

        this.queryParams = new HashMap<>();
        if (parts.length == 2) {
            parseQuery(parts[1]);
        }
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
        try {
            return s.replace("+", " ").replace("%20", " ");
        } catch (Exception e) {
            return s;
        }
    }

    public String getPath() {
        return path;
    }

    public Map<String, String> getQueryParams() {
        return queryParams;
    }

    @Override
    public String toString() {
        return "Request{path='" + path + "', queryParams=" + queryParams + '}';
    }
}