package com.gastos.config;

import com.gastos.config.StartupFailure.Code;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.stereotype.Component;

/** Copia o banco existente antes de migrar; sem cópia, não há migração (research.md R-11). */
@Component
public class BackupBeforeMigrationStrategy implements FlywayMigrationStrategy {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final AppProperties properties;
    private final Clock clock;

    public BackupBeforeMigrationStrategy(AppProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void migrate(Flyway flyway) {
        Path backup = null;
        try {
            refuseNewerDatabase(flyway);
            if (flyway.info().pending().length > 0) {
                backup = backupIfHasData(flyway);
            }
            flyway.migrate();
        } catch (FlywayException e) {
            StartupFailure failure = new StartupFailure(Code.MIGRATION_FAILED, properties.databaseFile(), e);
            throw backup == null ? failure : failure.with("backup", backup.toString());
        }
    }

    /** Por padrão o Flyway ignora migrações que não conhece, e uma versão antiga do app usaria o banco. */
    private void refuseNewerDatabase(Flyway flyway) {
        for (MigrationInfo migration : flyway.info().applied()) {
            if (migration.getState() == MigrationState.FUTURE_SUCCESS
                    || migration.getState() == MigrationState.FUTURE_FAILED) {
                throw new StartupFailure(Code.DATABASE_NEWER_THAN_APP, properties.databaseFile());
            }
        }
    }

    private Path backupIfHasData(Flyway flyway) {
        DataSource dataSource = flyway.getConfiguration().getDataSource();
        MigrationInfo current = flyway.info().current();
        String version = current == null ? "0" : current.getVersion().getVersion();
        Path target = properties.backupsDir()
                .resolve("gastos-" + LocalDateTime.now(clock).format(TIMESTAMP) + "-v" + version + ".db");
        boolean started = false;
        try (Connection connection = dataSource.getConnection()) {
            if (isEmpty(connection)) {
                return null;
            }
            Files.createDirectories(target.getParent());
            if (Files.exists(target)) {
                throw new IOException("Já existe uma cópia com este nome");
            }
            started = true;
            try (PreparedStatement vacuum = connection.prepareStatement("VACUUM INTO ?")) {
                vacuum.setString(1, target.toString());
                vacuum.execute();
            }
            return target;
        } catch (SQLException | IOException e) {
            if (started) {
                deletePartial(target, e);
            }
            throw new StartupFailure(Code.BACKUP_FAILED, target, e);
        }
    }

    private static boolean isEmpty(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT NOT EXISTS (SELECT 1 FROM sqlite_master)")) {
            return result.next() && result.getBoolean(1);
        }
    }

    private static void deletePartial(Path target, Exception original) {
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            original.addSuppressed(e);
        }
    }
}
