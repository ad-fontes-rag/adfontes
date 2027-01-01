package com.adfontes.ingestion.domain.model;

import com.adfontes.ingestion.domain.exception.DuplicateDocumentException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A document and its complete version history, ordered from first upload to latest. */
public record Document(UUID id, List<DocumentVersion> versions) {
  public Document {
    Objects.requireNonNull(id, "id");
    versions = List.copyOf(versions);
    if (versions.isEmpty()) {
      throw new IllegalArgumentException("A document requires a first version");
    }

    var versionIds = new HashSet<UUID>();
    var checksums = new HashSet<String>();
    int expectedNumber = 1;
    for (var version : versions) {
      if (!id.equals(version.documentId())) {
        throw new IllegalArgumentException("Version belongs to another document");
      }
      if (version.number() != expectedNumber) {
        throw new IllegalArgumentException("Expected version " + expectedNumber);
      }
      if (!versionIds.add(version.id())) {
        throw new IllegalArgumentException("Version ID already exists");
      }
      if (!checksums.add(version.sha256())) {
        throw new DuplicateDocumentException(id, version.number());
      }
      expectedNumber++;
    }
  }

  public static Document create(DocumentVersion firstVersion) {
    return new Document(firstVersion.documentId(), List.of(firstVersion));
  }

  public DocumentVersion latestVersion() {
    return versions.getLast();
  }

  public Document withNewVersion(DocumentVersion version) {
    var history = new ArrayList<>(versions);
    history.add(version);
    return new Document(id, history);
  }
}
