package com.gastos.entry;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gastos.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Cada teste usa um mês próprio de 2031, porque o banco é compartilhado entre os ITs. */
class EntryControllerIT extends IntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    long food;
    long health;
    long salary;

    /** O banco é compartilhado entre os ITs: sem isso, outros testes veriam categorias em uso. */
    @AfterEach
    void deleteEntries() {
        jdbc.update("DELETE FROM entry");
    }

    @BeforeEach
    void categories() {
        food = categoryId("Alimentação");
        health = categoryId("Saúde");
        salary = jdbc.queryForObject("SELECT min(id) FROM category WHERE type = 'INCOME'", Long.class);
    }

    @Test
    void criaDetalhaEditaEExclui() throws Exception {
        long id = create("2031-01-10", 4590, "EXPENSE", "Mercado", food);

        send(get("/api/entries/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2031-01-10"))
                .andExpect(jsonPath("$.amountCents").value(4590))
                .andExpect(jsonPath("$.categoryName").value("Alimentação"))
                .andExpect(jsonPath("$.categoryArchived").value(false))
                .andExpect(jsonPath("$.paymentMethod").value("PIX"))
                .andExpect(jsonPath("$.attachment").isEmpty())
                .andExpect(jsonPath("$.series").isEmpty());

        send(put("/api/entries/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(body("2031-01-11", 5000, "EXPENSE", "Mercado e padaria", health)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].description").value("Mercado e padaria"))
                .andExpect(jsonPath("$[0].categoryName").value("Saúde"));

        send(delete("/api/entries/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.deleted").value(1));
        send(get("/api/entries/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENTRY_NOT_FOUND"));
        send(get("/api/entries").param("month", "2031-01")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void listaOMesEmOrdemDeDataEDepoisDeCadastro() throws Exception {
        create("2031-07-31", 100, "EXPENSE", "Último dia", food);
        create("2031-07-01", 100, "EXPENSE", "Primeiro dia", food);
        create("2031-07-15", 500000, "INCOME", "Salário", salary);
        create("2031-07-31", 100, "EXPENSE", "Último dia, depois", health);
        create("2031-06-30", 100, "EXPENSE", "Mês anterior", food);
        create("2031-08-01", 100, "EXPENSE", "Mês seguinte", food);

        send(get("/api/entries").param("month", "2031-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].description").value(contains(
                        "Último dia, depois", "Último dia", "Salário", "Primeiro dia")));
    }

    @Test
    void filtraPorCategoria() throws Exception {
        create("2031-04-05", 100, "EXPENSE", "Pão", food);
        create("2031-04-06", 100, "EXPENSE", "Remédio", health);
        create("2031-04-07", 100, "EXPENSE", "Leite", food);

        send(get("/api/entries").param("month", "2031-04").param("categoryId", String.valueOf(food)))
                .andExpect(jsonPath("$[*].description").value(containsInAnyOrder("Pão", "Leite")));
        send(get("/api/entries").param("month", "2031-04"))
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void entradaInvalidaDevolve422ComErros() throws Exception {
        send(post("/api/entries").contentType(MediaType.APPLICATION_JSON)
                .content(body("2031-05-01", 0, "EXPENSE", " ", food)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("amountCents", "description")))
                .andExpect(jsonPath("$.errors[*].message").value(containsInAnyOrder(
                        "Valor deve ser maior que zero.", "Descrição obrigatória.")));
    }

    @Test
    void categoriaDeOutroTipoDevolve422ComCodigo() throws Exception {
        send(post("/api/entries").contentType(MediaType.APPLICATION_JSON)
                .content(body("2031-05-02", 100, "EXPENSE", "Mercado", salary)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CATEGORY_TYPE_MISMATCH"))
                .andExpect(jsonPath("$.detail").value("A categoria não corresponde ao tipo do lançamento."));
    }

    @Test
    void mesInvalidoDevolve422() throws Exception {
        send(get("/api/entries").param("month", "2031-13")).andExpect(status().isUnprocessableContent());
    }

    private long create(String date, long cents, String type, String description, long categoryId)
            throws Exception {
        String json = send(post("/api/entries").contentType(MediaType.APPLICATION_JSON)
                .content(body(date, cents, type, description, categoryId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("X-Session-Token", TOKEN));
    }

    private long categoryId(String name) {
        return jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, name);
    }

    private static String body(String date, long cents, String type, String description, long categoryId) {
        return """
                {"date":"%s","amountCents":%d,"type":"%s","description":"%s","categoryId":%d,"paymentMethod":"PIX"}
                """.formatted(date, cents, type, description, categoryId);
    }
}
