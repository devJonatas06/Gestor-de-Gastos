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

### Session 2026-12-28 (revisão das checklists)

- Q: Se o usuário pular um mês, de onde vêm os limites do orçamento? → A: Do último mês anterior que tenha limites, não só do imediatamente anterior.
- Q: O que acontece ao arquivar uma categoria usada por uma recorrência ativa? → A: O app bloqueia; antes é preciso encerrar a recorrência ou trocar a categoria dela.
- Q: "Este e os futuros" segue a data ou a ordem na série? → A: A ordem na série, mesmo que alguma data tenha sido editada.
- Q: Dá para trocar a pasta de dados depois do primeiro uso? → A: Não no MVP, exceto pela tela de erro; o app não move arquivos.
- Q: Qual o valor máximo? → A: R$ 9.999.999,99 por lançamento, total de compra parcelada ou limite de orçamento.
- Q: Receitas podem ser parceladas? → A: Não, só despesas.
- Q: O que acontece se o backend cair com o app aberto? → A: Aparece a tela de erro, e "Tentar novamente" o reinicia.
- Q: Os dados em disco são criptografados pelo app? → A: Não; risco aceito.
- Q: Como arredondar o percentual do orçamento? → A: Inteiro, arredondado para baixo.
- Q: Como restaurar uma cópia de segurança? → A: Manualmente, com o passo a passo no README.
- Q: Quais metas de tempo valem além do dashboard? → A: Telas em 2 s, abertura em 10 s e geração de recorrências em 2 s (SC-005, SC-009, SC-010).
- Q: Desinstalar o app apaga os dados? → A: O desinstalador pergunta. Só apaga com um "sim" explícito; com "não" ou sem resposta, nada é apagado.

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
5. **Given** uma categoria usada por uma recorrência ativa, **When** o usuário tenta excluí-la, **Then** o app não exclui nem arquiva e pede para encerrar a recorrência ou trocar a categoria dela.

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
7. **Given** limites definidos em abril e maio nunca aberto, **When** o usuário acessa o orçamento de junho, **Then** os limites de abril aparecem copiados para junho.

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
6. **Given** uma recorrência com 12 lançamentos, **When** o usuário exclui o 5º com "este e os futuros", **Then** os lançamentos 1 a 4 permanecem, os 5 a 12 são excluídos e a recorrência é encerrada.
7. **Given** uma compra em 10 parcelas, **When** o usuário exclui a 4ª com "este e os futuros", **Then** restam as parcelas 1/10, 2/10 e 3/10, com esses rótulos.
8. **Given** uma recorrência ativa, **When** o usuário exclui o lançamento de maio com "só este" e reabre o app, **Then** maio não é gerado de novo.
9. **Given** uma parcela 3 com a data mudada para depois da parcela 5, **When** o usuário edita a parcela 4 com "este e os futuros", **Then** mudam as parcelas 4 em diante, e a 3 não muda.

---

### User Story 8 - Orçado x realizado (Priority: P3)

O usuário vê um relatório do mês comparando, por categoria de despesa, o limite orçado com o valor realizado.

**Why this priority**: Complementa o orçamento com visão consolidada; os dados já aparecem parcialmente na tela de orçamento.

**Independent Test**: Com orçamento e despesas em um mês, abrir o relatório e conferir cada linha.

**Acceptance Scenarios**:

1. **Given** orçamento e despesas em abril, **When** o usuário abre o relatório orçado x realizado de abril, **Then** cada categoria orçada mostra limite, realizado e diferença.
2. **Given** despesas em uma categoria sem orçamento, **When** o usuário vê o relatório, **Then** a categoria aparece com realizado e sem limite.
3. **Given** um limite de R$ 800,00 e R$ 600,00 de despesas em "Alimentação", **When** o usuário vê o relatório, **Then** a diferença é R$ 200,00 (positiva = sobra; negativa = estouro).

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
- Valores grandes (ex.: R$ 1.000.000,00) são somados sem perda de precisão; valores acima de R$ 9.999.999,99 são recusados (FR-002).
- Pasta escolhida que já tem dados do app: os dados são reaproveitados, com as mesmas checagens de integridade e cópia de segurança.
- Dados gravados por uma versão mais nova do app: o app não abre, explica o motivo e não altera nada.
- App aberto de novo com uma janela já aberta: a janela existente vem para a frente, e nenhuma outra é criada.
- Usuário cancela a escolha da pasta no primeiro uso: a tela continua igual, sem erro.
- Mês só com receitas ou só com despesas: o outro total aparece como 0,00 e o saldo é calculado normalmente.
- Limite alterado para menos do que já foi gasto: é aceito, e o percentual passa de 100%.
- Falha ao apagar o arquivo de um anexo: a exclusão do lançamento vale, e a falha é registrada no log.
- Relógio do computador atrasado: nada é apagado nem duplicado; a geração só volta quando houver mês faltante.
- Categoria sem lançamentos, mas usada por uma série encerrada: é arquivada, não excluída.

## Requirements *(mandatory)*

### Functional Requirements

**Lançamentos**

- **FR-001**: Usuários MUST poder criar, listar, editar e excluir lançamentos com data, valor, tipo (receita ou despesa), descrição, categoria, forma de pagamento, observação opcional e anexo opcional.
- **FR-002**: O sistema MUST aceitar apenas valores maiores que zero e até R$ 9.999.999,99 (vale também para o total de uma compra parcelada e para limites de orçamento); o tipo do lançamento define se ele soma ou subtrai do saldo.
- **FR-003**: O sistema MUST armazenar e calcular valores com precisão exata de centavos, sem erros de arredondamento.
- **FR-004**: O sistema MUST exigir descrição e categoria, e a categoria MUST ser do mesmo tipo do lançamento. O tipo de um lançamento avulso MAY ser alterado, o que exige escolher uma categoria do novo tipo; em lançamentos de série, o tipo MUST NOT mudar.
- **FR-005**: O sistema MUST aceitar lançamentos com data futura.
- **FR-006**: A exclusão de um lançamento MUST ser definitiva, após confirmação do usuário.
- **FR-007**: A lista de lançamentos MUST permitir filtrar por mês e por categoria.
- **FR-008**: A forma de pagamento MUST ser escolhida de uma lista fixa, não editável pelo usuário: Pix, débito, crédito, dinheiro, boleto, outros.

**Categorias**

- **FR-009**: O sistema MUST vir com as categorias iniciais: despesas (Moradia, Alimentação, Transporte, Saúde, Educação, Lazer, Assinaturas, Outros) e receitas (Salário, Rendimentos, Outros).
- **FR-010**: Usuários MUST poder criar, renomear e desarquivar categorias, cada uma com tipo despesa ou receita e nome único dentro do tipo, sem diferenciar maiúsculas.
- **FR-011**: Ao excluir uma categoria com lançamentos, o sistema MUST arquivá-la em vez de excluí-la; categorias sem lançamentos são excluídas. Se houver uma recorrência ativa na categoria, o sistema MUST NOT excluí-la nem arquivá-la e MUST explicar o motivo.
- **FR-012**: Categorias arquivadas MUST NOT aparecer como opção em novos lançamentos e MUST continuar visíveis no histórico e relatórios.

**Orçamento**

- **FR-013**: Usuários MUST poder definir, por mês, um limite para cada categoria de despesa; categorias de receita não têm orçamento.
- **FR-014**: O limite de uma categoria MUST poder ser diferente em cada mês, e alterar um mês MUST NOT alterar outros.
- **FR-015**: Ao acessar um mês sem orçamento, o sistema MUST copiar automaticamente os limites do último mês anterior que tenha limites, se existir, apenas das categorias não arquivadas.
- **FR-016**: A tela de orçamento MUST mostrar, por categoria, o realizado, o limite e o percentual de uso (número inteiro, arredondado para baixo), sem alertas ou notificações.
- **FR-017**: Lançamentos com data futura dentro do mês MUST contar no realizado do mês.
- **FR-019**: Ao arquivar uma categoria com orçamento definido, o sistema MUST manter os limites já existentes (meses passados, mês atual e meses futuros já abertos) e MUST NOT copiá-la para meses novos; na tela de orçamento, limites de categorias arquivadas MUST aparecer identificados como "arquivada".

**Parcelamento e recorrência**

- **FR-018**: O parcelamento MUST valer só para despesas. Ao criar uma compra parcelada, o sistema MUST gerar todas as parcelas de uma vez, uma por mês a partir da data da primeira, cada uma identificada pelo número da parcela e total (ex.: 2/3).
- **FR-020**: A divisão do valor em parcelas MUST distribuir os centavos restantes na última parcela, e a soma das parcelas MUST ser igual ao valor total.
- **FR-021**: Cada parcela MUST contar no orçamento e nos relatórios do mês do seu vencimento.
- **FR-022**: Usuários MUST poder criar recorrências mensais, sem data de término, e encerrá-las manualmente. A data de início MAY ficar no passado; nesse caso, o sistema MUST informar quantos lançamentos serão gerados até o mês atual e só gerá-los após confirmação do usuário. Ao encerrar, o lançamento do mês atual permanece e nada é gerado a partir do mês seguinte.
- **FR-023**: Ao abrir o app, o sistema MUST gerar os lançamentos recorrentes que faltam até o mês atual, sem nunca duplicar um lançamento já gerado para o mesmo mês.
- **FR-024**: Quando o dia de referência não existe no mês, o sistema MUST usar o último dia daquele mês.
- **FR-025**: Ao editar ou excluir um lançamento de série, o sistema MUST perguntar o alcance (só este, este e os futuros, todos) e aplicar a mudança apenas aos lançamentos correspondentes. "Este e os futuros" MUST seguir a ordem original na série (número da parcela ou mês da recorrência), não a data. Em séries parceladas, o valor de uma parcela MUST ser editável apenas com o alcance "só este"; com "este e os futuros" ou "todos", só os demais campos (descrição, categoria, forma de pagamento, observação) podem ser alterados.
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
- **FR-036**: Se a pasta de dados estiver inacessível, os dados corrompidos ou de uma versão mais nova do app, ou uma atualização falhar, o sistema MUST mostrar uma tela de erro clara, em pt-BR, e MUST NOT alterar nenhum dado.
- **FR-037**: O app MUST funcionar em Linux e Windows.
- **FR-038**: Se o backend encerrar com o app aberto, o sistema MUST mostrar a tela de erro, e "Tentar novamente" MUST reiniciá-lo.
- **FR-043**: O app MUST permitir uma só janela por usuário do computador; abri-lo de novo MUST trazer a janela existente para a frente.
- **FR-039**: Operações que alteram vários registros (gerar parcelas ou recorrências, recalcular, editar ou excluir série, copiar orçamento) MUST ser aplicadas por inteiro ou não ser aplicadas.
- **FR-040**: Se faltar espaço em disco ao gravar dados, anexo ou cópia de segurança, o sistema MUST cancelar a operação por inteiro e informar o motivo.
- **FR-041**: Os logs MUST NOT conter valores, descrições, nomes de categorias ou de anexos, nem o token de sessão. O caminho da pasta de dados só aparece em erros de inicialização.
- **FR-042**: O desinstalador MUST perguntar se o usuário também quer apagar os dados, com "não" como padrão. Só um "sim" explícito apaga; "não", fechar a pergunta, desinstalação silenciosa e atualização do app MUST NOT apagar nada. Ao apagar, o sistema MUST remover apenas os arquivos do app (banco, anexos e cópias de segurança), nunca outros arquivos da pasta. No Linux, o AppImage não tem desinstalador: os dados permanecem, e o README explica como apagá-los.

### Documentos normativos

Estes documentos completam a spec, e suas regras são requisitos:

- [data-model.md](./data-model.md): tamanhos de campo, limites (ex.: 2 a 120 parcelas), unicidade e ciclo de vida.
- [contracts/desktop-runtime.md](./contracts/desktop-runtime.md): detecção de falhas, mensagens e ações da tela de erro, tempo-limite de 60 s.
- [contracts/openapi.yaml](./contracts/openapi.yaml): operações e erros da API local.
- [frontend-design.md](./frontend-design.md): ordenação, estados vazios, gráficos, formatos de entrada, teclado, contraste e tamanho mínimo da janela.
- [research.md](./research.md): segurança local (R-12), anexos (R-10), séries (R-07) e plataformas (R-14, x64).

### Key Entities *(include if feature involves data)*

- **Lançamento**: um registro de receita ou despesa. Atributos: data, valor (positivo, em centavos), tipo, descrição, categoria, forma de pagamento, observação, anexo opcional; quando pertence a uma série, referência à série e, se parcelado, número da parcela.
- **Categoria**: agrupador de lançamentos. Atributos: nome, tipo (despesa ou receita), arquivada (sim/não).
- **Série**: agrupa lançamentos gerados juntos. Tipo (recorrente ou parcelada), dia de referência, total de parcelas (só parcelada), ativa (sim/não).
- **Orçamento**: limite de gasto de uma categoria de despesa em um ano-mês, em centavos.
- **Forma de pagamento**: valor de uma lista fixa.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: O usuário registra um lançamento avulso sem anexo em menos de 30 segundos, medidos de abrir o formulário até ele aparecer na lista.
- **SC-002**: Em 100% dos casos de teste, os totais do resumo mensal, de gastos por categoria e de orçado x realizado batem exatamente, ao centavo, com a soma manual dos lançamentos.
- **SC-003**: Em 100% dos casos de teste, a soma das parcelas de uma compra parcelada é igual ao valor total.
- **SC-004**: Abrir o app várias vezes no mesmo mês, ou após meses sem uso, nunca gera lançamento recorrente duplicado (0 duplicatas nos testes).
- **SC-005**: O dashboard, a lista de lançamentos e o orçamento do mês abrem, cada um, em menos de 2 segundos com até 5 anos de lançamentos (cerca de 20.000 registros).
- **SC-006**: Em todos os cenários de falha simulados (pasta inacessível, dados corrompidos, atualização falha), nenhum dado é perdido ou alterado e o usuário vê uma mensagem que explica o problema.
- **SC-007**: O app funciona por completo com o computador desconectado da internet.
- **SC-008**: Uma pessoa que nunca usou o app consegue registrar o primeiro gasto e ver o resumo do mês sem ajuda.
- **SC-009**: O app abre em menos de 10 segundos, do clique até o dashboard.
- **SC-010**: A geração de 12 meses faltantes de 20 recorrências (240 lançamentos) leva menos de 2 segundos.

As metas de tempo são medidas no computador do desenvolvedor, com a configuração anotada junto do resultado (quickstart.md §7).

## Assumptions

- Um único usuário por instalação; não há login nem senha (a proteção é o próprio acesso ao computador). Risco aceito.
- Banco, anexos e cópias de segurança não são criptografados pelo app; quem acessa a pasta lê os dados. Risco aceito: a defesa é a conta do sistema e, se o usuário quiser, a criptografia de disco.
- A pasta de dados não muda depois do primeiro uso, exceto pela tela de erro. Para mudá-la, o usuário move a pasta com o app fechado.
- A restauração de uma cópia de segurança é manual, com passo a passo no README.
- Moeda única: real (BRL). Datas no formato brasileiro na interface.
- A lista inicial de categorias segue a proposta do rascunho e pode ser editada pelo usuário.
- A primeira parcela de uma compra parcelada vence na data informada; as demais no mesmo dia dos meses seguintes (ou no último dia do mês, quando o dia não existir).
- Ao recalcular parcelas por mudança do valor total (FR-025a), parcelas já editadas individualmente ("só este") também são recalculadas; o novo total prevalece.
- Em séries recorrentes, o valor pode ser editado com qualquer alcance, pois não há total a preservar.
- A cópia automática de orçamento usa o último mês anterior que tenha limites, mesmo que haja meses sem limites no meio.
- Cópias de segurança automáticas ficam na pasta de dados; não há rotina de limpeza no MVP.
- O visual e o layout serão definidos em etapa posterior; esta especificação define só o conteúdo de cada tela.
- **Fora do MVP**: contas, carteiras e cartão de crédito (fatura); multi-moeda; múltiplos usuários; importação, exportação e backup manual; atualização automática do app; alertas e notificações.
