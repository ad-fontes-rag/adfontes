package com.adfontes;

import static org.assertj.core.api.Assertions.assertThat;

import com.adfontes.ingestion.domain.model.Document;
import com.adfontes.ingestion.domain.model.DocumentVersion;
import java.time.Instant;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.DataClassRowMapper;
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
    properties.add("spring.datasource.url", DB::getJdbcUrl);
    properties.add("spring.datasource.password", () -> APP);
    properties.add("spring.flyway.password", () -> MIGRATION);
  }

  @AfterAll
  static void stop() {
    DB.stop();
  }

  @Test
  void postgresPreservesVersionIdentityAndMetadata(@Autowired JdbcTemplate jdbc) {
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
    // Exercise PostgreSQL type conversions without provisioning business tables.
    var restored =
        jdbc.queryForObject(
            """
            select ?::uuid as id, ?::uuid as document_id, ?::integer as number,
                   ?::text as original_filename, ?::text as media_type, ?::bigint as size_bytes,
                   ?::text as sha256, ?::timestamptz as uploaded_at
            """,
            DataClassRowMapper.newInstance(DocumentVersion.class),
            version.id(),
            version.documentId(),
            version.number(),
            version.originalFilename(),
            version.mediaType(),
            version.sizeBytes(),
            version.sha256(),
            version.uploadedAt().toString());
    assertThat(Document.create(restored)).isEqualTo(Document.create(version));
  }

  @Test
  void flywayAppliesTestMigrationOnceAtStartup(@Autowired Flyway flyway) {
    assertThat(flyway.info().applied())
        .extracting(migration -> migration.getScript())
        .contains("R__verify_migration_role.sql");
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
