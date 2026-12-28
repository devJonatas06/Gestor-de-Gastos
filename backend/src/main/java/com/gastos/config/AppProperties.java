package com.gastos.config;

import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Configuração do app. {@code dataDir} é a pasta escolhida pelo usuário no primeiro uso. */
@Validated
@ConfigurationProperties("app")
public record AppProperties(@NotNull Path dataDir) {

    public Path databaseFile() {
        return dataDir.resolve(DataDirPrecheck.DATABASE_FILE);
    }

    public Path backupsDir() {
        return dataDir.resolve("backups");
    }
}
