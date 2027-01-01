package com.adfontes.model;

import com.adfontes.exception.DuplicateDocumentException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A document and its complete version history, ordered from first upload to latest. */
@Entity
@Table(name = "documents")
public class Document {
  @Id private UUID id;

  // DocumentVersion writes the foreign key when inserted. Never rewrite existing versions.
  @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
  @JoinColumn(name = "document_id", insertable = false, updatable = false)
  @OrderBy("number ASC")
  private List<DocumentVersion> versions;

  protected Document() {}

  public Document(UUID id, List<DocumentVersion> versions) {
    this.id = Objects.requireNonNull(id, "id");
    this.versions = new ArrayList<>(versions);
    if (versions.isEmpty()) {
      throw new IllegalArgumentException("A document requires a first version");
    }

    var versionIds = new HashSet<UUID>();
    var checksums = new HashSet<String>();
    int expectedNumber = 1;
    for (var version : this.versions) {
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

  public UUID id() {
    return id;
  }

  public List<DocumentVersion> versions() {
    return List.copyOf(versions);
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
