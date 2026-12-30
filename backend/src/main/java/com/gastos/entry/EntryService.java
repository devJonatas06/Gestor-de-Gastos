package com.gastos.entry;

import com.gastos.category.Category;
import com.gastos.category.CategoryRepository;
import com.gastos.entry.EntryDtos.EntryInput;
import com.gastos.entry.EntryDtos.EntryResponse;
import com.gastos.shared.BusinessException;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lançamentos avulsos (US1). Lançamento de série é recusado em edição e exclusão até a US7
 * trazer o {@code scope} (FR-025).
 */
@Service
public class EntryService {

    private static final int MAX_NAME = 200;

    private final EntryRepository entries;
    private final CategoryRepository categories;
    private final AttachmentStorage storage;

    public EntryService(EntryRepository entries, CategoryRepository categories, AttachmentStorage storage) {
        this.entries = entries;
        this.categories = categories;
        this.storage = storage;
    }

    /** Arquivo para download: caminho no disco, nome original e tipo. */
    public record AttachmentFile(Path path, String name, String mediaType) {
    }

    @Transactional(readOnly = true)
    public List<EntryResponse> list(YearMonth month, Long categoryId) {
        return entries.findByMonth(month, categoryId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EntryResponse get(long id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional
    public EntryResponse create(EntryInput input) {
        Category category = resolveCategory(input, null); // null: criação, arquivada é recusada
        Entry entry = new Entry();
        apply(entry, input, category);
        Entry saved = entries.save(entry); // o objeto salvo é o que tem o id gerado
        return toResponse(saved);
    }

    /** Devolve lista porque o contrato do PUT devolve "lançamentos afetados"; em avulso, um só. */
    @Transactional
    public List<EntryResponse> update(long id, EntryInput input) {
        Entry entry = findOrThrow(id);
        rejectSeries(entry);
        // Passa a categoria atual: manter uma que foi arquivada depois é permitido (FR-012).
        Category category = resolveCategory(input, entry.getCategory().getId());
        // Sem save: a entidade veio do banco nesta transação e o Hibernate grava a mudança
        // no commit (dirty checking).
        apply(entry, input, category);
        return List.of(toResponse(entry));
    }

    /** Exclusão definitiva (FR-006). O arquivo do anexo sai junto, depois do commit (FR-031). */
    @Transactional
    public int delete(long id) {
        Entry entry = findOrThrow(id);
        rejectSeries(entry);
        if (entry.hasAttachment()) {
            storage.deleteAfterCommit(entry.getAttachmentPath());
        }
        entries.delete(entry);
        return 1;
    }

    /** Envia ou substitui o anexo (FR-029, FR-030). O arquivo anterior é apagado após o commit. */
    @Transactional
    public EntryResponse attach(long id, byte[] content, String originalName) {
        Entry entry = findOrThrow(id);
        String previous = entry.getAttachmentPath();
        String stored = storage.store(content); // valida tipo e tamanho antes de gravar
        entry.setAttachmentPath(stored);
        entry.setAttachmentName(displayName(originalName, AttachmentStorage.Kind.ofPath(stored)));
        if (previous != null) {
            storage.deleteAfterCommit(previous);
        }
        return toResponse(entry);
    }

    @Transactional
    public void removeAttachment(long id) {
        Entry entry = findOrThrow(id);
        if (entry.hasAttachment()) {
            storage.deleteAfterCommit(entry.getAttachmentPath());
            entry.setAttachmentPath(null);
            entry.setAttachmentName(null);
        }
    }

    /** 404 quando não há anexo ou quando o arquivo sumiu da pasta de dados. */
    @Transactional(readOnly = true)
    public AttachmentFile attachment(long id) {
        Entry entry = findOrThrow(id);
        if (!entry.hasAttachment() || !storage.exists(entry.getAttachmentPath())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "ATTACHMENT_NOT_FOUND",
                    "Arquivo não encontrado na pasta de dados.");
        }
        String path = entry.getAttachmentPath();
        return new AttachmentFile(storage.resolve(path), entry.getAttachmentName(), AttachmentStorage.mediaType(path));
    }

    // ---- auxiliares ----

    private Entry findOrThrow(long id) {
        return entries.findById(id).orElseThrow(() -> new BusinessException(
                HttpStatus.NOT_FOUND, "ENTRY_NOT_FOUND", "Lançamento não encontrado."));
    }

    private static void rejectSeries(Entry entry) {
        if (entry.getSeriesId() != null) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_CONTENT, "SERIES_SCOPE_REQUIRED",
                    "Este lançamento faz parte de uma série. Edite ou exclua pela série.");
        }
    }

    /**
     * Categoria do lançamento: precisa existir e ser do mesmo tipo (FR-004). Arquivada só é
     * aceita se já for a categoria atual do lançamento (FR-012).
     *
     * @param currentCategoryId categoria atual, ou {@code null} na criação
     */
    private Category resolveCategory(EntryInput input, Long currentCategoryId) {
        Category category = categories.findById(input.categoryId()).orElseThrow(() -> invalid(
                "CATEGORY_NOT_FOUND", "Categoria não encontrada."));
        if (category.getType() != input.type()) {
            throw invalid("CATEGORY_TYPE_MISMATCH", "A categoria não corresponde ao tipo do lançamento.");
        }
        boolean changing = !Objects.equals(category.getId(), currentCategoryId);
        if (category.isArchived() && changing) {
            throw invalid("ARCHIVED_CATEGORY", "Esta categoria está arquivada. Escolha outra.");
        }
        return category;
    }

    /** Copia a entrada para a entidade, aparando espaços das pontas. */
    private static void apply(Entry entry, EntryInput input, Category category) {
        entry.setDate(input.date());
        entry.setAmountCents(input.amountCents());
        entry.setType(input.type());
        entry.setDescription(input.description().strip());
        entry.setCategory(category);
        entry.setPaymentMethod(input.paymentMethod());
        entry.setNote(blankToNull(input.note()));
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    // O resumo da série entra na US5; por ora, null.
    private EntryResponse toResponse(Entry entry) {
        boolean missing = entry.hasAttachment() && !storage.exists(entry.getAttachmentPath());
        return EntryResponse.of(entry, missing, null);
    }

    /** Só o nome do arquivo, sem pastas nem caracteres de controle; vazio vira "anexo.<ext>". */
    static String displayName(String originalName, AttachmentStorage.Kind kind) {
        String name = originalName == null ? "" : originalName;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty()) {
            return "anexo." + kind.extension();
        }
        return name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
    }

    private static BusinessException invalid(String code, String detail) {
        return new BusinessException(HttpStatus.UNPROCESSABLE_CONTENT, code, detail);
    }
}
