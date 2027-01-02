package com.adfontes.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentStorageServiceTest {
  @TempDir Path root;
  private final UUID documentId = UUID.randomUUID();
  private final UUID versionId = UUID.randomUUID();

  private Path contentPath() {
    return root.resolve(documentId.toString()).resolve(versionId.toString()).resolve("content");
  }

  @Test
  void storesLargeStreamWithoutLeavingTemporaryFiles() throws IOException {
    var storage = new DocumentStorageService(root);
    var source = root.resolve("source");
    try (var out = Files.newOutputStream(source)) {
      var block = new byte[8192];
      for (int i = 0; i < 1280; i++) {
        block[0] = (byte) i;
        out.write(block);
      }
    }

    storage.store(documentId, versionId, Files.newInputStream(source));

    assertThat(Files.mismatch(source, contentPath())).isEqualTo(-1);
    assertThat(contentPath().getParent()).isDirectoryNotContaining("glob:*.tmp");
  }

  @Test
  void duplicateVersionPreservesOriginalBytesAndReportsConflict() throws IOException {
    var storage = new DocumentStorageService(root);
    storage.store(documentId, versionId, new ByteArrayInputStream(new byte[] {1}));

    assertThatThrownBy(
            () -> storage.store(documentId, versionId, new ByteArrayInputStream(new byte[] {2})))
        .isInstanceOf(FileAlreadyExistsException.class);
    assertThat(contentPath()).hasBinaryContent(new byte[] {1});
    assertThat(contentPath().getParent()).isDirectoryNotContaining("glob:*.tmp");
  }

  @Test
  void failedUploadPropagatesOriginalErrorAndRemovesPartialFile() {
    var storage = new DocumentStorageService(root);
    var failure = new IOException("Upload interrupted");
    var interrupted =
        new InputStream() {
          private int remaining = 100;

          @Override
          public int read() throws IOException {
            if (remaining-- <= 0) {
              throw failure;
            }
            return 1;
          }
        };

    assertThatThrownBy(() -> storage.store(documentId, versionId, interrupted)).isSameAs(failure);
    assertThat(contentPath().getParent()).isEmptyDirectory();
  }

  @Test
  void loadsRequestedVersionAsAReopenableFileResource() throws IOException {
    var storage = new DocumentStorageService(root);
    var path = contentPath();
    Files.createDirectories(path.getParent());
    byte[] bytes = {0, 1, -1, 42};
    Files.write(path, bytes);

    var resource = storage.load(documentId, versionId);
    assertThat(resource.isFile()).isTrue();
    assertThat(resource.getFile().toPath()).isEqualTo(path);
    assertThat(resource.getContentAsByteArray()).isEqualTo(bytes);
    assertThat(resource.getContentAsByteArray()).isEqualTo(bytes);
  }

  @Test
  void missingVersionDoesNotCreateStorage() {
    var storage = new DocumentStorageService(root);
    assertThatThrownBy(() -> storage.load(documentId, versionId))
        .isInstanceOf(FileNotFoundException.class);
    assertThat(root).isEmptyDirectory();
  }

  @Test
  void rejectsDirectoryInPlaceOfContent() throws IOException {
    var storage = new DocumentStorageService(root);
    Files.createDirectories(contentPath());
    assertThatThrownBy(() -> storage.load(documentId, versionId))
        .isInstanceOf(FileNotFoundException.class);
  }

  @Test
  void repeatedDeletionRemovesOnlyTheRequestedVersion() throws IOException {
    var storage = new DocumentStorageService(root);
    var otherVersion = UUID.randomUUID();
    storage.store(documentId, versionId, new ByteArrayInputStream(new byte[] {1}));
    storage.store(documentId, otherVersion, new ByteArrayInputStream(new byte[] {2}));

    storage.delete(documentId, versionId);
    storage.delete(documentId, versionId);

    assertThat(contentPath().getParent()).doesNotExist();
    assertThat(storage.load(documentId, otherVersion).getContentAsByteArray()).containsExactly(2);
  }

  @Test
  void deletionPreservesOtherFilesInTheVersionDirectory() throws IOException {
    var storage = new DocumentStorageService(root);
    storage.store(documentId, versionId, new ByteArrayInputStream(new byte[] {1}));
    var other = Files.writeString(contentPath().resolveSibling("other"), "keep");

    storage.delete(documentId, versionId);

    assertThat(contentPath()).doesNotExist();
    assertThat(other).hasContent("keep");
  }
}
