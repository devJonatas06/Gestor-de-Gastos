package com.gastos.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gastos.category.Category;
import com.gastos.category.CategoryRepository;
import com.gastos.entry.EntryDtos.EntryInput;
import com.gastos.entry.EntryDtos.EntryResponse;
import com.gastos.shared.BusinessException;
import com.gastos.shared.EntryType;
import com.gastos.shared.PaymentMethod;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class EntryServiceTest {

    static final long FOOD = 1;
    static final long HEALTH = 2;
    static final long OLD = 3;
    static final long SALARY = 10;

    static ValidatorFactory factory;
    static Validator validator;

    EntryRepository entries = mock(EntryRepository.class);
    CategoryRepository categories = mock(CategoryRepository.class);
    AttachmentStorage storage = mock(AttachmentStorage.class);
    EntryService service = new EntryService(entries, categories, storage);

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @BeforeEach
    void setUp() {
        category(FOOD, "Alimentação", EntryType.EXPENSE, false);
        category(HEALTH, "Saúde", EntryType.EXPENSE, false);
        category(OLD, "Antiga", EntryType.EXPENSE, true);
        category(SALARY, "Salário", EntryType.INCOME, false);
        when(entries.save(any(Entry.class))).thenAnswer(call -> {
            Entry entry = call.getArgument(0);
            ReflectionTestUtils.setField(entry, "id", 99L);
            return entry;
        });
    }

    // ---- forma da entrada (Bean Validation do EntryInput) ----

    @Test
    void valorPrecisaSerMaiorQueZeroEAteOTeto() {
        assertThat(violations(input(0L, EntryType.EXPENSE, FOOD, "Mercado")))
                .containsExactly("amountCents: Valor deve ser maior que zero.");
        assertThat(violations(input(-5L, EntryType.EXPENSE, FOOD, "Mercado")))
                .containsExactly("amountCents: Valor deve ser maior que zero.");
        assertThat(violations(input(1_000_000_000L, EntryType.EXPENSE, FOOD, "Mercado")))
                .containsExactly("amountCents: Valor máximo: 9.999.999,99.");
        assertThat(violations(input(EntryDtos.MAX_CENTS, EntryType.EXPENSE, FOOD, "Mercado"))).isEmpty();
        assertThat(violations(input(1L, EntryType.EXPENSE, FOOD, "Mercado"))).isEmpty();
    }

    @Test
    void descricaoEmBrancoERecusada() {
        assertThat(violations(input(100L, EntryType.EXPENSE, FOOD, "   ")))
                .containsExactly("description: Descrição obrigatória.");
        assertThat(violations(input(100L, EntryType.EXPENSE, FOOD, "x".repeat(121))))
                .containsExactly("description: A descrição pode ter até 120 caracteres.");
    }

    // ---- regras do service ----

    @Test
    void criaComDataFuturaEAparaEspacos() {
        EntryInput future = new EntryInput(LocalDate.of(2099, 1, 1), 4590L, EntryType.EXPENSE, "  Mercado ",
                FOOD, PaymentMethod.PIX, "   ");

        EntryResponse created = service.create(future);

        assertThat(created.id()).isEqualTo(99L);
        assertThat(created.date()).isEqualTo(LocalDate.of(2099, 1, 1));
        assertThat(created.description()).isEqualTo("Mercado");
        assertThat(created.note()).isNull();
        assertThat(created.categoryName()).isEqualTo("Alimentação");
    }

    @Test
    void categoriaDeOutroTipoERecusada() {
        assertCode(() -> service.create(input(100L, EntryType.EXPENSE, SALARY, "Mercado")), "CATEGORY_TYPE_MISMATCH");
        verify(entries, never()).save(any());
    }

    @Test
    void categoriaArquivadaERecusadaNaCriacao() {
        assertCode(() -> service.create(input(100L, EntryType.EXPENSE, OLD, "Mercado")), "ARCHIVED_CATEGORY");
    }

    @Test
    void categoriaInexistenteERecusada() {
        assertCode(() -> service.create(input(100L, EntryType.EXPENSE, 404L, "Mercado")), "CATEGORY_NOT_FOUND");
    }

    @Test
    void edicaoMantemCategoriaQueFoiArquivadaDepois() {
        Entry entry = existing(7, OLD, EntryType.EXPENSE);

        service.update(7, input(200L, EntryType.EXPENSE, OLD, "Novo texto"));

        assertThat(entry.getAmountCents()).isEqualTo(200L);
        assertThat(entry.getDescription()).isEqualTo("Novo texto");
    }

    @Test
    void edicaoNaoTrocaParaCategoriaArquivada() {
        existing(7, FOOD, EntryType.EXPENSE);
        assertCode(() -> service.update(7, input(200L, EntryType.EXPENSE, OLD, "x")), "ARCHIVED_CATEGORY");
    }

    @Test
    void trocaDeTipoExigeCategoriaDoNovoTipo() {
        Entry entry = existing(7, FOOD, EntryType.EXPENSE);

        assertCode(() -> service.update(7, input(200L, EntryType.INCOME, FOOD, "x")), "CATEGORY_TYPE_MISMATCH");
        assertThat(entry.getType()).isEqualTo(EntryType.EXPENSE);

        service.update(7, input(200L, EntryType.INCOME, SALARY, "Reembolso"));
        assertThat(entry.getType()).isEqualTo(EntryType.INCOME);
        assertThat(entry.getCategory().getId()).isEqualTo(SALARY);
    }

    @Test
    void lancamentoDeSerieNaoEditaNemExcluiAteAUs7() {
        Entry entry = existing(7, FOOD, EntryType.EXPENSE);
        entry.setSeriesId(5L);

        assertCode(() -> service.update(7, input(1L, EntryType.EXPENSE, FOOD, "x")), "SERIES_SCOPE_REQUIRED");
        assertCode(() -> service.delete(7), "SERIES_SCOPE_REQUIRED");
        verify(entries, never()).delete(any());
    }

    @Test
    void excluirApagaOAnexoDepoisDoCommit() {
        Entry entry = existing(7, FOOD, EntryType.EXPENSE);
        entry.setAttachmentPath("attachments/a.pdf");

        assertThat(service.delete(7)).isEqualTo(1);

        verify(storage).deleteAfterCommit("attachments/a.pdf");
        verify(entries).delete(entry);
    }

    @Test
    void lancamentoInexistenteDa404() {
        when(entries.findById(1L)).thenReturn(Optional.empty());
        assertCode(() -> service.get(1), "ENTRY_NOT_FOUND");
    }

    @Test
    void nomeDoAnexoPerdePastasECaracteresDeControle() {
        assertThat(EntryService.displayName("C:\\Users\\eu\\nota.pdf", AttachmentStorage.Kind.PDF))
                .isEqualTo("nota.pdf");
        assertThat(EntryService.displayName("../../x\u0000.png", AttachmentStorage.Kind.PNG)).isEqualTo("x.png");
        assertThat(EntryService.displayName("  ", AttachmentStorage.Kind.JPG)).isEqualTo("anexo.jpg");
        assertThat(EntryService.displayName(null, AttachmentStorage.Kind.PDF)).isEqualTo("anexo.pdf");
    }

    // ---- auxiliares ----

    private void category(long id, String name, EntryType type, boolean archived) {
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(id);
        when(category.getName()).thenReturn(name);
        when(category.getType()).thenReturn(type);
        when(category.isArchived()).thenReturn(archived);
        when(categories.findById(id)).thenReturn(Optional.of(category));
    }

    private Entry existing(long id, long categoryId, EntryType type) {
        Entry entry = new Entry();
        ReflectionTestUtils.setField(entry, "id", id);
        entry.setType(type);
        entry.setCategory(categories.findById(categoryId).orElseThrow());
        when(entries.findById(id)).thenReturn(Optional.of(entry));
        return entry;
    }

    private static EntryInput input(long cents, EntryType type, long categoryId, String description) {
        return new EntryInput(LocalDate.of(2026, 12, 10), cents, type, description, categoryId,
                PaymentMethod.PIX, null);
    }

    private static Set<String> violations(EntryInput input) {
        Set<ConstraintViolation<EntryInput>> found = validator.validate(input);
        return found.stream().map(v -> v.getPropertyPath() + ": " + v.getMessage()).collect(Collectors.toSet());
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.code()).isEqualTo(code));
    }
}
