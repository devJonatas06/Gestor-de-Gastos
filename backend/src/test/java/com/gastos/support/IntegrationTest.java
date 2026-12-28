package com.gastos.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Base dos testes de integração: SQLite em arquivo temporário, com as migrações reais. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    public static final String TOKEN = "token-de-teste";
    protected static final Path DATA_DIR = createDataDir();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("app.data-dir", DATA_DIR::toString);
        registry.add("GASTOS_SESSION_TOKEN", () -> TOKEN);
    }

    private static Path createDataDir() {
        try {
            Path dir = Files.createTempDirectory("gastos-it-");
            Runtime.getRuntime().addShutdownHook(new Thread(() -> TestFiles.deleteRecursively(dir)));
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
