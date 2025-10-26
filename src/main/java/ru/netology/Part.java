package ru.netology;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Part {
    private final String name;
    private final String fileName; // null для обычных полей
    private final String contentType;
    private final byte[] content;

    public Part(String name, String fileName, String contentType, byte[] content) {
        this.name = name;
        this.fileName = fileName;
        this.contentType = contentType != null ? contentType : "text/plain";
        this.content = content;
    }

    public String getName() {
        return name;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getContent() {
        return content;
    }

    public String getContentAsString() {
        return new String(content);
    }

    public boolean isFile() {
        return fileName != null && !fileName.isEmpty();
    }

    public void saveTo(Path directory) throws IOException {
        if (!isFile()) {
            throw new IllegalStateException("Part is not a file");
        }
        Path filePath = directory.resolve(fileName);
        Files.write(filePath, content);
    }
}