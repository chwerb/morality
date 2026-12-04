package com.morality.backend.experience;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.DriverManager;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs on H2 by default, or a dedicated PostgreSQL database via alignment.migration.* system properties. */
class ExperienceMigrationTest {
    @Test
    void additiveMigrationPreservesLegacyRecordsAndIsRepeatable() throws Exception {
        String url = System.getProperty("alignment.migration.url", "jdbc:h2:mem:migration;MODE=PostgreSQL");
        String username = System.getProperty("alignment.migration.username", "sa");
        String password = System.getProperty("alignment.migration.password", "");
        String schema = "alignment_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = DriverManager.getConnection(url, username, password);
             var sql = connection.createStatement()) {
            sql.execute("CREATE SCHEMA \"" + schema + "\"");
            connection.setSchema(schema);
            try {
                sql.execute("CREATE TABLE experiences (id UUID PRIMARY KEY, title varchar(160), description varchar(10000), owner_id UUID, created_at timestamp, updated_at timestamp)");
                sql.execute("CREATE TABLE chapters (id UUID PRIMARY KEY, experience_id UUID REFERENCES experiences(id), chapter_position integer)");
                sql.execute("CREATE TABLE characters (id UUID PRIMARY KEY, experience_id UUID REFERENCES experiences(id), name varchar(120), description varchar(10000))");
                String id = UUID.randomUUID().toString();
                String owner = UUID.randomUUID().toString();
                sql.execute("INSERT INTO experiences VALUES ('" + id + "', 'Legacy title', 'Legacy description', '" + owner + "', '2025-01-01 12:00:00', '2025-02-01 12:00:00')");
                sql.execute("INSERT INTO chapters VALUES ('" + UUID.randomUUID() + "','" + id + "',7)");
                sql.execute("INSERT INTO characters VALUES ('" + UUID.randomUUID() + "','" + id + "','Mira','Legacy biography')");
                var migration = new ClassPathResource("db/migration/manual/V002__align_experience_metadata.sql");
                ScriptUtils.executeSqlScript(connection, migration);
                ScriptUtils.executeSqlScript(connection, migration);
                try (var rows = sql.executeQuery("SELECT * FROM experiences")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString("id")).isEqualTo(id);
                    assertThat(rows.getString("owner_id")).isEqualTo(owner);
                    assertThat(rows.getString("title")).isEqualTo("Legacy title");
                    assertThat(rows.getString("description")).isEqualTo("Legacy description");
                    assertThat(rows.getTimestamp("created_at").toString()).isEqualTo("2025-01-01 12:00:00.0");
                    assertThat(rows.getTimestamp("updated_at").toString()).isEqualTo("2025-02-01 12:00:00.0");
                    assertThat(rows.getString("status")).isEqualTo("DRAFT");
                    assertThat(rows.getString("summary")).isNull();
                    assertThat(rows.getString("theme")).isNull();
                    assertThat(rows.getObject("estimated_minutes")).isNull();
                    assertThat(rows.next()).isFalse();
                }
                try (var rows = sql.executeQuery("SELECT * FROM characters")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString("name")).isEqualTo("Mira");
                    assertThat(rows.getString("description")).isEqualTo("Legacy biography");
                    assertThat(rows.getString("experience_id")).isEqualTo(id);
                    assertThat(rows.getString("role")).isEqualTo("SUPPORTING");
                    assertThat(rows.next()).isFalse();
                }
                try (var rows = sql.executeQuery("SELECT chapter_position FROM chapters")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getInt(1)).isEqualTo(7);
                }
                // A rerun must not overwrite subsequently authored metadata or imported lifecycle/role.
                sql.execute("UPDATE experiences SET summary='An authored summary',theme='Identity',estimated_minutes=30,status='PUBLISHED'");
                sql.execute("UPDATE characters SET role='PROTAGONIST'");
                ScriptUtils.executeSqlScript(connection, migration);
                try (var rows = sql.executeQuery("SELECT summary,theme,estimated_minutes,status FROM experiences")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString(1)).isEqualTo("An authored summary");
                    assertThat(rows.getString(2)).isEqualTo("Identity");
                    assertThat(rows.getInt(3)).isEqualTo(30);
                    assertThat(rows.getString(4)).isEqualTo("PUBLISHED");
                }
                try (var rows = sql.executeQuery("SELECT role FROM characters")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString(1)).isEqualTo("PROTAGONIST");
                }
            } finally {
                sql.execute("DROP SCHEMA \"" + schema + "\" CASCADE");
            }
        }
    }
}
