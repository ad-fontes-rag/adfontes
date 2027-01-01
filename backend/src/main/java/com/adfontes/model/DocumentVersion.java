package com.adfontes.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** An immutable upload. The original filename is display metadata, never a storage path. */
@Entity
@Table(name = "document_versions")
public class DocumentVersion {
  private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");

  @Id private UUID id;

  @Column(name = "document_id", nullable = false, updatable = false)
  private UUID documentId;

  @Column(name = "version_number", nullable = false, updatable = false)
  private int number;

  @Column(name = "original_filename", nullable = false, updatable = false)
  private String originalFilename;

  @Column(name = "media_type", nullable = false, updatable = false)
  private String mediaType;

  @Column(name = "size_bytes", nullable = false, updatable = false)
  private long sizeBytes;

  @Column(name = "sha256", nullable = false, updatable = false)
  private String sha256;

  @Column(name = "uploaded_at", nullable = false, updatable = false)
  private Instant uploadedAt;

  protected DocumentVersion() {}

  public DocumentVersion(
      UUID id,
      UUID documentId,
      int number,
      String originalFilename,
      String mediaType,
      long sizeBytes,
      String sha256,
      Instant uploadedAt) {
    this.id = Objects.requireNonNull(id, "id");
    this.documentId = Objects.requireNonNull(documentId, "documentId");
    this.uploadedAt = Objects.requireNonNull(uploadedAt, "uploadedAt");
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
    this.number = number;
    this.originalFilename = originalFilename;
    this.mediaType = mediaType;
    this.sizeBytes = sizeBytes;
    this.sha256 = sha256.toLowerCase(Locale.ROOT);
  }

  public UUID id() {
    return id;
  }

  public UUID documentId() {
    return documentId;
  }

  public int number() {
    return number;
  }

  public String originalFilename() {
    return originalFilename;
  }

  public String mediaType() {
    return mediaType;
  }

  public long sizeBytes() {
    return sizeBytes;
  }

  public String sha256() {
    return sha256;
  }

  public Instant uploadedAt() {
    return uploadedAt;
  }
}
