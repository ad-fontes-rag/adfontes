package com.adfontes.ingestion.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** An immutable upload. The original filename is display metadata, never a storage path. */
public record DocumentVersion(
    UUID id,
    UUID documentId,
    int number,
    String originalFilename,
    String mediaType,
    long sizeBytes,
    String sha256,
    Instant uploadedAt) {
  private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");

  public DocumentVersion {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(documentId, "documentId");
    Objects.requireNonNull(uploadedAt, "uploadedAt");
    if (number < 1) {
      throw new IllegalArgumentException("Version numbers start at 1");
    }
    if (originalFilename.isBlank() || mediaType.isBlank()) {
      throw new IllegalArgumentException("Filename and media type are required");
    }
    if (sizeBytes <= 0) {
      throw new IllegalArgumentException("An uploaded file must contain at least one byte");
    }
    if (!SHA256.matcher(sha256).matches()) {
      throw new IllegalArgumentException("Expected a SHA-256 digest of 64 hexadecimal characters");
    }
    sha256 = sha256.toLowerCase(Locale.ROOT);
  }
}
