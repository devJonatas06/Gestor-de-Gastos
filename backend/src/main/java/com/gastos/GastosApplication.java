package com.gastos;

import com.gastos.config.DataDirPrecheck;
import com.gastos.config.StartupFailure;
import com.gastos.config.StartupFailure.Code;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.SimpleCommandLinePropertySource;

@SpringBootApplication
@ConfigurationPropertiesScan
public class GastosApplication {

    private static final String DATA_DIR = "app.data-dir";

    public static void main(String[] args) {
        int exitCode = run(args, System.err);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    /** Sobe o app; em falha, escreve a linha GASTOS_ERROR e devolve o código de saída. */
    public static int run(String[] args, PrintStream err) {
        try {
            start(args);
            return 0;
        } catch (RuntimeException e) {
            StartupFailure failure = StartupFailure.from(e);
            err.println(failure.toLine());
            err.flush();
            return failure.exitCode();
        }
    }

    public static ConfigurableApplicationContext start(String[] args) {
        Path dataDir = dataDir(args);
        DataDirPrecheck.check(dataDir);
        createFolder(dataDir.resolve("attachments"));
        createFolder(dataDir.resolve("backups"));
        return SpringApplication.run(GastosApplication.class, args);
    }

    private static Path dataDir(String[] args) {
        String value = new SimpleCommandLinePropertySource(args).getProperty(DATA_DIR);
        if (value == null || value.isBlank()) {
            throw new StartupFailure(Code.DATA_DIR_NOT_FOUND, null);
        }
        return Path.of(value);
    }

    private static void createFolder(Path folder) {
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new StartupFailure(Code.DATA_DIR_NOT_WRITABLE, folder, e);
        }
    }
}
