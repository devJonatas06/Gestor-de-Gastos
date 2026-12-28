-- Schema inicial (specs/001-controle-gastos-mvp/data-model.md).
-- Dinheiro em centavos (INTEGER), datas 'YYYY-MM-DD' e meses 'YYYY-MM' (TEXT).
-- STRICT impede gravar um tipo diferente do declarado (ex.: fração de centavo).

CREATE TABLE category (
    id       INTEGER PRIMARY KEY,
    name     TEXT    NOT NULL CHECK (name = trim(name) AND length(name) BETWEEN 1 AND 60),
    type     TEXT    NOT NULL CHECK (type IN ('EXPENSE', 'INCOME')),
    archived INTEGER NOT NULL DEFAULT 0 CHECK (archived IN (0, 1)),
    UNIQUE (type, name COLLATE NOCASE)
) STRICT;

CREATE TABLE series (
    id                 INTEGER PRIMARY KEY,
    kind               TEXT    NOT NULL CHECK (kind IN ('RECURRING', 'INSTALLMENT')),
    reference_day      INTEGER NOT NULL CHECK (reference_day BETWEEN 1 AND 31),
    start_period       TEXT    NOT NULL CHECK (start_period IS strftime('%Y-%m', start_period || '-01')),
    end_period         TEXT    CHECK (end_period IS strftime('%Y-%m', end_period || '-01')),
    total_installments INTEGER CHECK (total_installments BETWEEN 2 AND 120),
    entry_type         TEXT    NOT NULL CHECK (entry_type IN ('EXPENSE', 'INCOME')),
    description        TEXT    NOT NULL CHECK (length(trim(description)) > 0 AND length(description) <= 120),
    amount_cents       INTEGER CHECK (amount_cents BETWEEN 1 AND 999999999),
    category_id        INTEGER NOT NULL REFERENCES category (id) ON DELETE RESTRICT,
    payment_method     TEXT    NOT NULL
        CHECK (payment_method IN ('PIX', 'DEBIT', 'CREDIT', 'CASH', 'BOLETO', 'OTHER')),
    note               TEXT    CHECK (length(note) <= 500),
    -- Recorrência tem valor e pode ter fim; parcelado tem número de parcelas e é só despesa.
    CHECK (
        (kind = 'RECURRING' AND amount_cents IS NOT NULL AND total_installments IS NULL)
        OR (kind = 'INSTALLMENT' AND total_installments IS NOT NULL AND amount_cents IS NULL
            AND end_period IS NULL AND entry_type = 'EXPENSE')
    )
) STRICT;

CREATE INDEX idx_series_category ON series (category_id);

CREATE TABLE entry (
    id                 INTEGER PRIMARY KEY,
    date               TEXT    NOT NULL CHECK (date IS strftime('%Y-%m-%d', date)),
    amount_cents       INTEGER NOT NULL CHECK (amount_cents BETWEEN 1 AND 999999999),
    type               TEXT    NOT NULL CHECK (type IN ('EXPENSE', 'INCOME')),
    description        TEXT    NOT NULL CHECK (length(trim(description)) > 0 AND length(description) <= 120),
    category_id        INTEGER NOT NULL REFERENCES category (id) ON DELETE RESTRICT,
    payment_method     TEXT    NOT NULL
        CHECK (payment_method IN ('PIX', 'DEBIT', 'CREDIT', 'CASH', 'BOLETO', 'OTHER')),
    note               TEXT    CHECK (length(note) <= 500),
    attachment_path    TEXT,
    attachment_name    TEXT,
    series_id          INTEGER REFERENCES series (id) ON DELETE CASCADE,
    installment_number INTEGER CHECK (installment_number BETWEEN 1 AND 120),
    series_period      TEXT    CHECK (series_period IS strftime('%Y-%m', series_period || '-01')),
    UNIQUE (series_id, series_period),
    UNIQUE (series_id, installment_number),
    -- Avulso não tem parcela nem período; lançamento de série tem exatamente um dos dois.
    CHECK (
        (series_id IS NULL AND installment_number IS NULL AND series_period IS NULL)
        OR (series_id IS NOT NULL AND (installment_number IS NULL) <> (series_period IS NULL))
    )
) STRICT;

CREATE INDEX idx_entry_date ON entry (date);
CREATE INDEX idx_entry_category_date ON entry (category_id, date);

CREATE TABLE series_skip (
    series_id INTEGER NOT NULL REFERENCES series (id) ON DELETE CASCADE,
    period    TEXT    NOT NULL CHECK (period IS strftime('%Y-%m', period || '-01')),
    PRIMARY KEY (series_id, period)
) STRICT;

CREATE TABLE budget (
    id          INTEGER PRIMARY KEY,
    category_id INTEGER NOT NULL REFERENCES category (id) ON DELETE RESTRICT,
    year_month  TEXT    NOT NULL CHECK (year_month IS strftime('%Y-%m', year_month || '-01')),
    limit_cents INTEGER NOT NULL CHECK (limit_cents BETWEEN 1 AND 999999999),
    UNIQUE (category_id, year_month)
) STRICT;

CREATE INDEX idx_budget_year_month ON budget (year_month);

CREATE TABLE budget_month (
    year_month TEXT NOT NULL PRIMARY KEY CHECK (year_month IS strftime('%Y-%m', year_month || '-01'))
) STRICT;
