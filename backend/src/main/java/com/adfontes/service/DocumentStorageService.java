package com.adfontes.service;

import jakarta.annotation.PostConstruct;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class DocumentStorageService {
  private final Path storageRoot;

  public DocumentStorageService(@Value("${adfontes.storage.path}") Path storageRoot) {
    this.storageRoot = storageRoot.toAbsolutePath().normalize();
  }

  public void store(UUID documentId, UUID versionId, InputStream content) throws IOException {
    var destination = buildFullPath(documentId, versionId);
    Files.createDirectories(destination.getParent());

    Path tempFile = Files.createTempFile(destination.getParent(), "upload-", ".tmp");

    try {
      try (InputStream in = content) {
        Files.copy(in, tempFile, StandardCopyOption.REPLACE_EXISTING);
      }
      Files.move(tempFile, destination);
    } catch (IOException | RuntimeException failure) {
      try {
        Files.deleteIfExists(tempFile);
      } catch (IOException cleanupFailure) {
        failure.addSuppressed(cleanupFailure);
      }
      throw failure;
    }
  }

  public Resource load(UUID documentId, UUID versionId) throws IOException {
    var path = buildFullPath(documentId, versionId);
    if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
      throw new FileNotFoundException("Document version not found");
    }
    if (!Files.isReadable(path)) {
      throw new AccessDeniedException(path.toString());
    }
    return new FileSystemResource(path);
  }

  public void delete(UUID documentId, UUID versionId) throws IOException {
    var destination = buildFullPath(documentId, versionId);
    Files.deleteIfExists(destination);
    try {
      Files.deleteIfExists(destination.getParent());
    } catch (DirectoryNotEmptyException ignored) {
      // Only remove the version directory when no other files remain.
    }
  }

  private Path buildFullPath(UUID documentId, UUID versionId) {
    return storageRoot
        .resolve(documentId.toString())
        .resolve(versionId.toString())
        .resolve("content");
  }

  @PostConstruct
  private void validatePath() {
    try {
      Files.createDirectories(storageRoot);
      if (!Files.isReadable(storageRoot)) throw new RuntimeException("Directory is not readable");
      if (!Files.isWritable(storageRoot)) throw new RuntimeException("Directory is not writable");
    } catch (IOException e) {
      throw new IllegalStateException("Failed to initialize document storage: " + storageRoot, e);
    }
  }
}
