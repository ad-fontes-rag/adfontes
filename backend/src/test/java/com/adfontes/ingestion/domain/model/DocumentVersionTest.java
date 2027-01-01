package com.adfontes.ingestion.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DocumentVersionTest {
  private final UUID id = UUID.randomUUID();
  private final UUID document = UUID.randomUUID();
  private final String checksum = "aB".repeat(32);

  @Test
  void preservesMetadataAndNormalizesDigest() {
    var version =
        new DocumentVersion(
            id, document, 1, "report.pdf", "application/pdf", 123, checksum, Instant.EPOCH);
    assertThat(version.id()).isEqualTo(id);
    assertThat(version.documentId()).isEqualTo(document);
    assertThat(version.number()).isOne();
    assertThat(version.originalFilename()).isEqualTo("report.pdf");
    assertThat(version.mediaType()).isEqualTo("application/pdf");
    assertThat(version.sizeBytes()).isEqualTo(123);
    assertThat(version.sha256()).isEqualTo("ab".repeat(32));
    assertThat(version.uploadedAt()).isEqualTo(Instant.EPOCH);
  }

  @Test
  void requiresIdentityAndUploadTime() {
    assertThatNullPointerException()
        .isThrownBy(() ->
            new DocumentVersion(
                null, document, 1, "a.pdf", "application/pdf", 1, checksum, Instant.EPOCH));
    assertThatNullPointerException()
        .isThrownBy(() ->
            new DocumentVersion(
                id, null, 1, "a.pdf", "application/pdf", 1, checksum, Instant.EPOCH));
    assertThatNullPointerException()
        .isThrownBy(() ->
            new DocumentVersion(id, document, 1, "a.pdf", "application/pdf", 1, checksum, null));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -1})
  void rejectsNonPositiveVersionNumbersAndSizes(int invalid) {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new DocumentVersion(
                id, document, invalid, "a.pdf", "application/pdf", 1, checksum, Instant.EPOCH));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new DocumentVersion(
                id, document, 1, "a.pdf", "application/pdf", invalid, checksum, Instant.EPOCH));
  }

  @Test
  void rejectsBlankMetadata() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new DocumentVersion(
                id, document, 1, " ", "application/pdf", 1, checksum, Instant.EPOCH));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> new DocumentVersion(id, document, 1, "a.pdf", "", 1, checksum, Instant.EPOCH));
  }

  @Test
  void requiresExactly64HexCharacters() {
    for (String invalid : new String[] {checksum.substring(1), checksum + "a", "z".repeat(64)}) {
      assertThatIllegalArgumentException()
          .isThrownBy(() ->
              new DocumentVersion(
                  id, document, 1, "a.pdf", "application/pdf", 1, invalid, Instant.EPOCH));
    }
  }
}
