package com.adfontes.service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class DocumentStorageService {
  private final Path storageRoot;

  public DocumentStorageService(@Value("${adfontes.storage.path}") Path storageRoot) {
    this.storageRoot = storageRoot.toAbsolutePath().normalize();
  }

  // M1-05 will implement these filesystem operations.
  public void store(UUID documentId, UUID versionId, InputStream content) throws IOException {}

  public Resource load(UUID documentId, UUID versionId) throws IOException {
    return null;
  }

  public void delete(UUID documentId, UUID versionId) throws IOException {}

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
