package com.gastos.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/** SQLite com uma conexão só: há um escritor por vez, e isso elimina SQLITE_BUSY (research.md R-02). */
@Configuration
public class DataSourceConfig {

    static final int BUSY_TIMEOUT_MS = 5000;

    @Bean
    HikariDataSource dataSource(AppProperties properties) {
        SQLiteConfig sqlite = new SQLiteConfig();
        sqlite.enforceForeignKeys(true);
        sqlite.setJournalMode(SQLiteConfig.JournalMode.WAL);
        sqlite.setBusyTimeout(BUSY_TIMEOUT_MS);
        SQLiteDataSource source = new SQLiteDataSource(sqlite);
        source.setUrl(SqliteUrl.of(properties.databaseFile()));

        HikariConfig pool = new HikariConfig();
        pool.setPoolName("gastos");
        pool.setDataSource(source);
        pool.setMaximumPoolSize(1);
        return new HikariDataSource(pool);
    }
}
