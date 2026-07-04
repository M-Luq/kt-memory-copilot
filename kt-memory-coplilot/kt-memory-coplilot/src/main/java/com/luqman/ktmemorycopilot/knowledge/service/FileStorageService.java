package com.luqman.ktmemorycopilot.knowledge.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stores note attachments (images, PDFs, other files) on local disk under
 * {@code app.storage.upload-dir}. Swap this out for an S3-backed
 * implementation later without touching any calling code - the public
 * methods here (store/loadAsResource/delete) are the only surface other
 * classes depend on.
 */
@Slf4j
@Service
public class FileStorageService {

    private final Path rootDir;

    public FileStorageService(@Value("${app.storage.upload-dir:./uploads}") String uploadDir) {
        this.rootDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootDir);
        } catch (IOException e) {
            throw new RuntimeException("Could not create upload directory: " + rootDir, e);
        }
    }

    /**
     * Saves the file under {@code workspaceId/<uuid>-<originalFilename>} and
     * returns the path relative to the upload root (what gets persisted on
     * the note entity).
     */
    public String store(Long workspaceId, MultipartFile file) {
        String originalName = sanitize(file.getOriginalFilename());
        String storedName = UUID.randomUUID() + "-" + originalName;
        String relativePath = workspaceId + "/" + storedName;

        Path target = rootDir.resolve(relativePath).normalize();
        if (!target.startsWith(rootDir)) {
            throw new IllegalArgumentException("Invalid attachment filename: " + originalName);
        }

        try {
            Files.createDirectories(target.getParent());
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Failed to store attachment " + originalName, e);
        }

        log.info("Stored attachment for workspace {} at {}", workspaceId, relativePath);
        return relativePath;
    }

    public Resource loadAsResource(String relativePath) {
        try {
            Path file = rootDir.resolve(relativePath).normalize();
            if (!file.startsWith(rootDir)) {
                throw new IllegalArgumentException("Invalid attachment path: " + relativePath);
            }
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new RuntimeException("Attachment not found or unreadable: " + relativePath);
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new RuntimeException("Invalid attachment path: " + relativePath, e);
        }
    }

    /** Reads the raw bytes - used to hand the real file to Cognee's /remember multipart body. */
    public byte[] readBytes(String relativePath) {
        try {
            return Files.readAllBytes(rootDir.resolve(relativePath).normalize());
        } catch (IOException e) {
            throw new RuntimeException("Failed to read attachment: " + relativePath, e);
        }
    }

    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(rootDir.resolve(relativePath).normalize());
        } catch (IOException e) {
            log.warn("Failed to delete attachment {}: {}", relativePath, e.getMessage());
        }
    }

    private String sanitize(String filename) {
        if (filename == null || filename.isBlank()) {
            return "file";
        }
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
