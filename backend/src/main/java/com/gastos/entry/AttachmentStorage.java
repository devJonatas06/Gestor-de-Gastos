package com.gastos.entry;

import com.gastos.config.AppProperties;
import com.gastos.shared.BusinessException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Arquivos anexos em {@code <dataDir>/attachments/<uuid>.<ext>} (research.md R-10). O banco guarda
 * só o caminho relativo, para a pasta de dados continuar portátil. Remoções esperam o commit:
 * se a transação desfizer, o arquivo antigo continua lá.
 */
@Component
public class AttachmentStorage {

    public static final long MAX_BYTES = 10L * 1024 * 1024;
    static final String DIR = "attachments";

    private static final Logger LOG = LoggerFactory.getLogger(AttachmentStorage.class);

    /** Tipos aceitos, reconhecidos pelos primeiros bytes e não pela extensão (FR-030). */
    public enum Kind {
        PDF("pdf", "application/pdf", new byte[] {'%', 'P', 'D', 'F'}),
        JPG("jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
        PNG("png", "image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G'});

        private final String extension;
        private final String mediaType;
        private final byte[] signature;

        Kind(String extension, String mediaType, byte[] signature) {
            this.extension = extension;
            this.mediaType = mediaType;
            this.signature = signature;
        }

        public String extension() {
            return extension;
        }

        public String mediaType() {
            return mediaType;
        }

        boolean matches(byte[] content) {
            return content.length >= signature.length
                    && Arrays.equals(content, 0, signature.length, signature, 0, signature.length);
        }

        static Kind ofPath(String relativePath) {
            for (Kind kind : values()) {
                if (relativePath.endsWith("." + kind.extension)) {
                    return kind;
                }
            }
            throw new IllegalStateException("Extensão de anexo desconhecida");
        }
    }

    private final Path dataDir;

    public AttachmentStorage(AppProperties properties) {
        this.dataDir = properties.dataDir().toAbsolutePath().normalize();
    }

    /** Recusa com 415 o que não for PDF, JPG ou PNG, e com 413 o que passar de 10 MB. */
    public static Kind detect(byte[] content) {
        if (content.length > MAX_BYTES) {
            throw new BusinessException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", "O arquivo passa de 10 MB.");
        }
        for (Kind kind : Kind.values()) {
            if (kind.matches(content)) {
                return kind;
            }
        }
        throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE_TYPE",
                "Use um arquivo PDF, JPG ou PNG.");
    }

    /**
     * Valida e grava o arquivo. Devolve o caminho relativo à pasta de dados. Se a transação em
     * curso desfizer, o arquivo novo é apagado para não ficar órfão.
     */
    public String store(byte[] content) {
        Kind kind = detect(content);
        String relativePath = DIR + "/" + UUID.randomUUID() + "." + kind.extension();
        try {
            Files.createDirectories(dataDir.resolve(DIR));
            Files.write(resolve(relativePath), content, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            LOG.error("Falha ao gravar anexo: {}", e.getClass().getName());
            throw new BusinessException(HttpStatus.INSUFFICIENT_STORAGE, "STORAGE_FAILURE",
                    "Não foi possível gravar. Verifique o espaço em disco.");
        }
        onRollback(() -> deleteQuietly(relativePath));
        return relativePath;
    }

    /** Apaga o arquivo depois do commit; sem transação, apaga na hora. */
    public void deleteAfterCommit(String relativePath) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteQuietly(relativePath);
                }
            });
        } else {
            deleteQuietly(relativePath);
        }
    }

    public boolean exists(String relativePath) {
        return Files.isRegularFile(resolve(relativePath));
    }

    /** Caminho absoluto; recusa qualquer caminho que saia da pasta de anexos. */
    public Path resolve(String relativePath) {
        Path base = dataDir.resolve(DIR);
        Path file = dataDir.resolve(relativePath).normalize();
        if (!file.startsWith(base) || file.equals(base)) {
            throw new IllegalStateException("Caminho de anexo fora da pasta de dados");
        }
        return file;
    }

    public static String mediaType(String relativePath) {
        return Kind.ofPath(relativePath).mediaType();
    }

    private static void onRollback(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        action.run();
                    }
                }
            });
        }
    }

    private void deleteQuietly(String relativePath) {
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException e) {
            // O lançamento já mudou; um arquivo que sobrou não deve desfazer isso.
            LOG.warn("Não foi possível apagar um anexo: {}", e.getClass().getName());
        }
    }
}
