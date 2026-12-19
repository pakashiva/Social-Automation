package com.chloros.usermanagement.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {

    private final Path root;

    public FileStorageService(@Value("${chloros.storage-dir}") String storageDir) throws IOException {
        this.root = Path.of(storageDir).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
        Files.createDirectories(this.root.resolve("invoices"));
        Files.createDirectories(this.root.resolve("dispatch_reports"));
    }

    public Path root() {
        return root;
    }

    public String storeInvoice(String relativeName, MultipartFile file) throws IOException {
        Path target = root.resolve("invoices").resolve(relativeName).normalize();
        Files.createDirectories(target.getParent());
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return root.relativize(target).toString();
    }

    public String storeDispatchReport(String filename, MultipartFile file) throws IOException {
        Path target = root.resolve("dispatch_reports").resolve(filename).normalize();
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return filename;
    }

    public Path resolveStored(String relative) {
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage path");
        }
        return path;
    }

    public Path dispatchReport(String filename) {
        return root.resolve("dispatch_reports").resolve(filename).normalize();
    }

    public void deleteIfExists(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Best-effort cleanup, matching the original app.
        }
    }
}
