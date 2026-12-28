package com.gastos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gastos.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class SchemaIT extends IntegrationTest {

    /** Moradia: primeira categoria de despesa da carga inicial. */
    private static final String ENTRY = "INSERT INTO entry (date, amount_cents, type, description, category_id,"
            + " payment_method, series_id, installment_number, series_period) VALUES ";
    private static final String SERIES = "INSERT INTO series (id, kind, reference_day, start_period, end_period,"
            + " total_installments, entry_type, description, amount_cents, category_id, payment_method) VALUES ";
    private static final String RECURRING = "(900, 'RECURRING', 31, '2026-01', NULL, NULL, 'EXPENSE', 'Aluguel',"
            + " 150000, 1, 'PIX')";
    private static final String INSTALLMENT = "(901, 'INSTALLMENT', 10, '2026-01', NULL, 3, 'EXPENSE', 'Notebook',"
            + " NULL, 1, 'CREDIT')";

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayAppliesSchemaAndInitialCategories() {
        assertThat(jdbc.queryForList("SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY 1",
                String.class)).contains("1", "2");
        assertThat(names("EXPENSE")).containsExactlyInAnyOrder("Moradia", "Alimentação", "Transporte", "Saúde",
                "Educação", "Lazer", "Assinaturas", "Outros");
        assertThat(names("INCOME")).containsExactlyInAnyOrder("Salário", "Rendimentos", "Outros");
    }

    @Test
    void connectionPragmasAreActive() {
        assertThat(jdbc.queryForObject("PRAGMA foreign_keys", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("PRAGMA journal_mode", String.class)).isEqualTo("wal");
        assertThat(jdbc.queryForObject("PRAGMA busy_timeout", Integer.class)).isEqualTo(5000);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "('2026-12-28', 1, 'EXPENSE', 'Mercado', 1, 'PIX', NULL, NULL, NULL)",
        "('2028-02-29', 999999999, 'EXPENSE', 'Teto e ano bissexto', 1, 'OTHER', NULL, NULL, NULL)"
    })
    void acceptsValidEntry(String values) {
        assertThatCode(() -> jdbc.execute(ENTRY + values)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "('2026-12-28', 0, 'EXPENSE', 'Zero', 1, 'PIX', NULL, NULL, NULL)",
        "('2026-12-28', -1, 'EXPENSE', 'Negativo', 1, 'PIX', NULL, NULL, NULL)",
        "('2026-12-28', 1000000000, 'EXPENSE', 'Acima do teto', 1, 'PIX', NULL, NULL, NULL)",
        "('2026-12-28', 10.5, 'EXPENSE', 'Fração de centavo', 1, 'PIX', NULL, NULL, NULL)",
        "('28/12/2026', 1, 'EXPENSE', 'Data fora do ISO', 1, 'PIX', NULL, NULL, NULL)",
        "('2026-02-30', 1, 'EXPENSE', 'Data inexistente', 1, 'PIX', NULL, NULL, NULL)",
        "('2026-12-28', 1, 'TRANSFER', 'Tipo inválido', 1, 'PIX', NULL, NULL, NULL)",
        "('2026-12-28', 1, 'EXPENSE', '   ', 1, 'PIX', NULL, NULL, NULL)",
        "('2026-12-28', 1, 'EXPENSE', 'Pagamento inválido', 1, 'CHEQUE', NULL, NULL, NULL)",
        "('2026-12-28', 1, 'EXPENSE', 'Categoria inexistente', 9999, 'PIX', NULL, NULL, NULL)",
        "('2026-12-28', 1, 'EXPENSE', 'Parcela sem série', 1, 'PIX', NULL, 1, NULL)",
        "('2026-12-28', 1, 'EXPENSE', 'Período sem série', 1, 'PIX', NULL, NULL, '2026-12')",
        "('2026-12-28', 1, 'EXPENSE', 'Parcela e período', 1, 'PIX', 900, 1, '2026-12')"
    })
    void rejectsInvalidEntry(String values) {
        jdbc.execute(SERIES + RECURRING);

        assertRejected(ENTRY + values);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "(902, 'INSTALLMENT', 10, '2026-01', NULL, 1, 'EXPENSE', 'Uma parcela', NULL, 1, 'PIX')",
        "(902, 'INSTALLMENT', 10, '2026-01', NULL, 121, 'EXPENSE', 'Parcelas demais', NULL, 1, 'PIX')",
        "(902, 'INSTALLMENT', 10, '2026-01', NULL, 3, 'INCOME', 'Receita parcelada', NULL, 9, 'PIX')",
        "(902, 'INSTALLMENT', 10, '2026-01', '2026-03', 3, 'EXPENSE', 'Parcelado com fim', NULL, 1, 'PIX')",
        "(902, 'RECURRING', 32, '2026-01', NULL, NULL, 'EXPENSE', 'Dia 32', 100, 1, 'PIX')",
        "(902, 'RECURRING', 10, '2026-13', NULL, NULL, 'EXPENSE', 'Mês 13', 100, 1, 'PIX')",
        "(902, 'RECURRING', 10, '2026-01', NULL, NULL, 'EXPENSE', 'Sem valor', NULL, 1, 'PIX')",
        "(902, 'RECURRING', 10, '2026-01', NULL, 3, 'EXPENSE', 'Com parcelas', 100, 1, 'PIX')"
    })
    void rejectsInvalidSeries(String values) {
        assertRejected(SERIES + values);
    }

    @Test
    void seriesNeverRepeatsPeriodOrInstallment() {
        jdbc.execute(SERIES + RECURRING);
        jdbc.execute(SERIES + INSTALLMENT);
        String january = "('2026-01-31', 150000, 'EXPENSE', 'Aluguel', 1, 'PIX', 900, NULL, '2026-01')";
        String first = "('2026-01-10', 100, 'EXPENSE', 'Notebook', 1, 'CREDIT', 901, 1, NULL)";
        jdbc.execute(ENTRY + january);
        jdbc.execute(ENTRY + first);

        assertRejected(ENTRY + january);
        assertRejected(ENTRY + first);
    }

    @Test
    void categoryNameIsUniquePerTypeIgnoringCase() {
        assertRejected("INSERT INTO category (name, type) VALUES ('moradia', 'EXPENSE')");
        assertRejected("INSERT INTO category (name, type) VALUES (' Pets', 'EXPENSE')");
        assertRejected("INSERT INTO category (name, type) VALUES ('', 'EXPENSE')");
        assertThatCode(() -> jdbc.execute("INSERT INTO category (name, type) VALUES ('Moradia', 'INCOME')"))
                .doesNotThrowAnyException();
    }

    @Test
    void categoryInUseCannotBeDeleted() {
        jdbc.execute(ENTRY + "('2026-12-28', 1, 'EXPENSE', 'Aluguel', 1, 'PIX', NULL, NULL, NULL)");

        assertRejected("DELETE FROM category WHERE id = 1");
    }

    @Test
    void budgetLimitIsPositiveCappedAndUniquePerMonth() {
        String insert = "INSERT INTO budget (category_id, year_month, limit_cents) VALUES ";
        jdbc.execute(insert + "(1, '2026-12', 80000)");

        assertRejected(insert + "(1, '2026-12', 90000)");
        assertRejected(insert + "(2, '2026-12', 0)");
        assertRejected(insert + "(2, '2026-12', 1000000000)");
        assertRejected(insert + "(2, '12/2026', 100)");
        assertRejected("INSERT INTO budget_month (year_month) VALUES ('2026-00')");
    }

    @Test
    void deletingSeriesRemovesEntriesAndSkips() {
        jdbc.execute(SERIES + RECURRING);
        jdbc.execute(ENTRY + "('2026-01-31', 150000, 'EXPENSE', 'Aluguel', 1, 'PIX', 900, NULL, '2026-01')");
        jdbc.execute("INSERT INTO series_skip (series_id, period) VALUES (900, '2026-02')");

        jdbc.execute("DELETE FROM series WHERE id = 900");

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM entry WHERE series_id = 900", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM series_skip", Integer.class)).isZero();
    }

    private List<String> names(String type) {
        return jdbc.queryForList("SELECT name FROM category WHERE type = ?", String.class, type);
    }

    private void assertRejected(String sql) {
        assertThatThrownBy(() -> jdbc.execute(sql)).hasStackTraceContaining("SQLITE_CONSTRAINT");
    }
}
