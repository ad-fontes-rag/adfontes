package com.adfontes.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import org.springframework.core.io.Resource;

public abstract class DocumentStorageService {
  public abstract void store(UUID documentId, UUID versionId, InputStream content)
      throws IOException;

  public abstract Resource load(UUID documentId, UUID versionId) throws IOException;

  public abstract void delete(UUID documentId, UUID versionId) throws IOException;
}
