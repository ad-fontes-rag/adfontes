package com.adfontes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.adfontes.model.Document;
import com.adfontes.model.DocumentVersion;
import com.adfontes.repository.DocumentRepository;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@ActiveProfiles("test")
class InfrastructureTest {
  @TempDir static Path storage;
  static final String APP = UUID.randomUUID().toString();
  static final String MIGRATION = UUID.randomUUID().toString();
  static final PostgreSQLContainer DB =
      new PostgreSQLContainer(
          DockerImageName.parse(
                  "pgvector/pgvector:1.0.0-pg19@sha256:982950097fbc56a7e66f3e2a064d767c7421bd58cf879d9ea1e4be403e2bb837")
              .asCompatibleSubstituteFor("postgres"));

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry properties) {
    DB.withDatabaseName("adfontes")
        .withPassword(UUID.randomUUID().toString())
        .withEnv("ADFONTES_DB_PASSWORD", APP)
        .withEnv("ADFONTES_MIGRATION_PASSWORD", MIGRATION)
        .withCopyFileToContainer(
            MountableFile.forHostPath("../infra/postgres/init/01-roles.sql"),
            "/docker-entrypoint-initdb.d/01-roles.sql")
        .start();
    properties.add("adfontes.storage.path", () -> storage.resolve("documents").toString());
    properties.add("spring.datasource.url", DB::getJdbcUrl);
    properties.add("spring.datasource.password", () -> APP);
    properties.add("spring.flyway.password", () -> MIGRATION);
  }

  @AfterAll
  static void stop() {
    DB.stop();
  }

  @Test
  void postgresPreservesVersionIdentityAndMetadata(@Autowired DocumentRepository documents) {
    var version =
        new DocumentVersion(
            UUID.randomUUID(),
            UUID.randomUUID(),
            1,
            "źródło.pdf",
            "application/pdf",
            3_000_000_000L,
            "ab".repeat(32),
            Instant.parse("2026-12-31T12:15:30.123456Z"));
    documents.saveAndFlush(Document.create(version));

    var restored = documents.findById(version.documentId()).orElseThrow();
    assertThat(restored.id()).isEqualTo(version.documentId());
    assertThat(restored.latestVersion()).usingRecursiveComparison().isEqualTo(version);

    var second =
        new DocumentVersion(
            UUID.randomUUID(),
            version.documentId(),
            2,
            "updated.pdf",
            "application/pdf",
            100,
            "cd".repeat(32),
            Instant.parse("2027-01-01T12:15:30Z"));
    documents.saveAndFlush(restored.withNewVersion(second));

    var revised = documents.findById(version.documentId()).orElseThrow();
    assertThat(revised.versions())
        .usingRecursiveFieldByFieldElementComparator()
        .containsExactly(version, second);
    assertThat(revised.latestVersion().id()).isEqualTo(second.id());
    assertThat(documents.findAll())
        .filteredOn(document -> document.id().equals(version.documentId()))
        .singleElement()
        .satisfies(document -> assertThat(document.latestVersion().id()).isEqualTo(second.id()));
    assertThat(documents.findById(UUID.randomUUID())).isEmpty();
  }

  private static void insertVersion(JdbcTemplate jdbc, UUID documentId, int number, String digest) {
    jdbc.update(
        """
        insert into document_versions
          (id, document_id, version_number, original_filename, media_type, size_bytes, sha256)
        values (?, ?, ?, 'file.pdf', 'application/pdf', 1, ?)
        """,
        UUID.randomUUID(),
        documentId,
        number,
        digest);
  }

  @Test
  void versionsAreConsecutiveAndUniqueWithinEachDocument(@Autowired JdbcTemplate jdbc) {
    var first = UUID.randomUUID();
    var second = UUID.randomUUID();
    var a = "a".repeat(64);
    var b = "b".repeat(64);
    assertThatThrownBy(() -> insertVersion(jdbc, first, 1, a))
        .isInstanceOf(DataIntegrityViolationException.class);
    jdbc.update("insert into documents (id) values (?), (?)", first, second);
    assertThatThrownBy(() -> insertVersion(jdbc, first, 0, a))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertVersion(jdbc, first, 2, a))
        .isInstanceOf(DataIntegrityViolationException.class);
    insertVersion(jdbc, first, 1, a);
    insertVersion(jdbc, second, 1, a);
    assertThatThrownBy(() -> insertVersion(jdbc, first, 1, b))
        .isInstanceOf(DuplicateKeyException.class);
    assertThatThrownBy(() -> insertVersion(jdbc, first, 2, a))
        .isInstanceOf(DuplicateKeyException.class);
    insertVersion(jdbc, first, 2, b);
    assertThatThrownBy(() -> insertVersion(jdbc, second, 3, b))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void rejectsInvalidVersionMetadata(@Autowired JdbcTemplate jdbc) {
    var id = UUID.randomUUID();
    jdbc.update("insert into documents (id) values (?)", id);
    var digest = "a".repeat(64);
    assertThatThrownBy(() -> insertVersion(jdbc, id, 1, "bad"))
        .isInstanceOf(DataIntegrityViolationException.class);
    String sql =
        """
        insert into document_versions
          (id, document_id, version_number, original_filename, media_type, size_bytes, sha256)
        values (?, ?, 1, ?, ?, ?, ?)
        """;
    assertThatThrownBy(
            () -> jdbc.update(sql, UUID.randomUUID(), id, "file", "text/plain", 0, digest))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update(sql, UUID.randomUUID(), id, "  ", "text/plain", 1, digest))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> jdbc.update(sql, UUID.randomUUID(), id, "file", null, 1, digest))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void flywayAppliesMigrationsOnceAtStartup(@Autowired Flyway flyway) {
    assertThat(flyway.info().applied())
        .extracting(migration -> migration.getScript())
        .contains("V1__create_documents.sql", "R__verify_migration_role.sql");
    flyway.validate();
    assertThat(flyway.migrate().migrationsExecuted).isZero();
  }

  @Test
  void databasePermissions(@Autowired JdbcTemplate jdbc) {
    assertThat(jdbc.queryForObject("select current_user", String.class)).isEqualTo("adfontes_app");
    assertThat(
            jdbc.queryForObject(
                """
                select not rolsuper and not rolcreatedb and not rolcreaterole
                  and not has_schema_privilege('public','create')
                  and not has_database_privilege(current_database(),'create,temp')
                  and not has_table_privilege('public.documents','update,delete,truncate')
                  and not has_table_privilege('public.document_versions','update,delete,truncate')
                  and not has_table_privilege('public.flyway_schema_history',
                    'select,insert,update,delete,truncate,references,trigger')
                from pg_roles where rolname=current_user
                """,
                Boolean.class))
        .isTrue();
    assertThat(
            jdbc.queryForObject(
                "select extversion from pg_extension where extname='vector'", String.class))
        .isEqualTo("1.0.0");
    assertThat(
            jdbc.queryForList(
                "select tableowner from pg_tables where schemaname='public' and tablename='flyway_schema_history'",
                String.class))
        .containsExactly("adfontes_migration");
  }
}
