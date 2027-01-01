package com.adfontes.ingestion.domain.exception;

import java.util.UUID;

public final class DuplicateDocumentException extends IllegalArgumentException {
  private final UUID documentId;
  private final int attemptedVersion;

  public DuplicateDocumentException(UUID documentId, int attemptedVersion) {
    super("This document already contains the uploaded content");
    this.documentId = documentId;
    this.attemptedVersion = attemptedVersion;
  }

  public UUID documentId() {
    return documentId;
  }

  public int attemptedVersion() {
    return attemptedVersion;
  }
}
