package com.gastos.config;

import com.gastos.config.StartupFailure.Code;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteErrorCode;

/** Checagens feitas antes do Spring, sem alterar nada na pasta (research.md R-11). */
public final class DataDirPrecheck {

    static final String DATABASE_FILE = "gastos.db";

    private DataDirPrecheck() {
    }

    public static void check(Path dataDir) {
        if (!Files.isDirectory(dataDir)) {
            throw new StartupFailure(Code.DATA_DIR_NOT_FOUND, dataDir);
        }
        if (!isAccessible(dataDir) || !Files.isExecutable(dataDir)) {
            throw new StartupFailure(Code.DATA_DIR_NOT_WRITABLE, dataDir);
        }
        Path database = dataDir.resolve(DATABASE_FILE);
        if (Files.exists(database)) {
            if (!isAccessible(database)) {
                throw new StartupFailure(Code.DATA_DIR_NOT_WRITABLE, database);
            }
            checkIntegrity(database);
        }
    }

    private static boolean isAccessible(Path path) {
        return Files.isReadable(path) && Files.isWritable(path);
    }

    private static void checkIntegrity(Path database) {
        Path wal = Path.of(database + "-wal");
        Path shm = Path.of(database + "-shm");
        boolean hadWal = Files.exists(wal);
        boolean hadShm = Files.exists(shm);
        try {
            if (!isIntact(database)) {
                throw new StartupFailure(Code.DATABASE_CORRUPTED, database);
            }
        } catch (SQLException e) {
            throw isCorruption(e) ? new StartupFailure(Code.DATABASE_CORRUPTED, database, e)
                    : new StartupFailure(Code.UNKNOWN, database, e).with("detail", e.getMessage());
        } finally {
            // Abrir um banco WAL em modo leitura pode deixar arquivos auxiliares que não existiam.
            deleteIfCreated(shm, hadShm);
            deleteIfCreated(wal, hadWal);
        }
    }

    private static boolean isIntact(Path database) throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.setReadOnly(true);
        config.setBusyTimeout(DataSourceConfig.BUSY_TIMEOUT_MS);
        try (Connection connection = config.createConnection(SqliteUrl.of(database));
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA integrity_check")) {
            return result.next() && "ok".equalsIgnoreCase(result.getString(1));
        }
    }

    private static boolean isCorruption(SQLException e) {
        int primaryCode = e.getErrorCode() & 0xFF;
        return primaryCode == SQLiteErrorCode.SQLITE_CORRUPT.code || primaryCode == SQLiteErrorCode.SQLITE_NOTADB.code;
    }

    private static void deleteIfCreated(Path file, boolean existedBefore) {
        if (!existedBefore) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                // Arquivo auxiliar vazio: o SQLite o recria ou reaproveita na próxima abertura.
                file.toFile().deleteOnExit();
            }
        }
    }
}
