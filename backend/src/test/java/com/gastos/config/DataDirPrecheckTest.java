package com.gastos.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.gastos.support.TestFiles;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataDirPrecheckTest {

    @TempDir
    Path tempDir;

    @Test
    void acceptsEmptyFolderWithoutCreatingAnything() throws IOException {
        assertThatCode(() -> DataDirPrecheck.check(tempDir)).doesNotThrowAnyException();

        assertThat(TestFiles.list(tempDir)).isEmpty();
    }

    @Test
    void rejectsMissingFolder() {
        Path missing = tempDir.resolve("nao-existe");

        StartupFailure failure = failureOf(missing);

        assertThat(failure.code()).isEqualTo(StartupFailure.Code.DATA_DIR_NOT_FOUND);
        assertThat(failure.exitCode()).isEqualTo(10);
        assertThat(missing).doesNotExist();
    }

    @Test
    void rejectsFileInPlaceOfFolder() throws IOException {
        Path file = Files.createFile(tempDir.resolve("arquivo"));

        assertThat(failureOf(file).exitCode()).isEqualTo(10);
    }

    @Test
    void rejectsFolderWithoutWritePermission() throws IOException {
        Path readOnly = Files.createDirectory(tempDir.resolve("somente-leitura"));
        assumeTrue(readOnly.toFile().setWritable(false) && !Files.isWritable(readOnly));
        try {
            StartupFailure failure = failureOf(readOnly);

            assertThat(failure.code()).isEqualTo(StartupFailure.Code.DATA_DIR_NOT_WRITABLE);
            assertThat(failure.exitCode()).isEqualTo(11);
            assertThat(TestFiles.list(readOnly)).isEmpty();
        } finally {
            readOnly.toFile().setWritable(true);
        }
    }

    @Test
    void rejectsReadOnlyDatabaseFile() throws Exception {
        Path database = healthyDatabase();
        assumeTrue(database.toFile().setWritable(false) && !Files.isWritable(database));

        assertThat(failureOf(tempDir).exitCode()).isEqualTo(11);
    }

    @Test
    void acceptsHealthyDatabaseWithoutChangingIt() throws Exception {
        Path database = healthyDatabase();
        String before = TestFiles.hash(database);

        DataDirPrecheck.check(tempDir);

        assertThat(TestFiles.hash(database)).isEqualTo(before);
    }

    @Test
    void rejectsDatabaseWithDamagedHeader() throws Exception {
        assertCorrupted(healthyDatabase(), 0);
    }

    @Test
    void rejectsDatabaseWithDamagedPage() throws Exception {
        assertCorrupted(healthyDatabase(), 4096);
    }

    @Test
    void keepsWalLeftByACrash() throws Exception {
        Path crashed = Files.createDirectory(tempDir.resolve("queda"));
        Path database = healthyDatabase();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO t (v) VALUES ('ainda só no wal')");
            Files.copy(database, crashed.resolve("gastos.db"));
            Files.copy(Path.of(database + "-wal"), crashed.resolve("gastos.db-wal"));
        }

        DataDirPrecheck.check(crashed);

        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + crashed.resolve("gastos.db"));
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM t")) {
            assertThat(rows.getInt(1)).isEqualTo(2001);
        }
    }

    @Test
    void lockedDatabaseIsNotReportedAsCorrupted() throws Exception {
        Path database = tempDir.resolve("gastos.db");
        TestFiles.execute(database, "CREATE TABLE t (id INTEGER PRIMARY KEY)");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             Statement statement = connection.createStatement()) {
            statement.execute("BEGIN EXCLUSIVE");

            assertThat(failureOf(tempDir).code()).isEqualTo(StartupFailure.Code.UNKNOWN);
        }
    }

    private void assertCorrupted(Path database, long position) throws IOException {
        overwrite(database, position);
        String before = TestFiles.hash(database);

        StartupFailure failure = failureOf(tempDir);

        assertThat(failure.code()).isEqualTo(StartupFailure.Code.DATABASE_CORRUPTED);
        assertThat(failure.exitCode()).isEqualTo(12);
        assertThat(TestFiles.hash(database)).isEqualTo(before);
        assertThat(TestFiles.list(tempDir)).containsExactly("gastos.db");
    }

    private Path healthyDatabase() throws Exception {
        Path database = tempDir.resolve("gastos.db");
        TestFiles.execute(database, "PRAGMA journal_mode=WAL", "CREATE TABLE t (id INTEGER PRIMARY KEY, v TEXT)",
                "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 2000)"
                        + " INSERT INTO t SELECT i, 'linha ' || i FROM n");
        return database;
    }

    private static void overwrite(Path file, long position) throws IOException {
        byte[] garbage = new byte[512];
        java.util.Arrays.fill(garbage, (byte) 0x5A);
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.write(ByteBuffer.wrap(garbage), position);
        }
    }

    private static StartupFailure failureOf(Path dataDir) {
        return catchThrowableOfType(StartupFailure.class, () -> DataDirPrecheck.check(dataDir));
    }
}
