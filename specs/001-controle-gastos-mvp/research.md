# Pesquisa e decisões técnicas: Controle de Gastos (MVP)

**Data**: 2026-12-19 | **Spec**: [spec.md](./spec.md) | **Plano**: [plan.md](./plan.md)

Cada item segue o formato: decisão, motivo e alternativas consideradas. A stack base vem do rascunho `Spec Controle de Gastos.md` (seção 2). Os itens marcados com **[CONFIRMAR]** são decisões de comportamento tomadas aqui por falta de definição na spec e precisam do aceite do desenvolvedor.

---

## R-01 Stack do backend

- **Decisão**: Java 21, Spring Boot 4.0.x, Maven, Spring Web MVC, Spring Data JPA (Hibernate 7), Flyway, Bean Validation, springdoc-openapi 3.x (Swagger UI apenas em perfil `dev`).
- **Motivo**: definido no rascunho. A versão 3.x do springdoc é a linha compatível com Spring Boot 4. **Java 21 (LTS)** substituiu o Java 25 por decisão do desenvolvedor em 2026-12-19; o Spring Boot 4 exige Java 17+, e Hibernate 7, PMD, JaCoCo e jlink suportam 21.
- **Alternativas**: jOOQ ou JDBC puro no lugar de JPA. Seriam mais diretos para os relatórios, mas foram descartados porque o rascunho fixa JPA. Os relatórios usarão consultas JPQL de agregação (ver R-09).

## R-02 SQLite com JPA e Flyway

- **Decisão**: driver `org.xerial:sqlite-jdbc` e dialeto `org.hibernate.community.dialect.SQLiteDialect` (`hibernate-community-dialects`). Pool Hikari com `maximumPoolSize=1`. Na abertura da conexão, `PRAGMA foreign_keys=ON`, `journal_mode=WAL` e `busy_timeout=5000`. `ddl-auto=validate`: o schema é sempre do Flyway.
- **Motivo**: o SQLite aceita um escritor por vez, e uma conexão só elimina `SQLITE_BUSY` num app de um usuário. `foreign_keys` vem desligado por padrão no SQLite e precisa ser ativado. Com WAL, as leituras não bloqueiam a escrita.
- **Alternativas**: H2 em arquivo. Descartado porque o rascunho fixa SQLite, que tem formato de arquivo estável e portável.

## R-03 Dinheiro e datas no banco

- **Decisão**: valores em `INTEGER` (centavos) mapeados para `long` em Java, nunca `double`/`BigDecimal` no domínio. Datas em `TEXT` ISO-8601 (`YYYY-MM-DD`), mapeadas para `LocalDate` por um `AttributeConverter`. Ano-mês em `TEXT` `YYYY-MM`, mapeado para `YearMonth`. Os totais são somados em `long`, e o código de geração verifica overflow com `Math.addExact`.
- **Motivo**: FR-003 e SC-002 exigem exatidão ao centavo. Datas ISO em texto ordenam corretamente e permitem filtrar por faixa (`date >= '2026-03-01' AND date < '2026-04-01'`) usando índice.
- **Alternativas**: `REAL` para valores (descartado, perde precisão) e epoch em `INTEGER` para datas (descartado, ilegível e com risco de fuso).

## R-04 Divisão de parcelas

- **Decisão**: `base = total / n` (divisão inteira) e `última = total - base * (n - 1)`. Se `total < n` centavos, a compra é rejeitada (nenhuma parcela pode valer zero). Vencimentos: parcela `i` em `primeira.plusMonths(i)` com ajuste para o último dia do mês, sempre a partir do dia de referência original (evita "deriva" 31 → 28 → 28).
- **Motivo**: RN-13 e FR-020. `LocalDate.plusMonths` já ajusta para o último dia, mas calcular sempre a partir da data original garante voltar ao dia 31 nos meses que o têm.
- **Alternativas**: distribuir os centavos entre as primeiras parcelas. Descartado porque a spec manda o resto para a última.

## R-05 Recorrência idempotente

- **Decisão**: cada lançamento gerado por recorrência guarda `series_period` (`YYYY-MM`). Há um índice único em `(series_id, series_period)`. A geração roda (1) ao iniciar o backend (`ApplicationReadyEvent`) e (2) ao criar uma recorrência, sempre numa transação que insere só os períodos ausentes entre `start_period` e o mês atual (ou até `end_period`, se encerrada).
- **Motivo**: FR-023/SC-004. O índice único garante "nunca duplicar" mesmo com bug ou execução repetida. O app sobe uma vez por sessão, então "ao abrir o app" coincide com o início do backend.
- **Alternativas**: guardar só "último mês gerado" na série. Descartado porque um lançamento excluído com "só este" seria regerado ou, ao contrário, um mês pulado não seria detectado. Com período por lançamento, a exclusão de "só este" grava um registro de exclusão (ver R-07).

## R-06 Modelo de série (template)

- **Decisão**: a tabela `series` guarda o "molde" dos lançamentos futuros: tipo (`RECURRING`/`INSTALLMENT`), dia de referência, período inicial, período final (encerramento), total de parcelas, tipo do lançamento, descrição, valor (só recorrente), categoria, forma de pagamento e observação. Editar com "este e os futuros" ou "todos" atualiza também o molde.
- **Motivo**: a spec define que editar "este e os futuros" numa recorrência vale para os lançamentos gerados depois. Sem molde, a geração não saberia os valores novos.
- **Alternativas**: copiar do último lançamento gerado. Descartado porque fica frágil se o último for editado com "só este".

## R-07 Edição e exclusão por alcance

- **Decisão**:
  - `THIS`: altera ou exclui só o lançamento. Em recorrência, excluir "só este" grava o período em `series_skip(series_id, period)` para a geração não recriá-lo.
  - `THIS_AND_FUTURE`: aplica ao lançamento e aos seguintes na ordem da série (`installment_number` ou `series_period`, não `date`) e atualiza o molde. Excluir encerra a recorrência (`end_period` = mês anterior) ou, em parcelamento, remove as parcelas restantes.
  - `ALL`: aplica a toda a série e ao molde. Excluir remove a série e os lançamentos (e os anexos).
  - Valor de parcela: só com `THIS` (FR-025). O total muda por `PUT /api/installments/{seriesId}/total` (FR-025a), que recalcula todas as parcelas com R-04.
- **[CONFIRMAR] Data em edição de série**: com `THIS_AND_FUTURE`/`ALL`, a data não é editável lançamento a lançamento; mudar o **dia** de vencimento altera o dia de referência e recalcula as datas dos afetados. Com `THIS`, a data é livre.
- **[CONFIRMAR] Numeração após exclusão parcial de parcelas**: parcelas restantes mantêm o rótulo original (ex.: "1/10, 2/10, 3/10" após excluir 4 a 10).

## R-08 Cópia automática do orçamento

- **Decisão**: a tabela `budget_month(year_month)` marca os meses já "inicializados". No primeiro `GET /api/budgets/{yearMonth}` de um mês sem marca, numa transação: copia os limites do último mês anterior que tenha limites (`MAX(year_month) < mês` em `budget`), apenas de categorias não arquivadas (FR-015/FR-019) e grava a marca.
- **Motivo**: sem a marca, um mês em que o usuário removeu todos os limites seria "re-copiado" a cada acesso.
- **Alternativas**: copiar por job na virada do mês. Descartado porque o app pode ficar fechado, e a cópia sob demanda é determinística e testável.

## R-09 Relatórios

- **Decisão**: consultas de agregação com `SUM`/`GROUP BY` por faixa de datas do mês, usando os índices `entry(date)` e `entry(category_id, date)`. Orçado x realizado = `LEFT JOIN` entre categorias de despesa com limite ou com gasto no mês.
- **Motivo**: SC-005 (menos de 2 s com cerca de 20 mil registros). SQLite agrega isso em milissegundos com índice.

## R-10 Anexos

- **Decisão**: upload `multipart/form-data` limitado a 10 MB (`spring.servlet.multipart.max-file-size=10MB`). O tipo é validado pelo conteúdo (assinatura: `%PDF`, `FF D8 FF`, `89 50 4E 47`), não só pela extensão. O arquivo é salvo em `<dataDir>/attachments/<uuid>.<ext>`, e o banco guarda o caminho **relativo**. A remoção do arquivo acontece após o commit (`TransactionSynchronization.afterCommit`). O download é servido pelo backend com `Content-Disposition`.
- **Motivo**: FR-029 a FR-031 e a decisão Q2. O caminho relativo mantém a pasta de dados portátil, e a validação por assinatura bloqueia arquivos renomeados.
- **Alternativas**: BLOB no SQLite. Descartado porque o rascunho define a pasta ao lado do banco e porque incharia o banco e os backups.

## R-11 Backup antes da migração e tela de erro

- **Decisão**: um `FlywayMigrationStrategy` customizado chama `flyway.info().pending()`. Se houver migrações pendentes e o banco já existir, executa `VACUUM INTO '<dataDir>/backups/gastos-<timestamp>-v<versão>.db'` e só depois `migrate()`. Antes do contexto Spring, o `main` verifica: (1) a pasta existe e aceita leitura/escrita; (2) `PRAGMA integrity_check` = `ok` (se o banco existir). Qualquer falha encerra o processo **sem escrever nada**, com um código de saída e uma linha JSON em stderr (ver [contracts/desktop-runtime.md](./contracts/desktop-runtime.md)). O Electron mostra a tela de erro em pt-BR.
- **Motivo**: RN-21/RN-22, FR-035/FR-036 e SC-006. `VACUUM INTO` gera uma cópia consistente mesmo com WAL. Migrações Flyway no SQLite rodam em transação, então uma falha faz rollback, e o backup é a segunda rede de proteção.

## R-12 Segurança local

- **Decisão**: o backend escuta em `127.0.0.1` com `server.port=0` (porta aleatória) e informa a porta real ao Electron por stdout. O Electron gera um token aleatório de 32 bytes por sessão e o passa por variável de ambiente. Um filtro exige o header `X-Session-Token` em `/api/**` (comparação em tempo constante). CORS fica restrito à origem do app: `app://gastos` (protocolo registrado pelo Electron, R-14) e, só no perfil `dev`, `http://127.0.0.1:5173` (Vite), para desenvolver o frontend contra o backend real. Swagger desligado fora do perfil `dev`.
- **Motivo**: FR-034. Impede o acesso de outras máquinas (bind em loopback) e de outros processos/sites locais (token desconhecido).

## R-13 Frontend

- **Decisão**: React 19 + Vite + TypeScript, CSS Modules com tokens próprios (sem biblioteca de componentes nem de gráficos; as barras do dashboard são CSS), React Router em modo hash (funciona carregado do disco), TanStack Query para cache e invalidação, Vitest + Testing Library. Formatação com `Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })`. A entrada de valores é convertida para centavos inteiros sem passar por `float`.
- **Motivo**: definido no rascunho. O modo hash evita configurar servidor para rotas.
- **Atualização (2026-12-28)**: o Recharts saiu e o visual foi definido no grill me; ver [frontend-design.md](./frontend-design.md) (D04, D19).
- **Atenção**: a descrição da skill `code-review-gastos` menciona **Next.js em export estático**, mas o rascunho define **Vite**. Este plano segue o rascunho. Se o correto for Next.js, R-13 e a estrutura do `frontend/` mudam.

## R-14 Desktop e empacotamento

- **Decisão**: Electron com `contextIsolation: true`, `nodeIntegration: false` e um preload que expõe só `getApiConfig()` (URL base e token) e `chooseDataDir()`. O frontend é servido por um protocolo próprio `app://gastos` (`protocol.handle`), que dá ao app uma origem fixa para o CORS em vez de `file://` (origem `null`). Janela com mínimo de 1024×640 (frontend-design.md D10). A pasta de dados escolhida fica em `app.getPath('userData')/config.json`. O JRE é gerado por `jlink` (módulos via `jdeps`) por plataforma e empacotado com o JAR com electron-builder: AppImage no Linux, NSIS no Windows. Os builds de cada sistema rodam em GitHub Actions com matriz `ubuntu-latest`/`windows-latest`.
- **Motivo**: definido no rascunho. O `jlink` não faz cross-compile de JRE, por isso a matriz de CI.

## R-15 Qualidade

- **Decisão**: JaCoCo com regra `LINE` e `BRANCH` ≥ 0,80 no `verify` (gate). Checkstyle e PMD com a regra `CyclomaticComplexity` (relatar > 10; falhar > 15). Frontend: cobertura v8 do Vitest com meta de 60–80%, sem gate. Testes de integração com `@SpringBootTest` sobre um SQLite em pasta temporária (`@TempDir`), sem banco em memória, para exercitar o arquivo real, o Flyway e o backup.
- **Motivo**: seção 6 do rascunho.

## Decisões pendentes de aceite

Todas aceitas pelo desenvolvedor em 2026-12-19 (T001).

| Item | Proposta | Status |
|------|----------|--------|
| R-07 data em edição de série | Data editável só com "só este"; com outros alcances, muda-se o dia de referência | ✅ Aceita |
| R-07 rótulo após exclusão parcial | Mantém "n/N" original | ✅ Aceita |
| R-13 framework do frontend | Vite (rascunho) em vez de Next.js (descrição da skill de review) | ✅ Aceita (Vite) |
| Nome de categoria | Único por tipo, sem diferenciar maiúsculas/minúsculas | ✅ Aceita |

## R-16 Decisões da revisão das checklists

Aceitas pelo desenvolvedor em 2026-12-28. As regras estão na spec; aqui ficam os motivos técnicos.

| Tema | Decisão | Motivo |
|------|---------|--------|
| Falta de espaço | Falha de gravação faz rollback e responde `STORAGE_FAILURE` (507); no backup, `BACKUP_FAILED`, com o arquivo parcial removido | Nenhum dado fica pela metade (FR-040) |
| Queda do backend | O Electron observa a saída do processo depois do `GASTOS_READY` e abre a tela de erro com `BACKEND_STOPPED`; tentar novamente gera porta e token novos | Reaproveita a tela de erro (FR-038) |
| Banco mais novo que o app | `DATABASE_NEWER_THAN_APP` (saída 15), antes de backup e migração | O Flyway ignora migrações futuras por padrão, e a versão antiga gravaria num schema que não conhece |
| Janela única | `requestSingleInstanceLock()` no Electron | Dois backends na mesma pasta disputariam o SQLite |
| Pasta sincronizada | Desaconselhada na tela de primeiro uso | Copiar o `.db` sem o `-wal` com o app aberto pode corromper os dados |
| Categoria com recorrência ativa | `409 CATEGORY_HAS_ACTIVE_RECURRENCE` | Mantém a regra de que arquivada não recebe lançamentos (FR-011) |
| Percentual | `actual * 100 / limit` em divisão inteira de `long` | Arredonda para baixo sem ponto flutuante (FR-016) |
| Desinstalação | Pergunta no desinstalador NSIS, com "não" como padrão; apaga só `gastos.db*`, `attachments/` e `backups/` | A pasta escolhida pode ter outros arquivos do usuário (FR-042). O AppImage não tem desinstalador |
| Criptografia | Nenhuma no app | Exigiria gerenciar uma chave; perdê-la seria perder os dados |
