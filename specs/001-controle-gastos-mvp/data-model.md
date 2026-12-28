# Modelo de dados: Controle de Gastos (MVP)

**Data**: 2026-12-19 | **Spec**: [spec.md](./spec.md) | **Decisões**: [research.md](./research.md)

Convenções (R-03): valores em centavos (`INTEGER`, `long`), datas `TEXT` `YYYY-MM-DD`, ano-mês `TEXT` `YYYY-MM`, booleanos `INTEGER` 0/1. Nomes de tabela e coluna em inglês, `snake_case`. Chaves primárias `INTEGER PRIMARY KEY` (rowid).

## Diagrama

```text
category 1───* entry *───0..1 series
   │                        │
   1                        1
   │                        │
   *                        *
budget *───1 budget_month   series_skip
```

## category

| Coluna | Tipo | Regras |
|--------|------|--------|
| id | INTEGER PK | |
| name | TEXT NOT NULL | 1–60 caracteres, sem espaços nas pontas; único por `type`, ignorando maiúsculas (`UNIQUE(type, name COLLATE NOCASE)`) |
| type | TEXT NOT NULL | `EXPENSE` ou `INCOME` (`CHECK`) |
| archived | INTEGER NOT NULL DEFAULT 0 | |

- Seed na migração V2 (FR-009): 8 de despesa e 3 de receita.
- **Ciclo de vida**: `ativa → arquivada` quando há exclusão e existem lançamentos (FR-011); `arquivada → ativa` por desarquivar; `ativa → removida` quando a exclusão ocorre sem lançamentos e sem séries. Com recorrência ativa, excluir e arquivar são bloqueados (`CATEGORY_HAS_ACTIVE_RECURRENCE`). Com série encerrada e sem lançamentos, a categoria é arquivada, por causa da FK de `series`. Excluir também remove `budget` da categoria quando ela não tem lançamentos.
- O `type` não muda se a categoria tiver lançamentos (manteria a RN-03 inválida no histórico).

## entry (lançamento)

| Coluna | Tipo | Regras |
|--------|------|--------|
| id | INTEGER PK | |
| date | TEXT NOT NULL | ISO; datas futuras permitidas (FR-005) |
| amount_cents | INTEGER NOT NULL | `CHECK (amount_cents BETWEEN 1 AND 999999999)` (FR-002) |
| type | TEXT NOT NULL | `EXPENSE`/`INCOME`; igual ao `type` da categoria (validado no service; FR-004) |
| description | TEXT NOT NULL | 1–120 caracteres, sem ficar em branco (FR-004) |
| category_id | INTEGER NOT NULL FK → category | `ON DELETE RESTRICT`; não aceita categoria arquivada em criação nem em troca de categoria (FR-012) |
| payment_method | TEXT NOT NULL | `PIX`, `DEBIT`, `CREDIT`, `CASH`, `BOLETO`, `OTHER` (FR-008) |
| note | TEXT NULL | até 500 caracteres |
| attachment_path | TEXT NULL | caminho relativo à pasta de dados (R-10) |
| attachment_name | TEXT NULL | nome original, para exibição/download |
| series_id | INTEGER NULL FK → series | `ON DELETE CASCADE` |
| installment_number | INTEGER NULL | só em `INSTALLMENT`; `1..total_installments` |
| series_period | TEXT NULL | só em `RECURRING`; `YYYY-MM` |

Índices: `(date)`, `(category_id, date)`, `UNIQUE(series_id, series_period)`, `UNIQUE(series_id, installment_number)`.

`CHECK`s de coerência: `installment_number` e `series_period` só com `series_id` não nulo; nunca os dois preenchidos.

## series

| Coluna | Tipo | Regras |
|--------|------|--------|
| id | INTEGER PK | |
| kind | TEXT NOT NULL | `RECURRING` ou `INSTALLMENT` |
| reference_day | INTEGER NOT NULL | 1–31 (R-04, FR-024) |
| start_period | TEXT NOT NULL | `YYYY-MM` do primeiro lançamento |
| end_period | TEXT NULL | só `RECURRING`; último mês gerável após encerramento (FR-022) |
| total_installments | INTEGER NULL | só `INSTALLMENT`; 2–120 |
| entry_type | TEXT NOT NULL | molde (R-06); em `INSTALLMENT`, só `EXPENSE` (`CHECK`; FR-018) |
| description | TEXT NOT NULL | molde |
| amount_cents | INTEGER NULL | molde só `RECURRING` (1 a 999999999); em parcelado o total é a soma das parcelas |
| category_id | INTEGER NOT NULL FK → category | molde |
| payment_method | TEXT NOT NULL | molde |
| note | TEXT NULL | molde |

- "Ativa" = `kind = RECURRING AND end_period IS NULL`. Encerrar grava `end_period` = mês atual: o lançamento do mês fica, e nada é gerado depois (FR-022).
- Ordem na série: `installment_number` em parcelado e `series_period` em recorrência, nunca `date` (FR-025).
- **Ciclo de vida da recorrência**: `ativa → encerrada` (encerrar, ou excluir "este e os futuros"). Não há reativação no MVP.
- **Total da compra parcelada**: `SUM(entry.amount_cents)` da série (não é armazenado; ver casos de borda da spec).
- Anexos não fazem parte do molde: não são copiados para lançamentos gerados.

## series_skip

| Coluna | Tipo | Regras |
|--------|------|--------|
| series_id | INTEGER FK → series | `ON DELETE CASCADE` |
| period | TEXT | `YYYY-MM` |

PK `(series_id, period)`. Registra os meses excluídos com "só este" para a geração não recriá-los (R-05/R-07).

## budget

| Coluna | Tipo | Regras |
|--------|------|--------|
| id | INTEGER PK | |
| category_id | INTEGER NOT NULL FK → category | só categoria `EXPENSE` (FR-013) |
| year_month | TEXT NOT NULL | `YYYY-MM` |
| limit_cents | INTEGER NOT NULL | `CHECK (limit_cents BETWEEN 1 AND 999999999)` |

`UNIQUE(category_id, year_month)`. Remover o limite = apagar a linha.

## budget_month

| Coluna | Tipo | Regras |
|--------|------|--------|
| year_month | TEXT PK | mês já inicializado pela cópia automática (R-08) |

## Regras derivadas (resumo para testes)

| Regra | Onde é garantida |
|-------|------------------|
| Valor entre 1 e 999999999 centavos | `CHECK` + Bean Validation |
| Categoria do mesmo tipo e não arquivada | service de lançamento |
| Soma das parcelas = total | R-04, teste de propriedade |
| Sem recorrência duplicada | índice único + `series_skip` |
| Cópia de orçamento só de ativas e só uma vez | `budget_month` + filtro `archived = 0` |
| Origem da cópia = último mês anterior com limites | consulta em `budget` (R-08) |
| Parcelamento só de despesa | `CHECK` em `series` + service |
| Categoria com recorrência ativa não é arquivada | service de categoria |
| Valor de parcela só com "só este" | service de série (FR-025) |

## Migrações Flyway previstas

- `V1__schema.sql`: todas as tabelas e índices acima.
- `V2__seed_categories.sql`: categorias iniciais (FR-009).
