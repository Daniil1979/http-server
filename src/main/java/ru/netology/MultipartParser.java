package ru.netology;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MultipartParser {

    private static final Pattern CONTENT_DISPOSITION_PATTERN =
            Pattern.compile("Content-Disposition:\\s*form-data;\\s*name=\"([^\"]+)\"(?:;\\s*filename=\"([^\"]+)\")?",
                    Pattern.CASE_INSENSITIVE);

    private static final Pattern CONTENT_TYPE_PATTERN =
            Pattern.compile("Content-Type:\\s*(.+)", Pattern.CASE_INSENSITIVE);

    public static List<Part> parse(byte[] body, String boundary) throws IOException {
        List<Part> parts = new ArrayList<>();
        String delimiter = "--" + boundary;

        String bodyStr = new String(body, StandardCharsets.ISO_8859_1);
        String[] rawParts = bodyStr.split(delimiter);

        for (String rawPart : rawParts) {
            rawPart = rawPart.trim();
            if (rawPart.isEmpty() || rawPart.equals("--")) continue;

            if (rawPart.startsWith("--")) continue;

            int headerEnd = rawPart.indexOf("\r\n\r\n");
            if (headerEnd == -1) continue;

            String headers = rawPart.substring(0, headerEnd);
            byte[] content = bodyStr.substring(headerEnd + 4).getBytes(StandardCharsets.ISO_8859_1);

            if (content.length >= 2 &&
                    content[content.length - 2] == '\r' &&
                    content[content.length - 1] == '\n') {
                content = java.util.Arrays.copyOf(content, content.length - 2);
            }

            Matcher dispMatcher = CONTENT_DISPOSITION_PATTERN.matcher(headers);
            if (!dispMatcher.find()) continue;

            String name = dispMatcher.group(1);
            String fileName = dispMatcher.group(2); // может быть null

            String contentType = "text/plain";
            Matcher typeMatcher = CONTENT_TYPE_PATTERN.matcher(headers);
            if (typeMatcher.find()) {
                contentType = typeMatcher.group(1).trim();
            } else if (fileName == null) {
                contentType = "text/plain";
            }

            parts.add(new Part(name, fileName, contentType, content));
        }

        return parts;
    }
}