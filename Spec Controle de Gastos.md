# Especificação: Controle de Gastos (rascunho v0.1)

> Rascunho para revisão. Itens marcados com **[PROPOSTA]** ainda precisam de decisão do desenvolvedor.

## 1. Visão geral

Aplicativo desktop de controle de gastos pessoais, simples e funcional, para um único usuário. Roda localmente (Linux e Windows), sem internet.

**Fora do MVP:** contas, carteiras e cartão de crédito; multi-moeda e múltiplos usuários; importação, exportação e backup manual; atualização automática do app; alertas e notificações.

## 2. Stack e arquitetura

| Item | Decisão |
|---|---|
| Backend | Java 21, Spring Boot 4, Maven, Spring Data JPA, Flyway |
| Banco | SQLite, em pasta escolhida pelo usuário na primeira execução |
| Frontend | React, Vite, TypeScript, Recharts. Visual definido depois, na sessão do grill me |
| Desktop | Electron, com JAR do backend e JRE embutido via jlink |
| Estrutura | Monolito em monorepo: `backend/`, `frontend/`, `electron/`, `docs/` na raiz |
| Backend em camadas | controller, service, repository (camadas clássicas) |
| API | REST com OpenAPI e Swagger UI só para consulta |
| Segurança local | API em `127.0.0.1`, porta aleatória, token por sessão |
| Idioma | UI em pt-BR, código em inglês, docs em pt-BR, só BRL |
| Plataformas | Linux (Arch) e Windows |

## 3. Modelo de dados (resumo)

- **Category:** nome, tipo (`EXPENSE` ou `INCOME`), arquivada.
- **Entry (lançamento):** data (TEXT ISO-8601), valor em centavos (INTEGER, sempre positivo), tipo, descrição, categoria, forma de pagamento, observação, caminho do anexo (opcional), `series_id` (opcional), número da parcela (só parcelado).
- **Series:** tipo (`RECURRING` ou `INSTALLMENT`), dia de referência, total de parcelas (só parcelado), ativa.
- **Budget:** categoria, ano-mês, limite em centavos. Só para categorias de despesa.
- **PaymentMethod:** lista fixa. **[PROPOSTA]** Pix, débito, crédito, dinheiro, boleto, outros.

Detalhamento completo vai para `docs/data-model.md`.

## 4. Regras de negócio

**Lançamentos**
- **RN-01** O valor é sempre positivo; o tipo (receita ou despesa) define o sinal.
- **RN-02** A descrição é obrigatória.
- **RN-03** A categoria é obrigatória e deve ser do mesmo tipo do lançamento.
- **RN-04** Data futura é permitida.
- **RN-05** Lançamentos são excluídos de verdade.

**Categorias**
- **RN-06** Vêm pré-definidas e são editáveis, com tipo despesa ou receita.
- **RN-07** Categoria com lançamentos não é excluída, é arquivada. Arquivada não aparece para novos lançamentos, mas preserva o histórico.
- **RN-08** Lista inicial **[PROPOSTA]**. Despesas: Moradia, Alimentação, Transporte, Saúde, Educação, Lazer, Assinaturas, Outros. Receitas: Salário, Rendimentos, Outros.

**Orçamento**
- **RN-09** O orçamento é por categoria de despesa e por mês (ano-mês). O limite pode mudar de mês para mês.
- **RN-10** Ao criar um mês novo, os limites do mês anterior são copiados automaticamente.
- **RN-11** Sem alertas no MVP; a tela mostra só o progresso (realizado x limite).

**Parcelamento**
- **RN-12** Uma compra parcelada gera todas as parcelas na criação. Cada parcela conta no orçamento do mês do seu vencimento.
- **RN-13** A diferença de centavos vai para a última parcela (100,00 em 3x = 33,33 + 33,33 + 33,34).

**Recorrência**
- **RN-14** Só frequência mensal, sem data de término. O usuário pode encerrar manualmente.
- **RN-15** Ao abrir o app, gera os lançamentos recorrentes que faltam até o mês atual, sem duplicar (idempotente).
- **RN-16** Se o dia não existe no mês (31, ou 29/02), usa o último dia do mês.

**Séries**
- **RN-17** Ao editar ou excluir um lançamento de série, o app pergunta: só este, este e os futuros, ou todos.

**Relatórios**
- **RN-18** Incluem tudo do mês, mesmo lançamentos com data futura.
- **RN-19** MVP: resumo mensal (receitas, despesas, saldo), gastos por categoria, orçado x realizado.

**Anexos**
- **RN-20** O arquivo fica numa pasta ao lado do SQLite; o caminho fica no banco.

**Falhas**
- **RN-21** Antes de cada migração Flyway, backup automático do SQLite.
- **RN-22** Pasta de dados inacessível, banco corrompido ou migração falha: tela de erro clara, sem alterar nada.

### Cenários principais (Given/When/Then)

**RN-13 Parcelamento**
- Given uma compra de 100,00 em 3 parcelas, a partir de 10/01
- When ela é criada
- Then existem 3 lançamentos (10/01, 10/02, 10/03) de 33,33, 33,33 e 33,34

**RN-15 e RN-16 Recorrência**
- Given uma recorrência mensal no dia 31 criada em janeiro, e o app aberto pela primeira vez em março
- When o app inicia
- Then são gerados fevereiro (dia 28 ou 29) e março (dia 31), sem duplicar nenhum já existente

**RN-17 Edição de série**
- Given uma série de 12 lançamentos
- When o usuário edita o 5º e escolhe "este e os futuros"
- Then os lançamentos 1 a 4 ficam inalterados e os 5 a 12 recebem a alteração

**RN-07 Arquivamento**
- Given uma categoria com lançamentos
- When o usuário tenta excluí-la
- Then ela é arquivada e os lançamentos permanecem

## 5. Telas do MVP

1. Dashboard do mês (resumo e gráficos).
2. Lista de lançamentos, com filtro por mês e categoria.
3. Orçamento do mês (limites e progresso).
4. Categorias e recorrências (gerenciar).

Visual e layout serão definidos na sessão do grill me.

## 6. Qualidade e fluxo de trabalho

- **Cobertura:** backend 80% de line e branch coverage, com quality gate no build (JaCoCo). Frontend com meta de 60% a 80%, sem gate.
- **Testes:** unitários e de integração no backend (`SpringBootTest` com SQLite).
- **Ferramentas:** JaCoCo, Checkstyle e PMD no Maven e no GitHub Actions.
- **Complexidade ciclomática:**
  - Acima de 10 por método: marcar com `TODO(complexity-review)` e registrar em `docs/complexity-review.md`. Só é commitado após análise e aceite do desenvolvedor.
  - Acima de 15: refatorar antes de enviar para análise.
- **Aprovação:** nenhuma implementação, arquivo ou mudança sem aprovação prévia do desenvolvedor, por arquivo ou mudança. Toda documentação passa por ele antes de ser escrita.
- **Git:** Conventional Commits, uma branch por feature.
- **Docs:** `spec.md`, `adr/`, `complexity-review.md`, `data-model.md`.

## 7. Fases de entrega

1. **Backend completo:** esqueleto e Flyway, categorias, lançamentos, orçamento, séries (recorrência e parcelas), relatórios, tudo coberto por testes.
2. **Frontend React:** telas do MVP consumindo a API.
3. **Electron:** empacotamento com JRE embutido, seleção da pasta de dados, token e porta aleatória.

## 8. Pontos em aberto

- Confirmar as listas **[PROPOSTA]** de categorias e formas de pagamento.
- Definir visual e layout do frontend (sessão do grill me).
- Definir o que acontece com o orçamento de uma categoria arquivada.
- Definir tamanho máximo e tipos de arquivo aceitos nos anexos.

---

## Anexo: bloco sugerido para o CLAUDE.md do projeto

```markdown
# Regras de trabalho (Controle de Gastos)

- Stack: Java 21, Spring Boot 4, Maven, JPA, Flyway, SQLite; React + Vite + TS; Electron. Monorepo: backend/, frontend/, electron/, docs/.
- Nada é implementado, criado ou alterado sem aprovação prévia do desenvolvedor, por arquivo ou mudança. Pergunte antes de qualquer direcionamento novo.
- Toda documentação e todo o caminho dela passam primeiro pelo desenvolvedor.
- Cobertura do backend: 80% de line e branch, com quality gate. Frontend: 60% a 80%, sem gate.
- Complexidade ciclomática > 10 por método: marcar com `TODO(complexity-review)`, registrar em docs/complexity-review.md e só commitar quando o desenvolvedor analisar e aceitar. > 15: refatorar antes.
- Dinheiro sempre em centavos (Long/INTEGER). Código em inglês, UI e docs em pt-BR.
- Commits: Conventional Commits, uma branch por feature.
- A especificação de referência está em docs/spec.md.
```
