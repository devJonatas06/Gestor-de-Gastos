# Controle de Gastos Constitution

App desktop pessoal, local, de um usuário e sem login. MUST indica regra obrigatória; SHOULD indica
regra que só pode ser quebrada com motivo registrado.

## Core Principles

### I. Exatidão Financeira (NON-NEGOTIABLE)

- Dinheiro MUST ser centavos inteiros: `long` em Java, `INTEGER` no SQLite e inteiro no JSON.
  `double`, `float`, `REAL` e `parseFloat` MUST NOT ser usados em valores.
- O valor MUST ser sempre positivo; o tipo (`EXPENSE` ou `INCOME`) define o sentido.
- Dividir um total MUST NOT criar nem perder centavos. O resto vai para a última parcela.
- Cada regra financeira MUST existir em um só lugar no backend. O frontend exibe o que a API calcula.
  Única exceção: a prévia de parcelas no formulário, testada com os mesmos casos do backend.
- Datas de calendário MUST ser `LocalDate` e `YYYY-MM-DD`, sem fuso; meses MUST ser `YYYY-MM`.
- O código MUST obter a data atual de um `Clock` injetado.
- A geração de recorrências MUST ser idempotente, garantida por índice único, e MUST NOT ocorrer
  em um `GET`.
- Na dúvida se um defeito afeta dinheiro, ele MUST ser tratado como bloqueante.

**Motivo**: um app de gastos que erra um centavo ou um mês perde a utilidade.

### II. Dados do Usuário Intactos (NON-NEGOTIABLE)

- O schema MUST mudar só por migração Flyway, com `ddl-auto=validate`. Migração já aplicada MUST NOT
  ser editada.
- Uma cópia de segurança MUST ser criada antes de migrar um banco existente. Se ela falhar, a
  migração MUST ser cancelada.
- Falha na inicialização MUST NOT alterar dados e MUST mostrar uma mensagem clara em pt-BR.
- Operações com vários registros MUST rodar em uma única transação.
- `PRAGMA foreign_keys=ON` MUST valer em toda conexão, e restrições MUST NOT ser removidas para
  contornar um erro.
- Os dados MUST NOT ser apagados sem ação explícita do usuário, inclusive na desinstalação.

**Motivo**: os dados existem só no computador do usuário; não há servidor para recuperá-los.

### III. Isolamento Local (NON-NEGOTIABLE)

- A API MUST escutar só em `127.0.0.1`. No app empacotado, a porta MUST ser aleatória.
- Toda rota `/api/**` MUST exigir o token da execução, comparado em tempo constante. O token
  MUST NOT aparecer em argumento de processo, URL, log ou armazenamento do navegador.
- O CORS MUST aceitar só `app://gastos` e, no perfil `dev`, `http://127.0.0.1:5173`. As origens `*`
  e `null` são proibidas.
- O Electron MUST usar `contextIsolation`, `sandbox` e `webSecurity`, sem `nodeIntegration`. O
  preload MUST expor só as funções do contrato, e os handlers de IPC MUST validar o remetente.
- Logs MUST NOT conter valores, descrições, nomes de categorias ou de anexos, nem o token.
- Banco, cópias de segurança, logs e segredos MUST ficar fora do Git. Dados de teste MUST ser
  sintéticos.
- O app MUST funcionar sem internet e MUST NOT enviar dados para fora do computador.
- Swagger MUST ficar desligado fora do perfil `dev`.

**Motivo**: a ausência de login só é segura enquanto o app for inacessível a terceiros.

### IV. Testes Que Protegem

- Os testes de uma tarefa MUST ser escritos antes da implementação e falhar antes dela.
- O backend MUST manter cobertura de linha e de branch ≥ 80%, com gate no `mvnw verify`. O frontend
  tem meta de 60% a 80%, sem gate.
- O núcleo financeiro MUST ter testes sem Spring, com `Clock` fixo e casos de borda: resto da
  divisão, valor mínimo, fim de mês, ano bissexto e virada de ano.
- Testes de integração MUST usar SQLite em arquivo temporário e as migrações reais.
- Cada bug corrigido MUST ganhar um teste que falha sem a correção.
- Testes MUST NOT ser desativados ou ajustados a um comportamento errado para o build passar.

**Motivo**: cobertura é pista, não prova; o teste precisa falhar quando a regra some.

### V. Arquitetura Proporcional

- O backend MUST ser organizado por funcionalidade, com camadas controller, service e repository.
- Cálculos financeiros MUST ficar em classes puras, sem Spring, JPA ou JSON.
- Transações MUST ficar no service. Entidades MUST NOT sair pela API; a borda usa DTOs.
- Só o backend MUST acessar o SQLite. O Electron cuida do ciclo de vida, e o frontend fala por HTTP.
- `contracts/openapi.yaml` MUST ser a fonte do contrato, e os tipos do frontend MUST ser gerados dele.
- Relatórios MUST agregar no banco, não em listas carregadas na memória.
- Abstração, cache ou dependência nova MUST ter necessidade demonstrada. Mensageria, microserviços,
  CQRS, multiusuário e i18n estão fora do escopo.

**Motivo**: um app pessoal precisa de poucas fronteiras claras, não de estrutura corporativa.

## Restrições Técnicas

| Área | Regra |
|------|-------|
| Backend | Java 21, Spring Boot 4, Maven, JPA, Flyway, SQLite |
| Frontend | React, Vite, TypeScript e CSS Modules, sem biblioteca de componentes ou de gráficos |
| Desktop | Electron com JRE embutido; Linux e Windows, x64 |
| Idioma | Código em inglês; interface e documentação em pt-BR |
| Moeda | Só real (BRL) |
| Erros da API | `ProblemDetail` com `code` e mensagem em pt-BR, sem stack trace nem SQL; validação responde 422 |
| Dependências | Versões fixas e lockfile no Git; todo pacote novo tem nome e origem conferidos |

Login, acesso por rede, sincronização na nuvem, outro usuário ou outra moeda mudam as premissas
deste documento e exigem emenda antes do código.

## Fluxo de Trabalho e Qualidade

- **Aprovação**: nenhuma implementação ou documentação MUST ser feita sem aprovação do desenvolvedor.
  Aprovar uma fase do `tasks.md` cobre as tarefas dela; o que sair delas precisa de novo ok.
- **Spec primeiro**: o código MUST corresponder à spec. Ambiguidade MUST ser perguntada ou
  registrada, nunca resolvida em silêncio.
- **Complexidade ciclomática**: método acima de 10 MUST ter `TODO(complexity-review)` e entrada em
  `docs/complexity-review.md`, e só entra em commit após aceite do desenvolvedor. Acima de 15, MUST
  ser refatorado.
- **Code review**: cada fase MUST passar pela skill `code-review-gastos` antes do merge. Achado
  bloqueante MUST ser corrigido; achado importante MUST ser corrigido ou justificado.
- **Evidência**: "testes passam" só MUST ser afirmado depois de rodá-los. O que não foi verificado
  MUST ser declarado.
- **Git**: Conventional Commits, uma branch por feature e uma intenção por commit.

## Governance

- Esta constituição prevalece sobre os demais documentos e sobre a skill de review. Se a skill
  divergir em versão, framework ou escopo, valem este documento e a spec.
- **Emendas**: toda mudança MUST ser proposta com motivo e impacto, aprovada pelo desenvolvedor e
  registrada com nova versão e data.
- **Versionamento**: MAJOR remove ou redefine princípio; MINOR acrescenta princípio, seção ou regra;
  PATCH corrige texto sem mudar o sentido.
- **Conformidade**: todo plano MUST preencher o Constitution Check, e todo code review MUST conferir
  os princípios. Exceções MUST ser justificadas em Complexity Tracking, no plano. Os princípios
  marcados como NON-NEGOTIABLE não admitem exceção.

**Version**: 1.0.0 | **Ratified**: 2026-12-28 | **Last Amended**: 2026-12-28
