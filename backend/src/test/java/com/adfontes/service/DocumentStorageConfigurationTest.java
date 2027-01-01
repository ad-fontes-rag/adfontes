package com.adfontes.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;

class DocumentStorageConfigurationTest {
  @TempDir Path temp;

  private final ApplicationContextRunner config =
      new ApplicationContextRunner()
          .withInitializer(application ->
              application
                  .getEnvironment()
                  .getPropertySources()
                  .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
          .withInitializer(new ConfigDataApplicationContextInitializer());

  @Test
  void localDefaultsToHomeDirectory() {
    config
        .withPropertyValues("spring.profiles.active=local", "user.home=" + temp)
        .withUserConfiguration(DocumentStorageService.class)
        .run(app -> {
          assertThat(app).hasNotFailed();
          assertThat(temp.resolve(".adfontes/documents")).isDirectory();
        });
  }

  @Test
  void productionDefaultsToDockerVolume() {
    // Resolve the property without initializing storage on the host.
    config
        .withPropertyValues("spring.profiles.active=prod")
        .run(app ->
            assertThat(app.getEnvironment().getRequiredProperty("adfontes.storage.path"))
                .isEqualTo("/var/lib/adfontes/documents"));
  }

  @Test
  void createsNestedStorageAndPreservesContentOnRestart() throws IOException {
    var root = temp.resolve("custom documents/nested");
    var runner = storageAt(root);
    runner.run(app -> {
      assertThat(app).hasNotFailed();
      assertThat(root).isDirectory();
    });
    var file = Files.writeString(root.resolve("content"), "original");
    runner.run(app -> {
      assertThat(app).hasNotFailed();
      assertThat(file).hasContent("original");
    });
  }

  @Test
  void rejectsRegularFileAsStorageRoot() throws IOException {
    var file = Files.writeString(temp.resolve("documents"), "original");
    storageAt(file).run(app -> assertThat(app).hasFailed());
    assertThat(file).hasContent("original");
  }

  @Test
  void reportsCreationFailureWhenParentIsAFile() throws IOException {
    var file = Files.createFile(temp.resolve("parent"));
    var root = file.resolve("documents");
    storageAt(root)
        .run(app -> {
          assertThat(app).hasFailed();
          assertThat(app.getStartupFailure())
              .hasRootCauseInstanceOf(IOException.class)
              .hasStackTraceContaining(root.toString());
        });
  }

  @Test
  void testProfileIsIsolatedFromHostStorage() throws IOException {
    var host = temp.resolve("host");
    var runner =
        config
            .withPropertyValues(
                "spring.profiles.active=test",
                "java.io.tmpdir=" + temp,
                "ADFONTES_DOCUMENT_STORAGE_PATH=" + host)
            .withUserConfiguration(DocumentStorageService.class);
    runner.run(app -> assertThat(app).hasNotFailed());
    runner.run(app -> assertThat(app).hasNotFailed());
    assertThat(host).doesNotExist();
    try (var roots = Files.list(temp)) {
      assertThat(roots.toList())
          .hasSize(2)
          .allSatisfy(root -> assertThat(root.resolve("documents")).isDirectory());
    }
  }

  private ApplicationContextRunner storageAt(Path root) {
    return config
        .withPropertyValues(
            "spring.profiles.active=local", "ADFONTES_DOCUMENT_STORAGE_PATH=" + root)
        .withUserConfiguration(DocumentStorageService.class);
  }
}
