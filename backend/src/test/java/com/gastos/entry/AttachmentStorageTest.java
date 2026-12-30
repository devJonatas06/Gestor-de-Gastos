package com.gastos.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gastos.config.AppProperties;
import com.gastos.shared.BusinessException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class AttachmentStorageTest {

    static final byte[] PDF = "%PDF-1.7 conteúdo".getBytes();
    static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 1};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0};

    @TempDir
    Path dataDir;

    AttachmentStorage storage;

    @BeforeEach
    void setUp() {
        storage = new AttachmentStorage(new AppProperties(dataDir));
    }

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void reconheceOTipoPelosPrimeirosBytes() {
        assertThat(AttachmentStorage.detect(PDF)).isEqualTo(AttachmentStorage.Kind.PDF);
        assertThat(AttachmentStorage.detect(JPG)).isEqualTo(AttachmentStorage.Kind.JPG);
        assertThat(AttachmentStorage.detect(PNG)).isEqualTo(AttachmentStorage.Kind.PNG);
    }

    @Test
    void recusaExecutavelRenomeadoEArquivoVazio() {
        assertRejected(EXE, HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use um arquivo PDF, JPG ou PNG.");
        assertRejected(new byte[0], HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use um arquivo PDF, JPG ou PNG.");
        assertRejected(new byte[] {'%', 'P'}, HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use um arquivo PDF, JPG ou PNG.");
    }

    @Test
    void aceitaAte10MbERecusaAcima() {
        byte[] limit = Arrays.copyOf(PDF, (int) AttachmentStorage.MAX_BYTES);
        assertThat(AttachmentStorage.detect(limit)).isEqualTo(AttachmentStorage.Kind.PDF);

        byte[] over = Arrays.copyOf(PDF, (int) AttachmentStorage.MAX_BYTES + 1);
        assertRejected(over, HttpStatus.CONTENT_TOO_LARGE, "O arquivo passa de 10 MB.");
    }

    @Test
    void gravaComCaminhoRelativoNaPastaDeAnexos() throws Exception {
        String relative = storage.store(PNG);

        assertThat(relative).matches("attachments/[0-9a-f-]{36}\\.png");
        assertThat(Path.of(relative).isAbsolute()).isFalse();
        assertThat(Files.readAllBytes(dataDir.resolve(relative))).isEqualTo(PNG);
        assertThat(storage.exists(relative)).isTrue();
        assertThat(AttachmentStorage.mediaType(relative)).isEqualTo("image/png");
    }

    @Test
    void naoGravaNadaQuandoRecusa() {
        assertThatThrownBy(() -> storage.store(EXE)).isInstanceOf(BusinessException.class);
        assertThat(dataDir.resolve(AttachmentStorage.DIR)).doesNotExist();
    }

    @Test
    void recusaCaminhoForaDaPastaDeAnexos() {
        assertThatThrownBy(() -> storage.resolve("attachments/../gastos.db")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> storage.resolve("../fora.pdf")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void semTransacaoApagaNaHora() {
        String relative = storage.store(PDF);
        storage.deleteAfterCommit(relative);
        assertThat(storage.exists(relative)).isFalse();
    }

    @Test
    void comTransacaoSoApagaDepoisDoCommit() {
        String relative = storage.store(PDF);
        TransactionSynchronizationManager.initSynchronization();

        storage.deleteAfterCommit(relative);
        assertThat(storage.exists(relative)).isTrue();

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(storage.exists(relative)).isFalse();
    }

    @Test
    void arquivoNovoSomeSeATransacaoDesfizer() {
        TransactionSynchronizationManager.initSynchronization();
        String relative = storage.store(JPG);
        assertThat(storage.exists(relative)).isTrue();

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        assertThat(storage.exists(relative)).isFalse();
    }

    private static void assertRejected(byte[] content, HttpStatus status, String message) {
        assertThatThrownBy(() -> AttachmentStorage.detect(content))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.status()).isEqualTo(status);
                    assertThat(e.getMessage()).isEqualTo(message);
                });
    }
}
