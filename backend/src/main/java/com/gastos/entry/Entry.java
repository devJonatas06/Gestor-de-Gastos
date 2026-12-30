package com.gastos.entry;

import com.gastos.category.Category;
import com.gastos.shared.EntryType;
import com.gastos.shared.PaymentMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.YearMonth;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Lançamento (data-model.md {@code entry}). Avulso tem {@code seriesId}, {@code installmentNumber}
 * e {@code seriesPeriod} nulos; lançamento de série tem exatamente um dos dois últimos.
 *
 * <p>Sem {@code @Data}: {@code equals/hashCode} sobre o {@code id} gerado e {@code toString} que
 * carrega a categoria lazy quebram entidades JPA.
 */
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "entry")
public class Entry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    /** ISO {@code YYYY-MM-DD} via {@code LocalDateConverter}; datas futuras permitidas (FR-005). */
    @Column(nullable = false)
    private LocalDate date;

    /** Centavos, 1 a 999999999 (FR-002). */
    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    /** Igual ao tipo da categoria; validado no service (FR-004). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EntryType type;

    @Column(nullable = false, length = 120)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false)
    private PaymentMethod paymentMethod;

    @Column(length = 500)
    private String note;

    /** Caminho relativo à pasta de dados (research.md R-10). */
    @Column(name = "attachment_path")
    private String attachmentPath;

    /** Nome original, para exibição e download. */
    @Column(name = "attachment_name")
    private String attachmentName;

    /** FK para {@code series}; ID simples até a entidade de série existir. */
    @Column(name = "series_id")
    private Long seriesId;

    /** Só em parcelado: 1 a {@code total_installments}. */
    @Column(name = "installment_number")
    private Integer installmentNumber;

    /** Só em recorrência: {@code YYYY-MM} via {@code YearMonthConverter}. */
    @Column(name = "series_period")
    private YearMonth seriesPeriod;

    public boolean hasAttachment() {
        return attachmentPath != null;
    }
}
