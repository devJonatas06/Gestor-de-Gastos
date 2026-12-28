package com.gastos.category;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gastos.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class CategoryControllerIT extends IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void listsInitialCategoriesNotInUse() throws Exception {
        list("").andExpect(jsonPath("$", hasSize(11)))
                .andExpect(jsonPath("$[*].inUse", everyItem(is(false))));
    }

    @Test
    void filtersByType() throws Exception {
        list("?type=INCOME").andExpect(jsonPath("$[*].name", contains("Outros", "Rendimentos", "Salário")));
    }

    @Test
    void ordersNamesAsInPortuguese() throws Exception {
        jdbc.update("INSERT INTO category (name, type) VALUES ('Água', 'INCOME'), ('pensão', 'INCOME')");

        list("?type=INCOME").andExpect(
                jsonPath("$[*].name", contains("Água", "Outros", "pensão", "Rendimentos", "Salário")));
    }

    @Test
    void hidesArchivedUnlessRequested() throws Exception {
        jdbc.update("UPDATE category SET archived = 1 WHERE name = 'Lazer'");

        list("").andExpect(jsonPath("$[*].name", not(hasItem("Lazer"))));
        list("?includeArchived=true").andExpect(jsonPath("$[?(@.name == 'Lazer')].archived", contains(true)));
    }

    @Test
    void categoryWithEntryOrSeriesIsInUse() throws Exception {
        jdbc.update("INSERT INTO entry (date, amount_cents, type, description, category_id, payment_method)"
                + " VALUES ('2026-12-28', 4590, 'EXPENSE', 'Mercado', 2, 'PIX')");
        jdbc.update("INSERT INTO series (kind, reference_day, start_period, entry_type, description, amount_cents,"
                + " category_id, payment_method)"
                + " VALUES ('RECURRING', 5, '2027-01', 'EXPENSE', 'Streaming', 3990, 7, 'CREDIT')");

        list("").andExpect(jsonPath("$[?(@.inUse == true)].id", contains(2, 7)));
    }

    @Test
    void invalidTypeIsReportedInPortuguese() throws Exception {
        mvc.perform(get("/api/categories?type=OUTRO").header("X-Session-Token", TOKEN))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("type"));
    }

    private ResultActions list(String query) throws Exception {
        return mvc.perform(get("/api/categories" + query).header("X-Session-Token", TOKEN))
                .andExpect(status().isOk());
    }
}
