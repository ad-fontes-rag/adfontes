package com.adfontes.ingestion.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.adfontes.ingestion.domain.exception.DuplicateDocumentException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DocumentTest {
  private final UUID documentId = UUID.randomUUID();
  private final DocumentVersion first = version(documentId, UUID.randomUUID(), 1, "ab");
  private final Document original = Document.create(first);

  @Test
  void appendingPreservesIdentityAndPreviousHistory() {
    var second = version(documentId, UUID.randomUUID(), 2, "cd");
    var revised = original.withNewVersion(second);

    assertThat(revised.id()).isEqualTo(documentId);
    assertThat(revised.versions()).containsExactly(first, second);
    assertThat(revised.latestVersion()).isEqualTo(second);
    assertThat(original.versions()).containsExactly(first);
    assertThat(original.latestVersion()).isEqualTo(first);
  }

  @Test
  void historyCannotBeModifiedThroughEitherReference() {
    var supplied = new ArrayList<>(List.of(first));
    var restored = new Document(documentId, supplied);
    supplied.clear();
    assertThat(restored.versions()).containsExactly(first);
    assertThatThrownBy(() -> restored.versions().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void requiresAFirstVersion() {
    assertThatIllegalArgumentException().isThrownBy(() -> new Document(documentId, List.of()));
    var second = version(documentId, UUID.randomUUID(), 2, "cd");
    assertThatIllegalArgumentException().isThrownBy(() -> Document.create(second));
  }

  @Test
  void matchingFilenameDoesNotPermitCrossDocumentVersions() {
    var unrelated = version(UUID.randomUUID(), UUID.randomUUID(), 2, "cd");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> original.withNewVersion(unrelated))
        .withMessageContaining("another document");
  }

  @Test
  void rejectsGapsAndReusedVersionIds() {
    var third = version(documentId, UUID.randomUUID(), 3, "ef");
    var reused = version(documentId, first.id(), 2, "cd");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> original.withNewVersion(third))
        .withMessageContaining("Expected version 2");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> original.withNewVersion(reused))
        .withMessageContaining("Version ID");
  }

  @Test
  void rejectsContentFromAnyEarlierVersionRegardlessOfDigestCase() {
    var second = version(documentId, UUID.randomUUID(), 2, "cd");
    var revised = original.withNewVersion(second);
    var duplicate = version(documentId, UUID.randomUUID(), 3, "AB");
    assertThatThrownBy(() -> revised.withNewVersion(duplicate))
        .isInstanceOfSatisfying(
            DuplicateDocumentException.class,
            error -> {
              assertThat(error.documentId()).isEqualTo(documentId);
              assertThat(error.attemptedVersion()).isEqualTo(3);
            });
    assertThat(revised.versions()).containsExactly(first, second);
  }

  private static DocumentVersion version(UUID document, UUID id, int number, String digest) {
    return new DocumentVersion(
        id,
        document,
        number,
        "report.pdf",
        "application/pdf",
        100,
        digest.repeat(32),
        Instant.EPOCH);
  }
}
