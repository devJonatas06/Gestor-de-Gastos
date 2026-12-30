package com.gastos.entry;

import com.gastos.shared.EntryType;
import com.gastos.shared.PaymentMethod;
import com.gastos.shared.SeriesKind;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Borda HTTP de lançamentos (contracts/openapi.yaml {@code EntryInput} e {@code Entry}). */
public final class EntryDtos {

    public static final long MAX_CENTS = 999_999_999L;

    private EntryDtos() {
    }

    /**
     * Entrada de criação e edição. Valida só a forma (campos, tamanhos, limites). Regras que
     * dependem do banco, como tipo igual ao da categoria e categoria arquivada, ficam no service.
     */
    public record EntryInput(
            @NotNull(message = "Informe a data.")
            LocalDate date,

            @NotNull(message = "Valor deve ser maior que zero.")
            @Min(value = 1, message = "Valor deve ser maior que zero.")
            @Max(value = MAX_CENTS, message = "Valor máximo: 9.999.999,99.")
            Long amountCents,

            @NotNull(message = "Escolha receita ou despesa.")
            EntryType type,

            @NotBlank(message = "Descrição obrigatória.")
            @Size(max = 120, message = "A descrição pode ter até 120 caracteres.")
            String description,

            @NotNull(message = "Escolha uma categoria.")
            Long categoryId,

            @NotNull(message = "Escolha a forma de pagamento.")
            PaymentMethod paymentMethod,

            @Size(max = 500, message = "A observação pode ter até 500 caracteres.")
            String note) {
    }

    /** Saída. {@code attachment} e {@code series} são nulos quando não se aplicam. */
    public record EntryResponse(
            long id,
            LocalDate date,
            long amountCents,
            EntryType type,
            String description,
            long categoryId,
            String categoryName,
            boolean categoryArchived,
            PaymentMethod paymentMethod,
            String note,
            AttachmentInfo attachment,
            SeriesInfo series) {

        /**
         * Monta a resposta. A categoria precisa estar carregada (ver {@code EntryRepository}).
         *
         * @param attachmentMissing o arquivo do anexo sumiu da pasta de dados
         * @param series resumo da série, ou {@code null} se o lançamento é avulso
         */
        static EntryResponse of(Entry entry, boolean attachmentMissing, SeriesInfo series) {
            AttachmentInfo attachment = entry.hasAttachment()
                    ? new AttachmentInfo(entry.getAttachmentName(), attachmentMissing)
                    : null;
            return new EntryResponse(entry.getId(), entry.getDate(), entry.getAmountCents(),
                    entry.getType(), entry.getDescription(), entry.getCategory().getId(),
                    entry.getCategory().getName(), entry.getCategory().isArchived(),
                    entry.getPaymentMethod(), entry.getNote(), attachment, series);
        }
    }

    /** {@code missing}: o arquivo não foi encontrado na pasta de dados. */
    public record AttachmentInfo(String name, boolean missing) {
    }

    /**
     * Posição do lançamento na série. Em parcelado, {@code totalCents} é a soma atual das
     * parcelas (não é armazenada; data-model.md "Total da compra parcelada"). Em recorrência,
     * {@code installmentNumber}, {@code totalInstallments} e {@code totalCents} são nulos.
     */
    public record SeriesInfo(long id, SeriesKind kind, Integer installmentNumber,
            Integer totalInstallments, Long totalCents) {
    }
}
