---

description: "Lista de tarefas da feature 001-controle-gastos-mvp"
---

# Tasks: Controle de Gastos (MVP)

**Input**: Documentos de design em `specs/001-controle-gastos-mvp/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/openapi.yaml, contracts/desktop-runtime.md, quickstart.md

**Tests**: Incluídos. O plano exige cobertura de backend ≥ 80% (line e branch) com gate (R-15), e o rascunho pede "tudo coberto por testes". Escreva os testes de cada fase antes da implementação e confirme que falham.

**Organization**: Tarefas agrupadas por história de usuário (US1–US9 da spec), em ordem de prioridade: P1 (US1, US2, US9) → P2 (US3, US4, US5) → P3 (US6, US7, US8).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: pode rodar em paralelo (arquivos diferentes, sem dependência de tarefa incompleta)
- **[Story]**: história de usuário da tarefa (US1…US9)
- Pacote Java base: `com.gastos` → `backend/src/main/java/com/gastos/` e `backend/src/test/java/com/gastos/`

## Path Conventions

- Backend: `backend/src/main/java/com/gastos/<feature>/`, recursos em `backend/src/main/resources/`
- Frontend: `frontend/src/`
- Desktop: `electron/src/`
- Restrições de campos: a fonte canônica é `data-model.md`; as tarefas citam `Entidade.campo`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Decisões pendentes, estrutura do monorepo e ferramentas de qualidade

- [X] T001 Registrar o aceite (ou ajuste) dos itens [CONFIRMAR] e da escolha Vite × Next.js na tabela "Decisões pendentes de aceite" de specs/001-controle-gastos-mvp/research.md, antes de qualquer código
- [X] T002 Criar as pastas `backend/`, `frontend/`, `electron/` e `.github/workflows/` e ampliar o .gitignore da raiz (target/, node_modules/, dist/, release/, *.db, jre/)
- [X] T003 Criar backend/pom.xml: parent Spring Boot 4.0.x, Java 21, dependências web, data-jpa, validation, flyway-core, org.xerial:sqlite-jdbc, hibernate-community-dialects, springdoc-openapi-starter-webmvc-ui 3.x, spring-boot-starter-test; plugins surefire/failsafe (`*IT`), jacoco (check LINE e BRANCH ≥ 0.80 no `verify`), checkstyle e pmd (research.md R-15)
- [X] T004 [P] Criar backend/config/checkstyle.xml e backend/config/pmd-ruleset.xml com `CyclomaticComplexity` (reportLevel 10; o build falha acima de 15)
- [X] T005 [P] Criar o projeto Vite + React 19 + TypeScript em frontend/package.json, frontend/vite.config.ts (`base: './'`, Vitest com cobertura v8), frontend/tsconfig.json, frontend/index.html e frontend/src/main.tsx; dependências: react-router-dom, @tanstack/react-query, recharts, openapi-typescript, vitest, @testing-library/react
- [X] T006 [P] Criar o projeto Electron + TypeScript em electron/package.json, electron/tsconfig.json e electron/electron-builder.yml (AppImage no Linux, NSIS no Windows; `extraResources` para `backend.jar` e `jre/`)
- [X] T007 [P] Criar .github/workflows/ci.yml com os jobs `backend` (`mvn -B verify` em backend/) e `frontend` (`npm ci && npm test -- --coverage` em frontend/)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Pasta de dados segura, schema, backup, segurança local, tratamento de erros e base do frontend. Toda história depende desta fase.

**⚠️ CRITICAL**: Nenhuma história começa antes desta fase terminar

### Testes da fundação

- [ ] T008 [P] Teste unitário das pré-checagens (pasta inexistente → 10, sem escrita → 11, `integrity_check` ≠ ok → 12, nenhum arquivo criado em falha) em backend/src/test/java/com/gastos/config/DataDirPrecheckTest.java
- [ ] T009 [P] Teste de integração do backup antes da migração (há pendente → `backups/gastos-*.db` criado; migração quebrada → saída 14 e `gastos.db` com hash inalterado) em backend/src/test/java/com/gastos/config/BackupBeforeMigrationIT.java
- [ ] T010 [P] Teste de integração do token de sessão (sem header ou header errado → 401; correto → 200 em `/api/health`) em backend/src/test/java/com/gastos/config/SessionTokenFilterIT.java
- [ ] T011 [P] Teste de integração do schema: o Flyway aplica V1+V2, há 11 categorias iniciais, e os `CHECK`/`UNIQUE` de data-model.md rejeitam dados inválidos, em backend/src/test/java/com/gastos/SchemaIT.java

### Implementação da fundação (backend)

- [ ] T012 Criar `AppProperties` (`app.data-dir`) e backend/src/main/resources/application.yml (`server.address=127.0.0.1`, `server.port=0`, `spring.jpa.hibernate.ddl-auto=validate`, `spring.servlet.multipart.max-file-size=10MB`) em backend/src/main/java/com/gastos/config/AppProperties.java
- [ ] T013 Implementar as pré-checagens da pasta e da integridade, com saída `GASTOS_ERROR {json}` em stderr e os códigos 10/11/12 de contracts/desktop-runtime.md §3, em backend/src/main/java/com/gastos/config/DataDirPrecheck.java e backend/src/main/java/com/gastos/config/StartupFailure.java
- [ ] T014 Criar backend/src/main/java/com/gastos/GastosApplication.java chamando `DataDirPrecheck` antes de `SpringApplication.run`, criando `attachments/` e `backups/` só depois que a checagem passa, e mapeando exceções de inicialização para `UNKNOWN` (saída 1)
- [ ] T015 Configurar o DataSource SQLite (`jdbc:sqlite:<dataDir>/gastos.db`, Hikari `maximumPoolSize=1`, `PRAGMA foreign_keys=ON`, `journal_mode=WAL`, `busy_timeout=5000`, dialeto `SQLiteDialect`) em backend/src/main/java/com/gastos/config/DataSourceConfig.java (research.md R-02)
- [ ] T016 Escrever backend/src/main/resources/db/migration/V1__schema.sql com todas as tabelas, CHECKs e índices de data-model.md: `category.*`, `entry.*`, `series.*`, `series_skip.*`, `budget.*`, `budget_month.*` (inclui o teto de 999999999 centavos e `INSTALLMENT` só com `EXPENSE`)
- [ ] T017 [P] Escrever backend/src/main/resources/db/migration/V2__seed_categories.sql com as 8 categorias de despesa e as 3 de receita (spec FR-009; data-model.md `category.name`, `category.type`)
- [ ] T018 Implementar o `FlywayMigrationStrategy` com backup `VACUUM INTO` quando há migração pendente e o banco já existe, e as saídas 13 (`BACKUP_FAILED`), 14 (`MIGRATION_FAILED`) e 15 (`DATABASE_NEWER_THAN_APP`), removendo o backup parcial em caso de falha, em backend/src/main/java/com/gastos/config/BackupBeforeMigrationStrategy.java (research.md R-11)
- [ ] T019 [P] Implementar o filtro `X-Session-Token` para `/api/**` (token da env `GASTOS_SESSION_TOKEN`, comparação com `MessageDigest.isEqual`) e o CORS restrito (origem `app://gastos`; no perfil `dev` também `http://127.0.0.1:5173`), em backend/src/main/java/com/gastos/config/SessionTokenFilter.java e backend/src/main/java/com/gastos/config/WebConfig.java (research.md R-12)
- [ ] T020 [P] Criar os enums `EntryType` (data-model.md `category.type`, `entry.type`) e `PaymentMethod` (data-model.md `entry.payment_method`) e os conversores `LocalDateConverter`/`YearMonthConverter` (TEXT ISO; research.md R-03) em backend/src/main/java/com/gastos/shared/
- [ ] T021 [P] Implementar `BusinessException` (com `code`) e `GlobalExceptionHandler` retornando ProblemDetail com `code`, `detail` em pt-BR e `errors[]` (contracts/openapi.yaml `Problem`), com `STORAGE_FAILURE` (507) para falha de gravação, usando os textos de frontend-design.md §8 em backend/src/main/java/com/gastos/shared/
- [ ] T022 [P] Criar o bean `Clock` (permite fixar o "mês atual" nos testes) em backend/src/main/java/com/gastos/config/ClockConfig.java
- [ ] T023 [P] Restringir springdoc e Swagger UI ao perfil `dev` em backend/src/main/resources/application-dev.yml e backend/src/main/java/com/gastos/config/OpenApiConfig.java
- [ ] T024 Implementar o listener `ApplicationReadyEvent` de menor precedência que imprime `GASTOS_READY {"port":N}` em stdout (contracts/desktop-runtime.md §2) em backend/src/main/java/com/gastos/config/ReadySignalListener.java
- [ ] T025 [P] Criar `GET /api/health` em backend/src/main/java/com/gastos/config/HealthController.java
- [ ] T026 Criar a entidade `Category` (data-model.md `category.id`, `category.name`, `category.type`, `category.archived`), `CategoryRepository` e `GET /api/categories` (filtros `type`, `includeArchived`; resposta com `inUse` = tem lançamentos ou séries, contracts/openapi.yaml `Category`), usados por todas as histórias, em backend/src/main/java/com/gastos/category/

### Implementação da fundação (frontend)

- [ ] T027 [P] Gerar os tipos a partir de specs/001-controle-gastos-mvp/contracts/openapi.yaml (script `npm run gen:api`) em frontend/src/api/schema.d.ts e criar o cliente HTTP (baseUrl e token de `window.gastos.getApiConfig()` ou de `VITE_API_URL`/`VITE_API_TOKEN`; ProblemDetail → erro tipado) em frontend/src/api/client.ts
- [ ] T028 [P] Implementar parse e format BRL ↔ centavos sem float (`"1.234,56"` → 123456; 123456 → `"R$ 1.234,56"`), com testes, em frontend/src/lib/money.ts e frontend/src/lib/money.test.ts
- [ ] T029 [P] Implementar os utilitários de data (dd/mm/aaaa, `YearMonth` anterior/seguinte, mês atual) com testes em frontend/src/lib/dates.ts e frontend/src/lib/dates.test.ts
- [ ] T030 Criar os tokens e temas claro/escuro de frontend-design.md §3 em frontend/src/styles/tokens.css; o `HashRouter` com as rotas (resumo, lançamentos, orçamento, categorias, recorrências, primeiro uso, erro); o layout de §4 (barra lateral só texto, seletor de mês, rodapé de atalhos); os atalhos e a ajuda `?` de §6, em frontend/src/App.tsx, frontend/src/components/Layout.tsx, frontend/src/components/MonthPicker.tsx e frontend/src/components/ShortcutsHelp.tsx

**Checkpoint**: `mvn verify` passa com a fundação, o backend sobe com `GASTOS_READY`, e o frontend abre o layout vazio

---

## Phase 3: User Story 1 - Registrar receitas e despesas (Priority: P1) 🎯 MVP

**Goal**: Criar, listar (por mês e categoria), editar e excluir lançamentos avulsos, com anexo opcional

**Independent Test**: Criar, filtrar, editar e excluir lançamentos num mês, sem orçamento, séries ou relatórios (quickstart.md §5, passos 2, 3, 12 e 13)

### Tests for User Story 1

- [ ] T031 [P] [US1] Teste unitário de `EntryService`: valor ≤ 0 ou acima de 999999999, troca de tipo exige nova categoria, descrição em branco, categoria de outro tipo, categoria arquivada e data futura aceita, em backend/src/test/java/com/gastos/entry/EntryServiceTest.java
- [ ] T032 [P] [US1] Teste de integração dos endpoints `/api/entries` (CRUD, filtro `month` + `categoryId`, ordenação, exclusão definitiva, 422 com `errors[]`) em backend/src/test/java/com/gastos/entry/EntryControllerIT.java
- [ ] T033 [P] [US1] Teste unitário de `AttachmentStorage` (assinatura PDF/JPG/PNG, recusa de `.exe` renomeado, > 10 MB, caminho relativo) em backend/src/test/java/com/gastos/entry/AttachmentStorageTest.java
- [ ] T034 [P] [US1] Teste de integração de anexos (upload, download, substituição, remoção do arquivo após excluir o lançamento, `missing=true` quando o arquivo sumiu) em backend/src/test/java/com/gastos/entry/AttachmentIT.java
- [ ] T035 [P] [US1] Teste de componente do formulário (campos obrigatórios, só categorias ativas do tipo escolhido, valor em BRL) em frontend/src/components/EntryForm.test.tsx

### Implementation for User Story 1

- [ ] T036 [US1] Criar a entidade `Entry` (data-model.md `entry.id`, `entry.date`, `entry.amount_cents`, `entry.type`, `entry.description`, `entry.category_id`, `entry.payment_method`, `entry.note`, `entry.attachment_path`, `entry.attachment_name`, `entry.series_id`, `entry.installment_number`, `entry.series_period`) em backend/src/main/java/com/gastos/entry/Entry.java
- [ ] T037 [US1] Criar `EntryRepository` com consulta por faixa de datas do mês e categoria opcional, ordenada por data desc e id desc, em backend/src/main/java/com/gastos/entry/EntryRepository.java
- [ ] T038 [P] [US1] Criar os DTOs `EntryInput`/`EntryResponse` com Bean Validation conforme contracts/openapi.yaml `EntryInput`/`Entry`, incluindo `series.totalCents` em parcelados (limites de data-model.md `entry.description`, `entry.note`, `entry.amount_cents`) em backend/src/main/java/com/gastos/entry/EntryDtos.java
- [ ] T039 [US1] Implementar `EntryService` (criar, listar, detalhar, editar e excluir avulsos; regra de tipo igual ao da categoria, com códigos `CATEGORY_TYPE_MISMATCH`/`ARCHIVED_CATEGORY`) em backend/src/main/java/com/gastos/entry/EntryService.java
- [ ] T040 [US1] Implementar `EntryController` (`GET/POST /api/entries`, `GET/PUT/DELETE /api/entries/{id}`) em backend/src/main/java/com/gastos/entry/EntryController.java
- [ ] T041 [US1] Implementar `AttachmentStorage` (validação por assinatura, `<dataDir>/attachments/<uuid>.<ext>`, remoção em `afterCommit`; research.md R-10) em backend/src/main/java/com/gastos/entry/AttachmentStorage.java
- [ ] T042 [US1] Implementar `PUT/GET/DELETE /api/entries/{id}/attachment` (413/415 com mensagem em pt-BR) em backend/src/main/java/com/gastos/entry/AttachmentController.java
- [ ] T043 [P] [US1] Criar os hooks TanStack Query de lançamentos e categorias (listar, criar, editar, excluir, anexar) em frontend/src/api/entries.ts e frontend/src/api/categories.ts
- [ ] T044 [US1] Implementar `EntryForm` (data, valor BRL, tipo, descrição, categoria filtrada por tipo e ativa, forma de pagamento, observação) em frontend/src/components/EntryForm.tsx
- [ ] T045 [P] [US1] Implementar `AttachmentField` (aceita .pdf/.jpg/.png, mostra o erro do backend, indica arquivo ausente) em frontend/src/components/AttachmentField.tsx
- [ ] T046 [US1] Implementar a página de lançamentos (lista do mês, filtro de categoria, novo/editar em diálogo, exclusão com confirmação, estado vazio) em frontend/src/pages/EntriesPage.tsx

**Checkpoint**: US1 funciona sozinha: lançamentos avulsos completos pela API e pela interface

> **▶ Ponto de frontend F1**: com T036–T042 prontos, faça T027–T030 e T043–T046 (ver "Pontos de entrada do frontend").

---

## Phase 4: User Story 2 - Ver o resumo do mês (Priority: P1)

**Goal**: Dashboard do mês com receitas, despesas, saldo e gastos por categoria (com gráfico)

**Independent Test**: Com lançamentos cadastrados, os totais do dashboard batem ao centavo com a soma manual, incluindo datas futuras no mês (spec US2)

### Tests for User Story 2

- [ ] T047 [P] [US2] Teste de integração de `summary` e `by-category` (cenário 5.000,00 − 3.200,50 = 1.799,50; data futura no mês entra; soma por categoria = total de despesas; arquivadas aparecem com `archived=true`) em backend/src/test/java/com/gastos/report/ReportControllerIT.java
- [ ] T048 [P] [US2] Teste de componente do dashboard (valores formatados em BRL, estado vazio) em frontend/src/pages/DashboardPage.test.tsx

### Implementation for User Story 2

- [ ] T049 [US2] Criar as consultas de agregação (`SUM` por tipo e por categoria na faixa do mês, em `long`) em backend/src/main/java/com/gastos/report/ReportRepository.java (research.md R-09)
- [ ] T050 [US2] Implementar `ReportService.summary` e `ReportService.byCategory` em backend/src/main/java/com/gastos/report/ReportService.java
- [ ] T051 [US2] Implementar `GET /api/reports/{yearMonth}/summary` e `/by-category` em backend/src/main/java/com/gastos/report/ReportController.java
- [ ] T052 [P] [US2] Criar os hooks de relatório em frontend/src/api/reports.ts
- [ ] T053 [P] [US2] Implementar as barras horizontais de gastos por categoria em CSS (frontend-design.md §5.1, D19) e remover a dependência `recharts` de frontend/package.json, em frontend/src/components/CategoryBars.tsx
- [ ] T054 [US2] Implementar a página do dashboard (cards de receitas, despesas e saldo + gráfico + seletor de mês) em frontend/src/pages/DashboardPage.tsx

**Checkpoint**: US1 + US2 entregam o núcleo do app (registrar e ver o mês)

> **▶ Ponto de frontend F2**: com T049–T051 prontos, faça T052–T054.

---

## Phase 5: User Story 9 - Primeiro uso e falhas de dados (Priority: P1)

**Goal**: O app desktop escolhe a pasta no primeiro uso, sobe o backend com token e porta aleatória, e mostra tela de erro clara sem alterar dados

**Independent Test**: Primeira execução com escolha de pasta; pasta sem permissão, banco corrompido e migração falha resultam na tela de erro com dados intactos (quickstart.md §6)

### Tests for User Story 9

- [ ] T055 [P] [US9] Teste de integração do processo real: banco corrompido → saída 12, `GASTOS_ERROR` em stderr e hash do arquivo inalterado; pasta somente leitura → saída 11, em backend/src/test/java/com/gastos/config/StartupFailureIT.java
- [ ] T056 [P] [US9] Testes unitários do parser de `GASTOS_READY`/`GASTOS_ERROR`, do timeout de 60 s, da queda depois do pronto (`BACKEND_STOPPED`) e do mapa código → mensagem em electron/src/backend.test.ts e electron/src/errors.test.ts

### Implementation for User Story 9

- [ ] T057 [P] [US9] Implementar a leitura e gravação de `dataDir` em `app.getPath('userData')/config.json` em electron/src/config.ts
- [ ] T058 [P] [US9] Implementar o mapa código → mensagem pt-BR e as ações permitidas de contracts/desktop-runtime.md §3 em electron/src/errors.ts
- [ ] T059 [US9] Implementar o spawn do backend (JRE embutido ou `java` do sistema em dev; token aleatório de 32 bytes via env; argumentos de §1; leitura de stdout/stderr; timeout 60 s; aviso de queda depois do pronto; encerramento em até 10 s) em electron/src/backend.ts
- [ ] T060 [US9] Implementar o preload `window.gastos` (`getApiConfig`, `chooseDataDir`, `openPath`), sem mais nada exposto, em electron/src/preload.ts
- [ ] T061 [US9] Implementar o ciclo de vida (janela única com `requestSingleInstanceLock` antes de iniciar o backend, e `second-instance` focando a janela existente; janela com `contextIsolation`, `sandbox`, sem `nodeIntegration`, `minWidth: 1024`, `minHeight: 640`; protocolo `app://gastos` servindo o frontend (contracts/desktop-runtime.md §4); sem `dataDir` → `#/primeiro-uso`; falha ou queda do backend → `#/erro?code=…`; tentar novamente reinicia com porta e token novos; sucesso → dashboard; diálogo nativo de pasta) em electron/src/main.ts
- [ ] T062 [P] [US9] Implementar a tela de primeiro uso (explicação + botão "Escolher pasta") em frontend/src/pages/FirstRunPage.tsx
- [ ] T063 [P] [US9] Implementar a tela de erro (mensagem por código, botões Tentar novamente / Escolher outra pasta / Abrir pasta de backups / Fechar) em frontend/src/pages/StartupErrorPage.tsx
- [ ] T064 [US9] Integrar os scripts de dev (`npm run dev` sobe Vite + Electron + backend via `mvn spring-boot:run`) em electron/package.json

**Checkpoint**: P1 completa. O app desktop abre, protege os dados e entrega US1 + US2

---

## Phase 6: User Story 3 - Gerenciar categorias (Priority: P2)

**Goal**: Criar, renomear, excluir/arquivar e desarquivar categorias

**Independent Test**: Criar, renomear, excluir uma categoria sem uso; tentar excluir uma com lançamentos e ver que foi arquivada (spec US3)

### Tests for User Story 3

- [ ] T065 [P] [US3] Teste unitário de `CategoryService` (`inUse` correto, nome único por tipo sem diferenciar maiúsculas, troca de tipo bloqueada com lançamentos, excluir → `DELETED` ou `ARCHIVED`, bloqueio com recorrência ativa, desarquivar) em backend/src/test/java/com/gastos/category/CategoryServiceTest.java
- [ ] T066 [P] [US3] Teste de integração de `POST/PUT/DELETE /api/categories` e `/unarchive` (409 em nome duplicado e em `CATEGORY_HAS_ACTIVE_RECURRENCE`) em backend/src/test/java/com/gastos/category/CategoryControllerIT.java

### Implementation for User Story 3

- [ ] T067 [US3] Implementar `CategoryService` (criar, renomear, trocar tipo só sem lançamentos, excluir ou arquivar conforme FR-011, com bloqueio se houver recorrência ativa, remover os `budget` da categoria excluída, desarquivar; data-model.md `category.name`, `category.type`, `category.archived`) em backend/src/main/java/com/gastos/category/CategoryService.java
- [ ] T068 [US3] Implementar `POST /api/categories`, `PUT/DELETE /api/categories/{id}` e `POST /api/categories/{id}/unarchive` em backend/src/main/java/com/gastos/category/CategoryController.java
- [ ] T069 [US3] Implementar a página de categorias (listas por tipo, arquivadas separadas, criar, renomear, excluir com aviso de arquivamento ou de recorrência ativa, desarquivar) em frontend/src/pages/CategoriesPage.tsx

**Checkpoint**: US3 independente; categorias arquivadas somem do `EntryForm` (US1)

> **▶ Ponto de frontend F3**: com T067–T068 prontos, faça T069.

---

## Phase 7: User Story 4 - Orçamento mensal por categoria (Priority: P2)

**Goal**: Limites por categoria de despesa e mês, com progresso e cópia automática do mês anterior (só categorias ativas)

**Independent Test**: Definir limites em abril, lançar despesas, ver o progresso; abrir maio e ver a cópia; arquivar uma categoria e ver que ela não é copiada (spec US4)

### Tests for User Story 4

- [ ] T070 [P] [US4] Teste de integração de `BudgetService` (cópia só na primeira consulta via `budget_month`, origem = último mês com limites mesmo pulando meses, percentual arredondado para baixo, `copiedFrom` preenchido só nessa consulta, só categorias não arquivadas, meses independentes, receita → 422, limite ≤ 0 → 422, estouro > 100% sem alerta, rótulo arquivada) em backend/src/test/java/com/gastos/budget/BudgetServiceIT.java

### Implementation for User Story 4

- [ ] T071 [P] [US4] Criar as entidades `Budget` (data-model.md `budget.id`, `budget.category_id`, `budget.year_month`, `budget.limit_cents`) e `BudgetMonth` (data-model.md `budget_month.year_month`) com os repositórios em backend/src/main/java/com/gastos/budget/
- [ ] T072 [US4] Implementar `BudgetService` (consulta do mês com cópia transacional do último mês com limites, research.md R-08; definir e remover limite só de categoria `EXPENSE`; linhas com realizado, diferença e percentual; resposta `BudgetMonth` com `copiedFrom` preenchido só na consulta que fez a cópia) em backend/src/main/java/com/gastos/budget/BudgetService.java
- [ ] T073 [US4] Implementar `GET /api/budgets/{yearMonth}` e `PUT/DELETE /api/budgets/{yearMonth}/{categoryId}` em backend/src/main/java/com/gastos/budget/BudgetController.java
- [ ] T074 [P] [US4] Criar os hooks de orçamento em frontend/src/api/budgets.ts
- [ ] T075 [US4] Implementar a página de orçamento (limite editável em BRL, barra de progresso que passa de 100%, rótulo "arquivada", adicionar categoria sem limite) em frontend/src/pages/BudgetPage.tsx

**Checkpoint**: US4 independente sobre US1 (realizado vem dos lançamentos)

> **▶ Ponto de frontend F3**: com T071–T073 prontos, faça T074–T075.

---

## Phase 8: User Story 5 - Compras parceladas (Priority: P2)

**Goal**: Criar compra parcelada gerando todas as parcelas, com centavos na última e datas ajustadas ao fim do mês

**Independent Test**: R$ 100,00 em 3x a partir de 10/01 → 33,33 / 33,33 / 33,34, identificadas como 1/3, 2/3, 3/3; início em 31/01 → fevereiro no último dia (spec US5)

### Tests for User Story 5

- [ ] T076 [P] [US5] Teste unitário do `InstallmentSplitter` (100,00/3; 10,00/3; total < n centavos rejeitado; propriedade "soma = total" para valores aleatórios) em backend/src/test/java/com/gastos/series/InstallmentSplitterTest.java
- [ ] T077 [P] [US5] Teste unitário do `MonthlySchedule` (dia 31 → último dia em meses curtos e volta a 31; 29/02 em ano bissexto; virada dez → jan) em backend/src/test/java/com/gastos/series/MonthlyScheduleTest.java
- [ ] T078 [P] [US5] Teste de integração de `POST /api/installments` (parcelas criadas, categoria de receita → 422, rótulos n/N, cada parcela no relatório do seu mês) em backend/src/test/java/com/gastos/series/InstallmentControllerIT.java

### Implementation for User Story 5

- [ ] T079 [US5] Criar a entidade `Series` (data-model.md `series.id`, `series.kind`, `series.reference_day`, `series.start_period`, `series.end_period`, `series.total_installments`, `series.entry_type`, `series.description`, `series.amount_cents`, `series.category_id`, `series.payment_method`, `series.note`) e `SeriesRepository` em backend/src/main/java/com/gastos/series/
- [ ] T080 [P] [US5] Implementar o `InstallmentSplitter` (research.md R-04, com `Math.addExact`) em backend/src/main/java/com/gastos/series/InstallmentSplitter.java
- [ ] T081 [P] [US5] Implementar o `MonthlySchedule` (data do período a partir do dia de referência original; usado por parcelas e recorrências) em backend/src/main/java/com/gastos/series/MonthlySchedule.java
- [ ] T082 [US5] Implementar `InstallmentService.create` (valida `InstallmentInput`, cria o molde da série e as parcelas numa transação; data-model.md `entry.installment_number`, `series.total_installments`) em backend/src/main/java/com/gastos/series/InstallmentService.java
- [ ] T083 [US5] Implementar `POST /api/installments` em backend/src/main/java/com/gastos/series/InstallmentController.java
- [ ] T084 [US5] Incluir o modo "Parcelado" no formulário (só para despesa; total, número de parcelas, prévia das parcelas) e exibir "n/N" na lista em frontend/src/components/EntryForm.tsx e frontend/src/pages/EntriesPage.tsx

**Checkpoint**: Parcelamento funciona; edição por alcance vem na US7

> **▶ Ponto de frontend F4**: com T079–T083 prontos, faça T084.

---

## Phase 9: User Story 6 - Lançamentos recorrentes (Priority: P3)

**Goal**: Recorrências mensais geradas sem duplicar ao abrir o app, com confirmação para início no passado e encerramento manual

**Independent Test**: Dia 31 criado em janeiro e app aberto em março → fevereiro (último dia) e março (31); reabrir não duplica; início em março visto em dezembro → confirmação de 10 lançamentos (spec US6)

### Tests for User Story 6

- [ ] T085 [P] [US6] Teste unitário do `RecurrenceGenerator` com `Clock` fixo (meses faltantes, idempotência, períodos em `series_skip` ignorados, `end_period` respeitado, início futuro não gera) em backend/src/test/java/com/gastos/series/RecurrenceGeneratorTest.java
- [ ] T086 [P] [US6] Teste de integração de `/api/recurrences` (preview com contagem e datas; início passado sem `confirmed` → 409 `PAST_START_NOT_CONFIRMED`; criar; encerrar; geração na inicialização sem duplicar, protegida pelo índice único) em backend/src/test/java/com/gastos/series/RecurrenceControllerIT.java

### Implementation for User Story 6

- [ ] T087 [P] [US6] Criar a entidade `SeriesSkip` (data-model.md `series_skip.series_id`, `series_skip.period`) e o repositório em backend/src/main/java/com/gastos/series/SeriesSkip.java
- [ ] T088 [US6] Implementar o `RecurrenceGenerator.generateMissing()` (de `start_period` até o mês atual ou `end_period`, ignorando os existentes e `series_skip`, preenchendo data-model.md `entry.series_period`; research.md R-05) em backend/src/main/java/com/gastos/series/RecurrenceGenerator.java
- [ ] T089 [US6] Rodar o gerador no `ApplicationReadyEvent` antes do `ReadySignalListener` (ordem explícita) em backend/src/main/java/com/gastos/series/RecurrenceStartupRunner.java
- [ ] T090 [US6] Implementar `RecurrenceService` (listar, preview, criar com exigência de `confirmed` para início passado, encerrar definindo `series.end_period` = mês atual) em backend/src/main/java/com/gastos/series/RecurrenceService.java
- [ ] T091 [US6] Implementar `GET/POST /api/recurrences`, `POST /api/recurrences/preview` e `POST /api/recurrences/{id}/end` em backend/src/main/java/com/gastos/series/RecurrenceController.java
- [ ] T092 [P] [US6] Criar os hooks de recorrência em frontend/src/api/recurrences.ts
- [ ] T093 [US6] Implementar a página de recorrências (lista com status, criar com diálogo "Serão gerados N lançamentos (de dd/mm/aaaa a dd/mm/aaaa). Confirmar?", encerrar) em frontend/src/pages/RecurrencesPage.tsx

**Checkpoint**: Recorrências independentes de US7; a edição em massa vem a seguir

> **▶ Ponto de frontend F4**: com T087–T091 prontos, faça T092–T093.

---

## Phase 10: User Story 7 - Editar e excluir lançamentos de série (Priority: P3)

**Goal**: Edição e exclusão com alcance (só este / este e os futuros / todos), valor de parcela só em "só este", e edição do total da compra com recálculo

**Independent Test**: Série de 12 lançamentos editada e excluída com cada alcance; parcela com "todos" bloqueia o valor; total 100,00 → 120,00 vira 3 × 40,00 (spec US7)

### Tests for User Story 7

- [ ] T094 [P] [US7] Teste unitário de `SeriesEditService` para recorrência e parcelamento × THIS / THIS_AND_FUTURE / ALL × editar / excluir (futuros pela ordem na série mesmo com data editada, molde atualizado, `series_skip` gravado, recorrência encerrada, `INSTALLMENT_VALUE_SCOPE` quando o valor muda fora de THIS) em backend/src/test/java/com/gastos/series/SeriesEditServiceTest.java
- [ ] T095 [P] [US7] Teste de integração de `PUT/DELETE /api/entries/{id}?scope=` (escopo ausente em série → 422) e de `PUT /api/installments/{seriesId}/total` (recalcula todas, mantém datas) em backend/src/test/java/com/gastos/series/SeriesEditIT.java
- [ ] T096 [P] [US7] Teste de componente do `ScopeDialog` e do bloqueio do campo valor em parcela com alcance ≠ "só este" em frontend/src/components/ScopeDialog.test.tsx

### Implementation for User Story 7

- [ ] T097 [P] [US7] Criar o enum `EditScope` (THIS, THIS_AND_FUTURE, ALL) em backend/src/main/java/com/gastos/series/EditScope.java
- [ ] T098 [US7] Implementar um handler por alcance (`ThisScopeHandler`, `ThisAndFutureScopeHandler`, `AllScopeHandler`), mantendo complexidade ≤ 10 por método, e o `SeriesEditService` que os escolhe (research.md R-07) em backend/src/main/java/com/gastos/series/
- [ ] T099 [US7] Integrar o `SeriesEditService` no `EntryService.update/delete` (scope obrigatório quando `entry.series_id` não é nulo; remove anexos dos excluídos) em backend/src/main/java/com/gastos/entry/EntryService.java e no parâmetro `scope` do backend/src/main/java/com/gastos/entry/EntryController.java
- [ ] T100 [US7] Implementar `InstallmentService.changeTotal` (FR-025a: recalcula todas as parcelas com `InstallmentSplitter`, mantém datas e quantidade) e `PUT /api/installments/{seriesId}/total` em backend/src/main/java/com/gastos/series/InstallmentService.java e backend/src/main/java/com/gastos/series/InstallmentController.java
- [ ] T101 [US7] Implementar o `ScopeDialog` (só este / este e os futuros / todos) em frontend/src/components/ScopeDialog.tsx
- [ ] T102 [US7] Integrar o alcance na edição e exclusão da lista, bloquear o valor de parcela fora de "só este" e adicionar a ação "Editar total da compra" em frontend/src/pages/EntriesPage.tsx e frontend/src/components/EntryForm.tsx

**Checkpoint**: Séries completas (US5 + US6 + US7)

> **▶ Ponto de frontend F4**: com T097–T100 prontos, faça T101–T102 (e o teste T096).

---

## Phase 11: User Story 8 - Orçado x realizado (Priority: P3)

**Goal**: Relatório do mês com limite, realizado e diferença por categoria de despesa

**Independent Test**: Orçamento e despesas em abril: cada categoria orçada mostra limite, realizado e diferença; a categoria com gasto e sem limite aparece sem limite (spec US8)

### Tests for User Story 8

- [ ] T103 [P] [US8] Teste de integração de `GET /api/reports/{yearMonth}/budget-vs-actual` (com e sem limite, diferença negativa em estouro, arquivada identificada) em backend/src/test/java/com/gastos/report/BudgetVsActualIT.java

### Implementation for User Story 8

- [ ] T104 [US8] Implementar `ReportService.budgetVsActual` (LEFT JOIN de limites e gastos do mês; não dispara a cópia automática de orçamento) e o endpoint em backend/src/main/java/com/gastos/report/ReportService.java e backend/src/main/java/com/gastos/report/ReportController.java
- [ ] T105 [US8] Implementar a tabela de orçado x realizado e incluí-la no dashboard em frontend/src/components/BudgetVsActualTable.tsx e frontend/src/pages/DashboardPage.tsx

**Checkpoint**: Todas as histórias funcionam de forma independente

> **▶ Ponto de frontend F5**: com T104 pronto, faça T105.

---

## Phase 12: Polish & Cross-Cutting Concerns

**Purpose**: Desempenho, empacotamento, CI completo e validação final

- [ ] T106 [P] Teste de desempenho com 20.000 lançamentos (5 anos): summary, by-category, budget-vs-actual, lista e orçamento < 500 ms cada (SC-005), e geração de 240 recorrentes < 2 s (SC-010) em backend/src/test/java/com/gastos/report/ReportPerformanceIT.java
- [ ] T107 [P] Script que gera o JRE com `jdeps` + `jlink` (`--strip-debug --no-man-pages --no-header-files --compress`) para a plataforma atual em electron/scripts/build-jre.sh e electron/scripts/build-jre.ps1
- [ ] T108 Configurar o empacotamento final (build do frontend em `dist/`, `backend.jar` e `jre/` em `extraResources`) em electron/electron-builder.yml e electron/package.json (`npm run dist`)
- [ ] T109 Adicionar o job `desktop` com matriz `ubuntu-latest`/`windows-latest` que gera o JRE e os instaladores em .github/workflows/ci.yml
- [ ] T110 [P] Revisar logs: sem valores, descrições ou token; Swagger desligado fora do `dev`, em backend/src/main/resources/application.yml
- [ ] T111 Rodar `mvn verify` e o relatório do PMD; para cada método com complexidade > 10, adicionar `TODO(complexity-review)` e uma entrada em docs/complexity-review.md (criar a pasta `docs/` só com aprovação do desenvolvedor)
- [ ] T113 Implementar a pergunta de apagar dados no desinstalador NSIS (contracts/desktop-runtime.md §7: "não" como padrão; silencioso, atualização ou `dataDir` ilegível não apagam nada; remove só os arquivos do app) em electron/installer/uninstall.nsh, com `nsis.include` em electron/electron-builder.yml, e testar os quatro casos no Windows
- [ ] T114 [P] Documentar em README.md: restaurar uma cópia de segurança (fechar o app, copiar o backup sobre `gastos.db`, remover `gastos.db-wal` e `gastos.db-shm`), mover a pasta de dados, levar cópias para a nuvem (copiar `backups/`, que só recebe cópias antes de migrações, ou a pasta inteira com o app fechado) e apagar os dados no Linux
- [ ] T112 Por último, executar o roteiro de specs/001-controle-gastos-mvp/quickstart.md (§5 passos 1–19, §6 falhas, §7 desempenho) e registrar o resultado no fim do próprio quickstart.md

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Fase 1)**: começa já; T001 (aceite das decisões) antes de tudo
- **Foundational (Fase 2)**: depende da Fase 1 e bloqueia todas as histórias
- **Histórias (Fases 3–11)**: dependem só da Fase 2, salvo as dependências abaixo
- **Polish (Fase 12)**: depois das histórias desejadas

### User Story Dependencies

| História | Depende de | Motivo |
|----------|-----------|--------|
| US1 (P1) | Fundação | — |
| US2 (P1) | Fundação (+ US1 para ter dados pela interface) | Relatórios leem `entry`; os testes inserem dados direto |
| US9 (P1) | Fundação | O backend de falhas já está na fundação; o Electron só consome |
| US3 (P2) | Fundação | — |
| US4 (P2) | Fundação | O realizado vem de `entry`; os testes inserem dados direto |
| US5 (P2) | US1 (`Entry`, `EntryService`) | As parcelas são lançamentos |
| US6 (P3) | US5 (`Series`, `MonthlySchedule`) | Mesmo molde e cálculo de datas |
| US7 (P3) | US5 + US6 | Edita séries dos dois tipos |
| US8 (P3) | US4 (`Budget`) + US2 (`ReportService`) | Junta orçamento e relatório |

```text
Fundação ─┬─ US1 ─┬─ US2 ──────────┐
          │       └─ US5 ─ US6 ─ US7
          ├─ US9                   │
          ├─ US3                   │
          └─ US4 ──────────────── US8
```

### Within Each User Story

- Testes primeiro, falhando → entidades → repositórios → services → controllers → frontend
- Commit por tarefa ou grupo lógico (Conventional Commits), na branch `001-controle-gastos-mvp`

---

## Parallel Example: User Story 1

```text
# Testes em paralelo (arquivos distintos):
T031 EntryServiceTest.java   T032 EntryControllerIT.java
T033 AttachmentStorageTest   T034 AttachmentIT.java   T035 EntryForm.test.tsx

# Depois da entidade (T036), em paralelo:
T038 EntryDtos.java   T043 api/entries.ts + api/categories.ts   T045 AttachmentField.tsx
```

## Parallel Example: User Story 5

```text
T076 InstallmentSplitterTest   T077 MonthlyScheduleTest   T078 InstallmentControllerIT
T080 InstallmentSplitter.java  T081 MonthlySchedule.java      (após T079 Series)
```

## Parallel Example: entre histórias (após a Fundação)

```text
Dev A: US1 → US5 → US6 → US7
Dev B: US3 → US4 → US8 (após US2)
Dev C: US9 (Electron) e US2 (Relatórios)
```

---

## Implementation Strategy

### MVP First

1. Fase 1 + Fase 2
2. US1 (lançamentos) → **parar e validar** (quickstart §5, passos 2–3)
3. US2 (dashboard) → o núcleo de valor está pronto
4. US9 (desktop) → MVP utilizável como app instalado

### Ordem do rascunho (backend → frontend → Electron)

O rascunho entrega em três fases. Para seguir essa ordem sem perder a organização por história:

1. **Backend**: tarefas de backend das Fases 2–11 (T008–T026 e as tarefas `backend/` de cada história), em ordem de prioridade
2. **Frontend**: T027–T030 e as tarefas `frontend/` de cada história
3. **Electron**: Fase 5 (US9, parte `electron/`) e T107–T109

### Pontos de entrada do frontend (para quem faz o backend primeiro)

Seguindo a ordem backend → frontend, não espere o backend inteiro para começar o front. A partir dos marcos abaixo já vale implementar a tela correspondente, para ver o que está sendo construído e não trabalhar só pela API. Cada marco tem um aviso **▶ Ponto de frontend** no checkpoint da fase.

| Marco | Backend pronto | Frontend a fazer | O que dá para ver |
|-------|----------------|------------------|-------------------|
| **F1** (o mais importante) | Fundação (T008–T026) + US1 backend (T036–T042) | T027–T030 (cliente, money, datas, tokens, layout) + T043–T046 (form e lista) | O app abre com a barra lateral, lança, edita, filtra e exclui lançamentos reais |
| **F2** | US2 backend (T049–T051) | T052–T054 | Resumo do mês com números e barras |
| **F3** | US3 (T067–T068) e US4 (T071–T073) backend | T069, T074–T075 | Categorias e orçamento com barras de progresso |
| **F4** | US5, US6, US7 backend | T084, T092–T093, T101–T102 | Parcelado, recorrências e diálogo de alcance |
| **F5** | US8 backend (T104) | T105 | Orçado x realizado no Resumo |
| **F6** | — | US9 (T057–T064) | O app rodando dentro do Electron, com primeiro uso e tela de erro |

**Como rodar sem o Electron** (do F1 ao F5):

```bash
# Terminal 1: backend no perfil dev (CORS libera o Vite)
cd backend
mkdir -p /tmp/gastos-dev    # o app não cria a pasta de dados
GASTOS_SESSION_TOKEN=dev ./mvnw spring-boot:run \
  -Dspring-boot.run.profiles=dev \
  -Dspring-boot.run.arguments="--app.data-dir=/tmp/gastos-dev --server.port=8080"

# Terminal 2: frontend (lê VITE_API_URL e VITE_API_TOKEN de frontend/.env.development)
cd frontend
npm run dev    # http://127.0.0.1:5173
```

O visual de todas as telas segue [frontend-design.md](./frontend-design.md).

### Notas

- [P] = arquivos diferentes, sem dependência pendente
- Nenhuma tarefa é implementada sem a aprovação prévia do desenvolvedor (regra do projeto)
- Checklists em `checklists/` (dominio, series, dados-falhas, seguranca-nfr) devem ser revisadas antes do `/speckit-implement`, que as usa como gate
