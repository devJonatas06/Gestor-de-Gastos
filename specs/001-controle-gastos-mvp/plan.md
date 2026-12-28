# Implementation Plan: Controle de Gastos (MVP)

**Branch**: `001-controle-gastos-mvp` | **Date**: 2026-12-19 | **Spec**: [spec.md](./spec.md)

**Note**: This template is filled in by the `/speckit-plan` command; its definition describes the execution workflow.

## Summary

App desktop local, de um usuário, para registrar receitas e despesas, orçar por categoria e mês, parcelar compras, gerar recorrências mensais e ver relatórios do mês, sem internet. A abordagem é um monolito em monorepo:

- **backend** Spring Boot com SQLite (dinheiro em centavos `long`, schema via Flyway, backup antes de cada migração);
- **frontend** React + Vite consumindo uma API REST local;
- **Electron** que embute o JRE (jlink), escolhe a pasta de dados, sobe o backend em `127.0.0.1` com porta aleatória e token de sessão, e mostra tela de erro em pt-BR quando a inicialização falha.

A entrega segue as fases do rascunho: backend completo e testado, depois o frontend, depois o empacotamento.

## Technical Context

**Language/Version**: Java 21 (backend); TypeScript 5.x (frontend e Electron)

**Primary Dependencies**: Spring Boot 4.0.x (Web MVC, Data JPA, Validation), Flyway, `sqlite-jdbc`, `hibernate-community-dialects`, springdoc-openapi 3.x; React 19, Vite, CSS Modules (tokens próprios, sem biblioteca de UI ou gráficos), React Router (hash), TanStack Query; Electron + electron-builder

**Storage**: SQLite (`gastos.db`) em pasta escolhida pelo usuário; anexos em `attachments/`, backups em `backups/` na mesma pasta

**Testing**: JUnit 5, AssertJ, `@SpringBootTest` com SQLite em `@TempDir`, JaCoCo, Checkstyle, PMD; Vitest + Testing Library (frontend)

**Target Platform**: desktop Linux (Arch; AppImage) e Windows 10/11 (NSIS), x64

**Project Type**: desktop-app (Electron) com backend local embutido + SPA

**Performance Goals**: dashboard do mês em < 2 s com ~20.000 lançamentos (SC-005); consultas de relatório < 500 ms no backend

**Constraints**: 100% offline; nenhuma porta exposta fora de loopback; exatidão ao centavo; nenhum dado alterado em falha de inicialização; UI em pt-BR, código em inglês

**Scale/Scope**: 1 usuário, ~5 anos de dados (~20 mil lançamentos, ~1–2 GB de anexos), 4 telas principais + tela de primeiro uso + tela de erro

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

`.specify/memory/constitution.md` ainda é o modelo vazio (não ratificado). Na falta dela, os gates abaixo vêm das regras de trabalho do rascunho (`Spec Controle de Gastos.md`, seção 6 e anexo do CLAUDE.md) e devem ser formalizados com `/speckit-constitution`.

| Gate (provisório) | Pré-design | Pós-design |
|-------------------|------------|------------|
| Dinheiro sempre em centavos inteiros | ✅ | ✅ R-03, data-model (`INTEGER`/`long`, `CHECK > 0`) |
| Backend em camadas controller / service / repository | ✅ | ✅ estrutura abaixo |
| Cobertura backend ≥ 80% line + branch com gate; frontend 60–80% sem gate | ✅ | ✅ R-15, quickstart §1 |
| Complexidade > 10 marcada `TODO(complexity-review)` + `docs/complexity-review.md`; > 15 refatorada | ✅ | ✅ PMD configurado (R-15); geração de séries e edição por alcance isoladas em classes próprias para ficar ≤ 10 |
| Segurança local: 127.0.0.1, porta aleatória, token por sessão | ✅ | ✅ R-12, contracts/desktop-runtime.md |
| Código em inglês, UI e docs em pt-BR, só BRL | ✅ | ✅ |
| Nenhuma implementação/arquivo sem aprovação prévia do desenvolvedor | ✅ | ⚠️ este plano só gera documentos de design; itens **[CONFIRMAR]** do research aguardam aceite |
| Conventional Commits, uma branch por feature | ✅ | ⚠️ trabalho atual está em `main`; criar a branch `001-controle-gastos-mvp` antes de implementar |

Resultado: **PASSA**, sem violações a justificar. Há dois avisos de processo (acima).

## Project Structure

### Documentation (this feature)

```text
specs/001-controle-gastos-mvp/
├── plan.md              # Este arquivo
├── research.md          # Fase 0: decisões técnicas R-01 a R-15
├── data-model.md        # Fase 1: tabelas, regras e migrações
├── quickstart.md        # Fase 1: roteiro de validação
├── contracts/
│   ├── openapi.yaml         # API REST local
│   └── desktop-runtime.md   # Protocolo Electron ↔ backend ↔ UI, códigos de erro
├── checklists/
│   └── requirements.md
└── tasks.md             # Fase 2 (/speckit-tasks — ainda não criado)
```

### Source Code (repository root)

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/gastos/
    │   │   ├── GastosApplication.java          # pré-checagens (pasta, integridade) antes do Spring
    │   │   ├── config/                         # SQLite/Hikari, Flyway + backup, segurança (token), CORS, OpenAPI
    │   │   ├── category/                       # CategoryController, CategoryService, CategoryRepository, Category
    │   │   ├── entry/                          # lançamentos + anexos (AttachmentStorage)
    │   │   ├── series/                         # InstallmentService, RecurrenceService, RecurrenceGenerator,
    │   │   │                                   # SeriesEditService (alcances), InstallmentSplitter
    │   │   ├── budget/                         # BudgetService (cópia mensal), BudgetRepository
    │   │   ├── report/                         # ReportService, consultas de agregação
    │   │   └── shared/                         # Money/YearMonth converters, erros (ProblemDetail), PaymentMethod
    │   └── resources/
    │       ├── application.yml
    │       └── db/migration/V1__schema.sql, V2__seed_categories.sql
    └── test/java/com/gastos/                   # unit (por pacote) + *IT (integração com SQLite real)

frontend/
├── package.json, vite.config.ts
└── src/
    ├── api/            # cliente HTTP (token/baseUrl do preload), tipos gerados do openapi.yaml
    ├── lib/money.ts    # parse/format BRL ↔ centavos
    ├── pages/          # Dashboard, Entries, Budget, Categories, Recurrences, FirstRun, StartupError
    ├── components/     # EntryForm, ScopeDialog, MonthPicker, charts/
    └── tests/

electron/
├── package.json, electron-builder.yml
└── src/
    ├── main.ts         # ciclo de vida, config.json, spawn do backend, leitura de GASTOS_READY/GASTOS_ERROR
    ├── preload.ts      # window.gastos (contracts/desktop-runtime.md §4)
    └── errors.ts       # mapa código → mensagem pt-BR

docs/
├── spec.md                 # cópia aprovada da spec de referência
├── data-model.md
├── complexity-review.md
└── adr/

.github/workflows/ci.yml    # backend verify, frontend test, build desktop (matriz Linux/Windows)
```

**Structure Decision**: monorepo com `backend/`, `frontend/`, `electron/` e `docs/` na raiz, conforme o rascunho. O backend é organizado **por funcionalidade** (`category/`, `entry/`, `series/`...) e, dentro de cada pacote, mantém as camadas controller, service e repository exigidas. A pasta `docs/` só será criada com aprovação do desenvolvedor.

## Fases de entrega

1. **Backend**: esqueleto, SQLite e Flyway com backup e pré-checagens → categorias → lançamentos e anexos → orçamento → séries (parcelas, recorrência, edição por alcance) → relatórios. Cada etapa com testes (gate de 80%).
2. **Frontend**: telas do MVP consumindo a API, formatação BRL, diálogo de alcance de série, confirmação de recorrência passada.
3. **Electron**: primeiro uso, spawn do backend, token e porta, tela de erro, empacotamento com JRE via jlink no CI.

## Riscos

| Risco | Mitigação |
|-------|-----------|
| Spring Boot 4 / Hibernate 7 com dialeto SQLite da comunidade | Teste de integração cedo (fase 1, primeiro passo); fallback: consultas nativas nos pontos problemáticos |
| jlink exige build por sistema | Matriz no GitHub Actions (R-14) |
| Lógica de séries com muitos ramos (complexidade) | Classes dedicadas por alcance; testes de propriedade para divisão de parcelas e geração idempotente |
| Divergência Vite × Next.js (skill de review) | Confirmar com o desenvolvedor antes da fase 2 |

## Complexity Tracking

Sem violações de gate. Nada a justificar.
