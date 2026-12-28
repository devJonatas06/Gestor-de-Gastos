package com.gastos.config;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** Falha antes do sinal de pronto. Vira a linha GASTOS_ERROR (contracts/desktop-runtime.md §3). */
public class StartupFailure extends RuntimeException {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public enum Code {
        UNKNOWN(1),
        DATA_DIR_NOT_FOUND(10),
        DATA_DIR_NOT_WRITABLE(11),
        DATABASE_CORRUPTED(12),
        BACKUP_FAILED(13),
        MIGRATION_FAILED(14),
        DATABASE_NEWER_THAN_APP(15);

        private final int exitCode;

        Code(int exitCode) {
            this.exitCode = exitCode;
        }
    }

    private final Code code;
    private final transient Map<String, String> details = new LinkedHashMap<>();

    public StartupFailure(Code code, Path path, Throwable cause) {
        super(code.name(), cause);
        this.code = code;
        details.put("code", code.name());
        if (path != null) {
            details.put("path", path.toString());
        }
    }

    public StartupFailure(Code code, Path path) {
        this(code, path, null);
    }

    /** Usa a falha conhecida que estiver na cadeia de causas; as demais viram UNKNOWN. */
    public static StartupFailure from(Throwable error) {
        Throwable root = error;
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof StartupFailure failure) {
                return failure;
            }
            root = current;
        }
        return new StartupFailure(Code.UNKNOWN, null, error)
                .with("detail", root.getClass().getSimpleName() + ": " + root.getMessage());
    }

    public StartupFailure with(String key, String value) {
        details.put(key, value);
        return this;
    }

    public Code code() {
        return code;
    }

    public int exitCode() {
        return code.exitCode;
    }

    public String toLine() {
        return "GASTOS_ERROR " + JSON.writeValueAsString(details);
    }
}
