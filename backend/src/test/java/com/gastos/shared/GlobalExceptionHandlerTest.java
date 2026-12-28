package com.gastos.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private static final String SECRET = "Consulta médica 350,00";

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void businessErrorKeepsStatusCodeAndText() throws Exception {
        expect("business", 409, "DUPLICATED", "Já existe.");
    }

    @Test
    void fullDiskIsReportedAsStorageFailure() throws Exception {
        expect("full", 507, "STORAGE_FAILURE", "Não foi possível gravar. Verifique o espaço em disco.");
    }

    @Test
    void constraintViolationIsConflict() throws Exception {
        expect("constraint", 409, "CONFLICT", "A operação conflita com os dados existentes.");
    }

    @Test
    void largeUploadIsExplained() throws Exception {
        expect("upload", 413, "CONTENT_TOO_LARGE", "O arquivo passa de 10 MB.");
    }

    @Test
    void unexpectedErrorHidesDetailsFromResponseAndLog(CapturedOutput output) throws Exception {
        String body = expect("unexpected", 500, "UNEXPECTED_ERROR", "Erro inesperado.");

        assertThat(body).doesNotContain(SECRET);
        assertThat(output.getAll()).contains("IllegalStateException").doesNotContain(SECRET);
    }

    @Test
    void wrongMethodIsTranslated() throws Exception {
        mvc.perform(post("/fail/business")).andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.detail").value("Dados inválidos."));
    }

    @Test
    void invalidFieldsAreListed() throws Exception {
        mvc.perform(post("/validate").contentType(MediaType.APPLICATION_JSON).content("{\"description\":\" \"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.detail").value("Descrição obrigatória."))
                .andExpect(jsonPath("$.errors[0].field").value("description"))
                .andExpect(jsonPath("$.errors[0].message").value("Descrição obrigatória."));
    }

    @Test
    void unreadableBodyIsValidationError() throws Exception {
        mvc.perform(post("/validate").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Dados inválidos."));
    }

    private String expect(String kind, int status, String code, String detail) throws Exception {
        return mvc.perform(get("/fail/" + kind)).andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.detail").value(detail))
                .andReturn().getResponse().getContentAsString();
    }

    record Input(@NotBlank(message = "Descrição obrigatória.") String description) {
    }

    @RestController
    static class FailingController {

        private final Map<String, RuntimeException> failures = Map.of(
                "business", new BusinessException(HttpStatus.CONFLICT, "DUPLICATED", "Já existe."),
                "full", new UncategorizedSQLException("gravar", "INSERT",
                        new SQLiteException("disco cheio", SQLiteErrorCode.SQLITE_FULL)),
                "constraint", new DataIntegrityViolationException(SECRET,
                        new SQLiteException(SECRET, SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE)),
                "upload", new MaxUploadSizeExceededException(10),
                "unexpected", new IllegalStateException(SECRET, new IllegalArgumentException(SECRET)));

        @GetMapping("/fail/{kind}")
        void fail(@PathVariable("kind") String kind) {
            throw failures.get(kind);
        }

        @PostMapping("/validate")
        void validate(@Valid @RequestBody Input input) {
            // só valida
        }
    }
}
