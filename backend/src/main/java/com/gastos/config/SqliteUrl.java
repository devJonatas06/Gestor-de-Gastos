package com.gastos.config;

import java.nio.file.Path;

/** URL JDBC no formato URI: num caminho comum, o driver lê o que vem depois de "?" como opções. */
final class SqliteUrl {

    private SqliteUrl() {
    }

    static String of(Path database) {
        return "jdbc:sqlite:" + database.toUri();
    }
}
