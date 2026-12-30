package com.gastos.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gastos.entry.EntryDtos.EntryInput;
import com.gastos.shared.EntryType;
import com.gastos.shared.PaymentMethod;
import com.gastos.support.IntegrationTest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

class AttachmentIT extends IntegrationTest {

    static final byte[] PDF = "%PDF-1.7 nota fiscal".getBytes();
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    @Autowired
    MockMvc mvc;
    @Autowired
    EntryService entries;
    @Autowired
    JdbcTemplate jdbc;

    long entryId;

    /** O banco é compartilhado entre os ITs: sem isso, outros testes veriam categorias em uso. */
    @AfterEach
    void deleteEntries() {
        jdbc.update("DELETE FROM entry");
    }

    @BeforeEach
    void createEntry() {
        long category = jdbc.queryForObject("SELECT min(id) FROM category WHERE type = 'EXPENSE'", Long.class);
        entryId = entries.create(new EntryInput(LocalDate.of(2026, 3, 5), 8940L, EntryType.EXPENSE, "Farmácia",
                category, PaymentMethod.CREDIT, null)).id();
    }

    @Test
    void enviaEBaixaOAnexo() throws Exception {
        upload("nota fiscal.pdf", PDF)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attachment.name").value("nota fiscal.pdf"))
                .andExpect(jsonPath("$.attachment.missing").value(false));

        mvc.perform(get(url()).header("X-Session-Token", TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(PDF))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")));

        assertThat(storedPath()).startsWith("attachments/");
    }

    @Test
    void substituirApagaOArquivoAnterior() throws Exception {
        upload("a.pdf", PDF).andExpect(status().isOk());
        Path first = DATA_DIR.resolve(storedPath());

        upload("b.png", PNG).andExpect(status().isOk()).andExpect(jsonPath("$.attachment.name").value("b.png"));

        assertThat(first).doesNotExist();
        assertThat(DATA_DIR.resolve(storedPath())).exists();
    }

    @Test
    void removerAnexoApagaOArquivo() throws Exception {
        upload("a.pdf", PDF).andExpect(status().isOk());
        Path file = DATA_DIR.resolve(storedPath());

        mvc.perform(delete(url()).header("X-Session-Token", TOKEN)).andExpect(status().isNoContent());

        assertThat(file).doesNotExist();
        assertThat(entries.get(entryId).attachment()).isNull();
    }

    @Test
    void excluirLancamentoApagaOArquivo() throws Exception {
        upload("a.pdf", PDF).andExpect(status().isOk());
        Path file = DATA_DIR.resolve(storedPath());

        mvc.perform(delete("/api/entries/" + entryId).header("X-Session-Token", TOKEN)).andExpect(status().isOk());

        assertThat(file).doesNotExist();
    }

    @Test
    void arquivoQueSumiuApareceComoAusente() throws Exception {
        upload("a.pdf", PDF).andExpect(status().isOk());
        Files.delete(DATA_DIR.resolve(storedPath()));

        mvc.perform(get("/api/entries/" + entryId).header("X-Session-Token", TOKEN))
                .andExpect(jsonPath("$.attachment.missing").value(true));
        mvc.perform(get(url()).header("X-Session-Token", TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Arquivo não encontrado na pasta de dados."));
    }

    @Test
    void recusaTipoErradoETamanhoAcimaDoLimite() throws Exception {
        upload("programa.pdf", new byte[] {'M', 'Z', 0, 0})
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.detail").value("Use um arquivo PDF, JPG ou PNG."));

        byte[] big = Arrays.copyOf(PDF, (int) AttachmentStorage.MAX_BYTES + 1);
        upload("grande.pdf", big)
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.detail").value("O arquivo passa de 10 MB."));

        assertThat(entries.get(entryId).attachment()).isNull();
    }

    @Test
    void semAnexoDevolve404() throws Exception {
        mvc.perform(get(url()).header("X-Session-Token", TOKEN)).andExpect(status().isNotFound());
    }

    private ResultActions upload(String name, byte[] bytes) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", name, "application/octet-stream", bytes);
        return mvc.perform(multipart(HttpMethod.PUT, url()).file(file).header("X-Session-Token", TOKEN));
    }

    private String url() {
        return "/api/entries/" + entryId + "/attachment";
    }

    private String storedPath() {
        return jdbc.queryForObject("SELECT attachment_path FROM entry WHERE id = ?", String.class, entryId);
    }
}
