# Quickstart: validação do Controle de Gastos (MVP)

Guia para provar, de ponta a ponta, que a feature funciona. Detalhes de dados e API ficam em [data-model.md](./data-model.md), [contracts/openapi.yaml](./contracts/openapi.yaml) e [contracts/desktop-runtime.md](./contracts/desktop-runtime.md).

## Pré-requisitos

- JDK 21 (o Maven vem pelo wrapper `backend/mvnw`)
- Node.js 26 LTS e npm (mesma versão do CI)
- Linux (Arch) ou Windows 10/11

## 1. Backend: build, testes e gates

```bash
cd backend
./mvnw verify                 # testes unitários + integração, JaCoCo (≥ 80% line/branch), Checkstyle, PMD
```

**Esperado**: `BUILD SUCCESS`. O relatório fica em `backend/target/site/jacoco/index.html`. O build falha se a cobertura ficar abaixo de 80% ou se algum método passar de complexidade 15.

## 2. Backend isolado (modo dev, com Swagger)

```bash
cd backend
mkdir -p /tmp/gastos-dev    # o app não cria a pasta de dados
GASTOS_SESSION_TOKEN=dev ./mvnw spring-boot:run \
  -Dspring-boot.run.profiles=dev \
  -Dspring-boot.run.arguments="--app.data-dir=/tmp/gastos-dev --server.port=8080"
```

- Swagger UI: `http://127.0.0.1:8080/swagger-ui.html`
- Teste rápido: `curl -H 'X-Session-Token: dev' http://127.0.0.1:8080/api/categories` → 11 categorias iniciais.
- Sem o header → `401`.

## 3. Frontend

```bash
cd frontend
npm ci
npm test -- --coverage     # Vitest; meta 60–80%, sem gate
npm run dev                # usa VITE_API_URL e VITE_API_TOKEN do .env.development
```

## 4. App desktop

```bash
cd electron
npm ci
npm run dev                # sobe backend + frontend dentro do Electron
npm run dist               # gera AppImage (Linux) ou instalador NSIS (Windows) com JRE embutido
```

## 5. Roteiro de validação manual

Use uma pasta de dados nova a cada rodada.

| # | Passo | Resultado esperado | Requisito |
|---|-------|--------------------|-----------|
| 1 | Abrir o app pela primeira vez | Pede a pasta de dados; depois mostra o dashboard vazio | FR-033 |
| 2 | Lançar despesa R$ 45,90 "Mercado" em Alimentação | Aparece na lista; dashboard mostra despesas R$ 45,90 | US1, FR-028 |
| 3 | Tentar salvar sem descrição / valor 0 / categoria de receita | Não salva; campo indicado | FR-002, FR-004 |
| 4 | Lançar receita R$ 5.000,00 e despesas até R$ 3.200,50 | Saldo R$ 1.799,50 | US2 |
| 5 | Parcelar R$ 100,00 em 3x a partir de 10/01 | 33,33 / 33,33 / 33,34 em 10/01, 10/02, 10/03 | FR-018, FR-020 |
| 6 | Editar a parcela 2 com "todos" | Campo valor bloqueado | FR-025 |
| 7 | Alterar total da compra para R$ 120,00 | 3 × R$ 40,00 | FR-025a |
| 8 | Criar recorrência com início no dia 31 de 3 meses atrás | Confirmação mostra 4 lançamentos; meses curtos no último dia | FR-022, FR-024 |
| 9 | Fechar e reabrir o app 2 vezes | Nenhum lançamento recorrente duplicado | FR-023, SC-004 |
| 10 | Definir limite R$ 800,00 em Alimentação; abrir o mês seguinte | Limite copiado | FR-015 |
| 11 | Arquivar categoria com limite e abrir um mês novo | Não copiada; limite antigo com rótulo "arquivada" | FR-019 |
| 12 | Anexar PNG de 2 MB, depois PDF de 12 MB e um .exe renomeado para .pdf | 1º aceito; 2º e 3º recusados com motivo | FR-030 |
| 13 | Excluir lançamento com anexo | Arquivo some de `attachments/` | FR-031 |
| 14 | Desconectar a internet e repetir 2–4 | Tudo funciona | SC-007 |
| 15 | Definir limites, pular um mês e abrir o seguinte | Limites copiados do último mês com limites | FR-015 |
| 16 | Excluir uma categoria com recorrência ativa | Bloqueado, com o motivo | FR-011 |
| 17 | Lançar R$ 10.000.000,00 | Recusado, com o valor máximo | FR-002 |
| 18 | Escolher receita no formulário | O modo "Parcelado" não aparece | FR-018 |
| 19 | Windows: desinstalar e responder "Não"; reinstalar, desinstalar e responder "Sim" | "Não" mantém tudo; "Sim" apaga só os arquivos do app | FR-042 |

## 6. Cenários de falha

| Simulação | Como | Esperado |
|-----------|------|----------|
| Pasta sem permissão | `chmod 000 <dataDir>` | Tela "Sem permissão…"; nada criado |
| Banco corrompido | sobrescrever os primeiros bytes de `gastos.db` | Tela "arquivo danificado"; arquivo inalterado (comparar hash antes/depois) |
| Backend cai em uso | encerrar o processo Java com o app aberto | Tela "O app parou de responder"; "Tentar novamente" volta ao normal |
| Banco mais novo | inserir em `flyway_schema_history` uma versão que o app não conhece | Tela "versão mais nova do app"; arquivo inalterado |
| Segunda janela | abrir o app de novo com ele aberto | A janela existente vem para a frente; um só processo Java |
| Migração com falha | build de teste com `V99__broken.sql` | Backup criado em `backups/`; tela de erro; `gastos.db` igual ao backup |
| Acesso externo | `curl http://<ip-da-máquina>:<porta>/api/health` de outra máquina | Conexão recusada |
| Acesso local sem token | `curl http://127.0.0.1:<porta>/api/categories` | `401` |

## 7. Desempenho

O teste de integração `ReportPerformanceIT` popula 20.000 lançamentos (5 anos) e mede o resumo, a lista por categoria e o orçado x realizado de um mês. **Esperado**: cada um em menos de 500 ms no backend, o que dá folga para os 2 s do SC-005 nas telas.

No app empacotado, medir também a abertura (< 10 s, SC-009) e a geração de 240 lançamentos recorrentes (< 2 s, SC-010). Anotar processador, memória e tipo de disco junto do resultado.
