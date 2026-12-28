package com.gastos.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.gastos.GastosApplication;
import com.gastos.support.TestFiles;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ConfigurableApplicationContext;

class BackupBeforeMigrationIT {

    @TempDir
    Path dataDir;

    @Test
    void newDatabaseIsCreatedWithoutBackup() throws Exception {
        startAndStop();

        assertThat(dataDir.resolve("gastos.db")).exists();
        assertThat(dataDir.resolve("attachments")).isDirectory();
        assertThat(backups()).isEmpty();
        assertThat(count(dataDir.resolve("gastos.db"), "category")).isEqualTo(11);
    }

    @Test
    void backsUpExistingDatabaseBeforePendingMigration() throws Exception {
        migrateOnlyToV1();

        startAndStop();

        assertThat(backups()).singleElement().asString().matches("gastos-\\d{8}-\\d{6}-v1\\.db");
        assertThat(count(backupFile(), "category")).isZero();
        assertThat(count(dataDir.resolve("gastos.db"), "category")).isEqualTo(11);
    }

    @Test
    void acceptsFolderWithSpecialCharacters() throws Exception {
        dataDir = Files.createDirectories(
                dataDir.resolve("Área 100%").resolve("gastos? #1"));

        startAndStop();
        startAndStop();

        assertThat(TestFiles.list(dataDir)).containsExactly("attachments", "backups", "gastos.db");
    }

    @Test
    void doesNotBackUpWhenNothingIsPending() throws Exception {
        startAndStop();
        startAndStop();

        assertThat(backups()).isEmpty();
    }

    @Test
    void brokenMigrationLeavesDatabaseUntouched() throws Exception {
        startAndStop();
        String before = TestFiles.hash(dataDir.resolve("gastos.db"));

        Result result = runWithBrokenMigration();

        assertThat(result.exitCode()).isEqualTo(14);
        assertThat(result.error()).contains("GASTOS_ERROR {\"code\":\"MIGRATION_FAILED\"").contains("-v2.db");
        assertThat(TestFiles.hash(dataDir.resolve("gastos.db"))).isEqualTo(before);
        assertThat(count(backupFile(), "category")).isEqualTo(11);
    }

    @Test
    void severalPendingMigrationsAreAllOrNothing() throws Exception {
        migrateOnlyToV1();
        String before = TestFiles.hash(dataDir.resolve("gastos.db"));

        Result result = runWithBrokenMigration();

        assertThat(result.exitCode()).isEqualTo(14);
        assertThat(TestFiles.hash(dataDir.resolve("gastos.db"))).isEqualTo(before);
        assertThat(count(dataDir.resolve("gastos.db"), "category")).isZero();
    }

    @Test
    void failedBackupCancelsMigration() throws Exception {
        migrateOnlyToV1();
        String before = TestFiles.hash(dataDir.resolve("gastos.db"));
        Path backups = Files.createDirectory(dataDir.resolve("backups"));
        assumeTrue(backups.toFile().setWritable(false) && !Files.isWritable(backups));

        Result result = run();
        backups.toFile().setWritable(true);

        assertThat(result.exitCode()).isEqualTo(13);
        assertThat(backups()).isEmpty();
        assertThat(result.error()).contains("\"code\":\"BACKUP_FAILED\"");
        assertThat(TestFiles.hash(dataDir.resolve("gastos.db"))).isEqualTo(before);
    }

    @Test
    void existingBackupIsNeverOverwritten() throws Exception {
        migrateOnlyToV1();
        Path existing = Files.createDirectory(dataDir.resolve("backups")).resolve("gastos-20261228-120000-v1.db");
        Files.writeString(existing, "cópia anterior");
        Clock noon = Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneOffset.UTC);
        Flyway flyway = Flyway.configure()
                .dataSource("jdbc:sqlite:" + dataDir.resolve("gastos.db"), null, null).load();

        assertThatThrownBy(() -> new BackupBeforeMigrationStrategy(new AppProperties(dataDir), noon).migrate(flyway))
                .isInstanceOfSatisfying(StartupFailure.class, failure -> assertThat(failure.exitCode()).isEqualTo(13));
        assertThat(existing).hasContent("cópia anterior");
    }

    @Test
    void databaseFromNewerAppIsRefusedUntouched() throws Exception {
        startAndStop();
        Path database = dataDir.resolve("gastos.db");
        TestFiles.execute(database, "INSERT INTO flyway_schema_history SELECT 100, '100', 'futura', type,"
                + " 'V100__futura.sql', checksum, installed_by, installed_on, 1, 1"
                + " FROM flyway_schema_history WHERE version = '2'");
        String before = TestFiles.hash(database);

        Result result = run();

        assertThat(result.exitCode()).isEqualTo(15);
        assertThat(result.error()).contains("\"code\":\"DATABASE_NEWER_THAN_APP\"");
        assertThat(TestFiles.hash(database)).isEqualTo(before);
        assertThat(backups()).isEmpty();
    }

    @Test
    void databaseFromAnotherAppIsNotChanged() throws Exception {
        Path database = dataDir.resolve("gastos.db");
        TestFiles.execute(database, "PRAGMA journal_mode=WAL", "CREATE TABLE category (outra_coisa TEXT)");
        String before = TestFiles.hash(database);

        assertThat(run().exitCode()).isEqualTo(14);
        assertThat(TestFiles.hash(database)).isEqualTo(before);
    }

    @Test
    void dataDirIsRequired() {
        for (String[] args : new String[][] {{}, {"--app.data-dir="}}) {
            ByteArrayOutputStream err = new ByteArrayOutputStream();

            assertThat(GastosApplication.run(args, printStream(err))).isEqualTo(10);
            assertThat(err.toString(StandardCharsets.UTF_8).strip())
                    .isEqualTo("GASTOS_ERROR {\"code\":\"DATA_DIR_NOT_FOUND\"}");
        }
    }

    @Test
    void missingFolderIsReportedBeforeSpringStarts() {
        Path missing = dataDir.resolve("nao-existe");
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int exitCode = GastosApplication.run(new String[] {"--app.data-dir=" + missing}, printStream(err));

        assertThat(exitCode).isEqualTo(10);
        assertThat(err.toString(StandardCharsets.UTF_8)).startsWith("GASTOS_ERROR {\"code\":\"DATA_DIR_NOT_FOUND\"");
        assertThat(missing).doesNotExist();
    }

    @Test
    void otherStartupErrorsBecomeUnknown() {
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int exitCode = GastosApplication.run(new String[] {"--app.data-dir=" + dataDir,
            "--GASTOS_SESSION_TOKEN="}, printStream(err));

        assertThat(exitCode).isEqualTo(1);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("\"code\":\"UNKNOWN\"");
    }

    private void startAndStop() {
        try (ConfigurableApplicationContext context = GastosApplication.start(args())) {
            assertThat(context.isActive()).isTrue();
        }
    }

    private Result runWithBrokenMigration() {
        return run("--spring.flyway.locations=classpath:db/migration,classpath:db/broken");
    }

    private Result run(String... extra) {
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int exitCode = GastosApplication.run(args(extra), printStream(err));
        return new Result(exitCode, err.toString(StandardCharsets.UTF_8));
    }

    private String[] args(String... extra) {
        String[] args = java.util.Arrays.copyOf(extra, extra.length + 2);
        args[extra.length] = "--app.data-dir=" + dataDir;
        args[extra.length + 1] = "--GASTOS_SESSION_TOKEN=teste";
        return args;
    }

    private void migrateOnlyToV1() {
        Flyway.configure().dataSource("jdbc:sqlite:" + dataDir.resolve("gastos.db"), null, null)
                .initSql("PRAGMA journal_mode=WAL").target("1").load().migrate();
    }

    private java.util.List<String> backups() throws IOException {
        Path dir = dataDir.resolve("backups");
        return Files.isDirectory(dir) ? TestFiles.list(dir) : java.util.List.of();
    }

    private Path backupFile() throws IOException {
        return dataDir.resolve("backups").resolve(backups().getFirst());
    }

    private static int count(Path database, String table) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rows.next();
            return rows.getInt(1);
        }
    }

    private static PrintStream printStream(ByteArrayOutputStream out) {
        return new PrintStream(out, true, StandardCharsets.UTF_8);
    }

    private record Result(int exitCode, String error) {
    }
}
