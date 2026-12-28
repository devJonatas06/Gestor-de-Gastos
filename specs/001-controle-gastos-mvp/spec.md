# Feature Specification: Controle de Gastos (MVP)

**Feature Branch**: `001-controle-gastos-mvp`

**Created**: 2026-12-18

**Status**: Draft

**Input**: User description: "Com base no arquivo 'Spec Controle de Gastos.md': aplicativo desktop de controle de gastos pessoais, simples e funcional, para um único usuário, rodando localmente (Linux e Windows) sem internet. Inclui lançamentos, categorias, orçamento mensal, parcelamento, recorrência, edição/exclusão de série, relatórios mensais, anexos, backup antes de migração e tela de erro clara em falhas."

## Clarifications

### Session 2026-12-19

- Q: O que deve acontecer com o orçamento de uma categoria de despesa quando ela é arquivada? → A: Os limites já existentes (meses passados, mês atual e meses futuros já abertos) são mantidos; a categoria deixa de ser copiada para meses novos.
- Q: Quais tipos de arquivo e qual tamanho máximo o app deve aceitar como anexo? → A: PDF, JPG e PNG, até 10 MB por arquivo.
- Q: A lista de formas de pagamento deve ser fixa ou editável pelo usuário? → A: Fixa: Pix, débito, crédito, dinheiro, boleto, outros.
- Q: Se o usuário criar uma recorrência com data de início no passado, o app deve gerar os lançamentos dos meses que já passaram? → A: Sim, mas antes mostra quantos lançamentos serão gerados e pede confirmação.
- Q: Ao editar o valor de uma parcela escolhendo "este e os futuros" ou "todos", o que deve acontecer com as parcelas? → A: O valor de uma parcela só pode ser editado com "só este"; para mudar o valor, o usuário edita o valor total da compra e as parcelas são recalculadas.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Registrar receitas e despesas (Priority: P1)

O usuário registra cada receita ou despesa informando data, valor, tipo, descrição, categoria e forma de pagamento (e, opcionalmente, observação e anexo). Depois consulta a lista de lançamentos de um mês, filtra por categoria, edita ou exclui lançamentos.

**Why this priority**: Sem lançamentos não existe controle de gastos; é o núcleo de valor e base de todas as outras funções.

**Independent Test**: Criar, listar, filtrar, editar e excluir lançamentos em um mês, sem usar orçamento, séries ou relatórios.

**Acceptance Scenarios**:

1. **Given** uma categoria de despesa "Alimentação", **When** o usuário registra uma despesa de R$ 45,90 com descrição "Mercado", **Then** o lançamento aparece na lista do mês com valor R$ 45,90 como despesa.
2. **Given** o formulário de lançamento, **When** o usuário tenta salvar sem descrição, sem categoria ou com valor zero/negativo, **Then** o lançamento não é salvo e o campo com problema é indicado.
3. **Given** um lançamento do tipo despesa, **When** o usuário tenta associá-lo a uma categoria de receita, **Then** o sistema não permite.
4. **Given** uma data no mês seguinte, **When** o usuário registra o lançamento, **Then** ele é salvo normalmente.
5. **Given** um lançamento avulso existente, **When** o usuário o exclui e confirma, **Then** ele deixa de existir definitivamente.
6. **Given** lançamentos de várias categorias no mês, **When** o usuário filtra por "Transporte", **Then** só os lançamentos dessa categoria aparecem.

---

### User Story 2 - Ver o resumo do mês (Priority: P1)

O usuário abre o dashboard do mês e vê o total de receitas, total de despesas, saldo e os gastos por categoria, com gráficos.

**Why this priority**: É a resposta direta à pergunta "para onde foi meu dinheiro?", objetivo principal do app.

**Independent Test**: Com lançamentos cadastrados, abrir o dashboard de um mês e conferir os totais contra a soma manual.

**Acceptance Scenarios**:

1. **Given** receitas de R$ 5.000,00 e despesas de R$ 3.200,50 em março, **When** o usuário abre o dashboard de março, **Then** vê receitas R$ 5.000,00, despesas R$ 3.200,50 e saldo R$ 1.799,50.
2. **Given** um lançamento com data futura dentro do mês, **When** o usuário vê o resumo do mês, **Then** esse lançamento entra nos totais.
3. **Given** despesas em três categorias, **When** o usuário vê "gastos por categoria", **Then** cada categoria mostra a soma das suas despesas e o total bate com o total de despesas.

---

### User Story 3 - Gerenciar categorias (Priority: P2)

O app já vem com categorias de despesa e receita. O usuário pode criar, renomear e excluir categorias. Categoria com lançamentos não é excluída, é arquivada.

**Why this priority**: As categorias pré-definidas já permitem usar o app; a gestão refina a organização.

**Independent Test**: Criar, renomear, excluir uma categoria sem uso e tentar excluir uma categoria com lançamentos.

**Acceptance Scenarios**:

1. **Given** o primeiro uso do app, **When** o usuário abre a tela de categorias, **Then** vê as categorias iniciais de despesa (Moradia, Alimentação, Transporte, Saúde, Educação, Lazer, Assinaturas, Outros) e de receita (Salário, Rendimentos, Outros).
2. **Given** uma categoria com lançamentos, **When** o usuário tenta excluí-la, **Then** ela é arquivada e os lançamentos permanecem com essa categoria.
3. **Given** uma categoria arquivada, **When** o usuário cria um novo lançamento, **Then** ela não aparece entre as opções, mas continua visível no histórico e nos relatórios de meses passados.
4. **Given** uma categoria sem lançamentos, **When** o usuário a exclui, **Then** ela é removida.

---

### User Story 4 - Orçamento mensal por categoria (Priority: P2)

O usuário define um limite de gasto por categoria de despesa para cada mês e acompanha o progresso (realizado x limite). Ao começar um mês novo, os limites do mês anterior são copiados automaticamente.

**Why this priority**: Dá controle ativo sobre os gastos, mas depende de lançamentos já existirem.

**Independent Test**: Definir limites em um mês, lançar despesas e conferir o progresso; abrir o mês seguinte e ver os limites copiados.

**Acceptance Scenarios**:

1. **Given** um limite de R$ 800,00 para "Alimentação" em abril e R$ 600,00 em despesas lançadas, **When** o usuário abre o orçamento de abril, **Then** vê R$ 600,00 de R$ 800,00 (75%).
2. **Given** limites definidos em abril e nenhum em maio, **When** o usuário acessa o orçamento de maio pela primeira vez, **Then** os limites de abril aparecem copiados para maio.
3. **Given** limites copiados para maio, **When** o usuário altera o limite de "Lazer" em maio, **Then** o limite de abril continua o mesmo.
4. **Given** despesas acima do limite, **When** o usuário vê o orçamento, **Then** o progresso passa de 100% e nenhum alerta é disparado.
5. **Given** uma categoria de receita, **When** o usuário tenta definir orçamento para ela, **Then** o sistema não permite.
6. **Given** "Assinaturas" com limite em junho e arquivada em junho, **When** o usuário acessa o orçamento de um mês novo, **Then** "Assinaturas" não é copiada, e o limite de junho continua visível, identificado como "arquivada".

---

### User Story 5 - Compras parceladas (Priority: P2)

O usuário registra uma compra parcelada informando valor total, número de parcelas e data da primeira. O app gera todas as parcelas de uma vez, uma por mês, e cada uma conta no orçamento do mês em que vence.

**Why this priority**: Parcelamento é muito comum no Brasil e distorce o orçamento se lançado como valor único.

**Independent Test**: Criar uma compra parcelada e conferir quantidade, datas, valores e impacto no orçamento de cada mês.

**Acceptance Scenarios**:

1. **Given** uma compra de R$ 100,00 em 3 parcelas a partir de 10/01, **When** ela é criada, **Then** existem 3 lançamentos (10/01, 10/02, 10/03) de R$ 33,33, R$ 33,33 e R$ 33,34, identificados como parcela 1/3, 2/3 e 3/3.
2. **Given** uma compra parcelada com primeira parcela no dia 31/01, **When** ela é criada, **Then** a parcela de fevereiro cai no último dia de fevereiro.
3. **Given** uma parcela vencendo em março, **When** o usuário vê o orçamento de março, **Then** só o valor dessa parcela conta na categoria.

---

### User Story 6 - Lançamentos recorrentes (Priority: P3)

O usuário cria uma recorrência mensal (ex.: aluguel, salário, assinatura). Ao abrir o app, ele gera os lançamentos que faltam até o mês atual, sem duplicar. O usuário pode encerrar a recorrência a qualquer momento.

**Why this priority**: Economiza digitação, mas o usuário pode lançar manualmente enquanto isso não existir.

**Independent Test**: Criar uma recorrência, simular a abertura do app em meses seguintes e conferir que cada mês tem exatamente um lançamento.

**Acceptance Scenarios**:

1. **Given** uma recorrência mensal no dia 31 criada em janeiro e o app aberto pela primeira vez em março, **When** o app inicia, **Then** são gerados os lançamentos de fevereiro (último dia do mês) e de março (dia 31), sem duplicar nenhum já existente.
2. **Given** os lançamentos de um mês já gerados, **When** o app é aberto de novo no mesmo mês, **Then** nenhum lançamento novo é criado.
3. **Given** uma recorrência ativa, **When** o usuário a encerra, **Then** nenhum lançamento novo é gerado a partir daí e os já existentes permanecem.
4. **Given** o mês atual é dezembro, **When** o usuário cria uma recorrência com início em março, **Then** o app informa que serão gerados 10 lançamentos (março a dezembro) e só os cria após confirmação; se o usuário cancelar, nada é criado.

---

### User Story 7 - Editar e excluir lançamentos de série (Priority: P3)

Ao editar ou excluir um lançamento que pertence a uma série (parcelada ou recorrente), o app pergunta o alcance: só este, este e os futuros, ou todos.

**Why this priority**: Necessário para corrigir séries, mas só faz sentido depois que séries existem.

**Independent Test**: Em uma série de 12 lançamentos, editar e excluir com cada uma das três opções e conferir quais lançamentos mudaram.

**Acceptance Scenarios**:

1. **Given** uma série de 12 lançamentos, **When** o usuário edita o 5º e escolhe "este e os futuros", **Then** os lançamentos 1 a 4 ficam inalterados e os 5 a 12 recebem a alteração.
2. **Given** uma série de 12 lançamentos, **When** o usuário edita o 5º e escolhe "só este", **Then** só o 5º muda.
3. **Given** uma série de 12 lançamentos, **When** o usuário exclui o 5º e escolhe "todos", **Then** os 12 são excluídos.
4. **Given** uma compra de R$ 100,00 em 3x, **When** o usuário edita a parcela 2 e escolhe "todos", **Then** o campo valor não pode ser alterado; os demais campos sim.
5. **Given** uma compra de R$ 100,00 em 3x, **When** o usuário altera o valor total da compra para R$ 120,00, **Then** as 3 parcelas passam a ser R$ 40,00 cada, nas mesmas datas.

---

### User Story 8 - Orçado x realizado (Priority: P3)

O usuário vê um relatório do mês comparando, por categoria de despesa, o limite orçado com o valor realizado.

**Why this priority**: Complementa o orçamento com visão consolidada; os dados já aparecem parcialmente na tela de orçamento.

**Independent Test**: Com orçamento e despesas em um mês, abrir o relatório e conferir cada linha.

**Acceptance Scenarios**:

1. **Given** orçamento e despesas em abril, **When** o usuário abre o relatório orçado x realizado de abril, **Then** cada categoria orçada mostra limite, realizado e diferença.
2. **Given** despesas em uma categoria sem orçamento, **When** o usuário vê o relatório, **Then** a categoria aparece com realizado e sem limite.

---

### User Story 9 - Primeiro uso e falhas de dados (Priority: P1)

Na primeira execução, o usuário escolhe a pasta onde seus dados ficarão. Antes de qualquer atualização da estrutura dos dados, o app faz uma cópia de segurança automática. Se a pasta estiver inacessível, os dados corrompidos ou a atualização falhar, o app mostra uma tela de erro clara e não altera nada.

**Why this priority**: Proteção dos dados financeiros do usuário; uma perda de dados invalida todo o resto.

**Independent Test**: Primeira execução com escolha de pasta; simular pasta sem permissão, arquivo de dados corrompido e falha de atualização.

**Acceptance Scenarios**:

1. **Given** o primeiro uso, **When** o app abre, **Then** pede ao usuário para escolher a pasta de dados e passa a usá-la nas próximas execuções.
2. **Given** uma nova versão do app que altera a estrutura dos dados, **When** o app abre, **Then** cria uma cópia de segurança dos dados antes de alterá-los.
3. **Given** a pasta de dados sem permissão de leitura/escrita, **When** o app abre, **Then** mostra uma mensagem clara explicando o problema e não cria nem altera arquivos.
4. **Given** uma falha durante a atualização da estrutura dos dados, **When** o erro ocorre, **Then** o app mostra uma tela de erro clara e os dados originais continuam intactos (a cópia de segurança permanece disponível).

---

### Edge Cases

- Parcelamento com valor que não divide exatamente (ex.: R$ 10,00 em 3x): a diferença de centavos vai para a última parcela (3,33 + 3,33 + 3,34).
- Parcelamento com valor total menor que o número de parcelas em centavos (ex.: R$ 0,02 em 3x): o sistema rejeita, pois nenhuma parcela pode ter valor zero.
- Recorrência no dia 29, 30 ou 31: em meses sem esse dia, usa o último dia do mês; no mês seguinte volta ao dia original.
- Recorrência criada com data de início no futuro: só gera lançamentos quando o mês de início chegar.
- Recorrência criada com data de início no passado: gera os meses desde o início até o mês atual, após confirmação com a quantidade de lançamentos (FR-022).
- App fechado por vários meses: ao abrir, gera todos os meses faltantes de cada recorrência ativa, uma única vez cada.
- Editar "este e os futuros" em uma recorrência: a alteração vale também para os lançamentos gerados depois.
- Excluir "este e os futuros" em uma recorrência: a recorrência é encerrada a partir daquele lançamento.
- Primeiro mês de uso sem mês anterior com orçamento: o orçamento começa vazio.
- Arquivar uma categoria que tem orçamento definido: os limites existentes ficam (identificados como "arquivada") e a categoria não é copiada para meses novos (FR-019).
- Desarquivar uma categoria: ela volta a ser copiada a partir do próximo mês novo; limites de meses criados enquanto estava arquivada não são recriados.
- Anexo com tipo diferente de PDF/JPG/PNG ou maior que 10 MB: é recusado e o lançamento pode ser salvo sem ele.
- Anexo cujo arquivo foi removido da pasta manualmente: o lançamento continua válido e o app indica que o anexo não foi encontrado.
- Parcela editada individualmente com "só este": a soma das parcelas deixa de bater com o total original; o total da compra passa a ser a soma das parcelas.
- Valores grandes (ex.: R$ 1.000.000,00) são somados sem perda de precisão.

## Requirements *(mandatory)*

### Functional Requirements

**Lançamentos**

- **FR-001**: Usuários MUST poder criar, listar, editar e excluir lançamentos com data, valor, tipo (receita ou despesa), descrição, categoria, forma de pagamento, observação opcional e anexo opcional.
- **FR-002**: O sistema MUST aceitar apenas valores maiores que zero; o tipo do lançamento define se ele soma ou subtrai do saldo.
- **FR-003**: O sistema MUST armazenar e calcular valores com precisão exata de centavos, sem erros de arredondamento.
- **FR-004**: O sistema MUST exigir descrição e categoria, e a categoria MUST ser do mesmo tipo do lançamento.
- **FR-005**: O sistema MUST aceitar lançamentos com data futura.
- **FR-006**: A exclusão de um lançamento MUST ser definitiva, após confirmação do usuário.
- **FR-007**: A lista de lançamentos MUST permitir filtrar por mês e por categoria.
- **FR-008**: A forma de pagamento MUST ser escolhida de uma lista fixa, não editável pelo usuário: Pix, débito, crédito, dinheiro, boleto, outros.

**Categorias**

- **FR-009**: O sistema MUST vir com as categorias iniciais: despesas (Moradia, Alimentação, Transporte, Saúde, Educação, Lazer, Assinaturas, Outros) e receitas (Salário, Rendimentos, Outros).
- **FR-010**: Usuários MUST poder criar e renomear categorias, cada uma com tipo despesa ou receita.
- **FR-011**: Ao excluir uma categoria com lançamentos, o sistema MUST arquivá-la em vez de excluí-la; categorias sem lançamentos são excluídas.
- **FR-012**: Categorias arquivadas MUST NOT aparecer como opção em novos lançamentos e MUST continuar visíveis no histórico e relatórios.

**Orçamento**

- **FR-013**: Usuários MUST poder definir, por mês, um limite para cada categoria de despesa; categorias de receita não têm orçamento.
- **FR-014**: O limite de uma categoria MUST poder ser diferente em cada mês, e alterar um mês MUST NOT alterar outros.
- **FR-015**: Ao acessar um mês sem orçamento, o sistema MUST copiar automaticamente os limites do mês anterior, se existirem, apenas das categorias não arquivadas.
- **FR-016**: A tela de orçamento MUST mostrar, por categoria, o realizado, o limite e o percentual de uso, sem alertas ou notificações.
- **FR-017**: Lançamentos com data futura dentro do mês MUST contar no realizado do mês.
- **FR-019**: Ao arquivar uma categoria com orçamento definido, o sistema MUST manter os limites já existentes (meses passados, mês atual e meses futuros já abertos) e MUST NOT copiá-la para meses novos; na tela de orçamento, limites de categorias arquivadas MUST aparecer identificados como "arquivada".

**Parcelamento e recorrência**

- **FR-018**: Ao criar uma compra parcelada, o sistema MUST gerar todas as parcelas de uma vez, uma por mês a partir da data da primeira, cada uma identificada pelo número da parcela e total (ex.: 2/3).
- **FR-020**: A divisão do valor em parcelas MUST distribuir os centavos restantes na última parcela, e a soma das parcelas MUST ser igual ao valor total.
- **FR-021**: Cada parcela MUST contar no orçamento e nos relatórios do mês do seu vencimento.
- **FR-022**: Usuários MUST poder criar recorrências mensais, sem data de término, e encerrá-las manualmente. A data de início MAY ficar no passado; nesse caso, o sistema MUST informar quantos lançamentos serão gerados até o mês atual e só gerá-los após confirmação do usuário.
- **FR-023**: Ao abrir o app, o sistema MUST gerar os lançamentos recorrentes que faltam até o mês atual, sem nunca duplicar um lançamento já gerado para o mesmo mês.
- **FR-024**: Quando o dia de referência não existe no mês, o sistema MUST usar o último dia daquele mês.
- **FR-025**: Ao editar ou excluir um lançamento de série, o sistema MUST perguntar o alcance (só este, este e os futuros, todos) e aplicar a mudança apenas aos lançamentos correspondentes. Em séries parceladas, o valor de uma parcela MUST ser editável apenas com o alcance "só este"; com "este e os futuros" ou "todos", só os demais campos (descrição, categoria, forma de pagamento, observação) podem ser alterados.
- **FR-025a**: Usuários MUST poder editar o valor total de uma compra parcelada; o sistema MUST então recalcular todas as parcelas pela mesma regra de divisão (FR-020), mantendo quantidade e datas, de modo que a soma das parcelas seja igual ao novo total.

**Relatórios e telas**

- **FR-026**: O sistema MUST oferecer, por mês: resumo (receitas, despesas, saldo), gastos por categoria e orçado x realizado.
- **FR-027**: O sistema MUST ter as telas: dashboard do mês, lista de lançamentos, orçamento do mês, gestão de categorias e gestão de recorrências (as duas últimas em telas separadas; ver frontend-design.md D25).
- **FR-028**: Toda a interface MUST estar em português do Brasil e os valores em reais (R$), no formato brasileiro (ex.: R$ 1.234,56).

**Anexos**

- **FR-029**: Usuários MUST poder anexar um arquivo a um lançamento; o arquivo MUST ser guardado numa pasta junto aos dados do app.
- **FR-030**: O sistema MUST aceitar como anexo apenas arquivos PDF, JPG ou PNG de até 10 MB; arquivos fora disso MUST ser recusados com mensagem clara indicando o motivo (tipo ou tamanho).
- **FR-031**: Ao excluir um lançamento com anexo, o arquivo anexado MUST ser removido junto.

**Dados, privacidade e falhas**

- **FR-032**: O app MUST funcionar totalmente sem internet e MUST NOT enviar dados para fora do computador do usuário.
- **FR-033**: Na primeira execução, o usuário MUST escolher a pasta onde os dados ficam; a escolha é lembrada.
- **FR-034**: O app MUST aceitar comunicação apenas do próprio computador e apenas da sua própria interface, impedindo que outros programas ou outras máquinas acessem os dados.
- **FR-035**: Antes de qualquer atualização da estrutura dos dados, o sistema MUST criar uma cópia de segurança automática.
- **FR-036**: Se a pasta de dados estiver inacessível, os dados corrompidos ou uma atualização falhar, o sistema MUST mostrar uma tela de erro clara, em pt-BR, e MUST NOT alterar nenhum dado.
- **FR-037**: O app MUST funcionar em Linux e Windows.

### Key Entities *(include if feature involves data)*

- **Lançamento**: um registro de receita ou despesa. Atributos: data, valor (positivo, em centavos), tipo, descrição, categoria, forma de pagamento, observação, anexo opcional; quando pertence a uma série, referência à série e, se parcelado, número da parcela.
- **Categoria**: agrupador de lançamentos. Atributos: nome, tipo (despesa ou receita), arquivada (sim/não).
- **Série**: agrupa lançamentos gerados juntos. Tipo (recorrente ou parcelada), dia de referência, total de parcelas (só parcelada), ativa (sim/não).
- **Orçamento**: limite de gasto de uma categoria de despesa em um ano-mês, em centavos.
- **Forma de pagamento**: valor de uma lista fixa.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: O usuário registra um lançamento simples em menos de 30 segundos.
- **SC-002**: Em 100% dos casos de teste, os totais do resumo mensal, de gastos por categoria e de orçado x realizado batem exatamente, ao centavo, com a soma manual dos lançamentos.
- **SC-003**: Em 100% dos casos de teste, a soma das parcelas de uma compra parcelada é igual ao valor total.
- **SC-004**: Abrir o app várias vezes no mesmo mês, ou após meses sem uso, nunca gera lançamento recorrente duplicado (0 duplicatas nos testes).
- **SC-005**: O dashboard do mês abre em menos de 2 segundos com até 5 anos de lançamentos (cerca de 20.000 registros).
- **SC-006**: Em todos os cenários de falha simulados (pasta inacessível, dados corrompidos, atualização falha), nenhum dado é perdido ou alterado e o usuário vê uma mensagem que explica o problema.
- **SC-007**: O app funciona por completo com o computador desconectado da internet.
- **SC-008**: Um usuário novo consegue registrar o primeiro gasto e ver o resumo do mês sem ajuda externa.

## Assumptions

- Um único usuário por instalação; não há login nem senha (a proteção é o próprio acesso ao computador).
- Moeda única: real (BRL). Datas no formato brasileiro na interface.
- A lista inicial de categorias segue a proposta do rascunho e pode ser editada pelo usuário.
- A primeira parcela de uma compra parcelada vence na data informada; as demais no mesmo dia dos meses seguintes (ou no último dia do mês, quando o dia não existir).
- Ao recalcular parcelas por mudança do valor total (FR-025a), parcelas já editadas individualmente ("só este") também são recalculadas; o novo total prevalece.
- Em séries recorrentes, o valor pode ser editado com qualquer alcance, pois não há total a preservar.
- A cópia automática de orçamento considera apenas o mês imediatamente anterior.
- Cópias de segurança automáticas ficam na pasta de dados; não há rotina de limpeza no MVP.
- O visual e o layout serão definidos em etapa posterior; esta especificação define só o conteúdo de cada tela.
- **Fora do MVP**: contas, carteiras e cartão de crédito (fatura); multi-moeda; múltiplos usuários; importação, exportação e backup manual; atualização automática do app; alertas e notificações.
