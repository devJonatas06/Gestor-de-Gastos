# Design do frontend: Controle de Gastos (MVP)

**Data**: 2026-12-28 | **Origem**: sessão de grill me (6 rodadas, 24 decisões) + simulação navegável aprovada
**Referências**: [spec.md](./spec.md) · [plan.md](./plan.md) · [contracts/openapi.yaml](./contracts/openapi.yaml)

Este documento é a base das tarefas de frontend (T027–T030 e as tarefas `frontend/` de cada história). Em caso de conflito com uma tarefa, vale este documento, e a tarefa deve ser ajustada.

---

## 1. Princípio

**Planilha refinada.** O app é uma ferramenta de trabalho: dados densos, números em destaque, teclado em primeiro lugar. Funcional, minimalista e simples.

**Não pode parecer gerado por IA.** Fica proibido:

- gradientes, glassmorphism, sombras grandes, cards muito arredondados;
- cards de KPI com ícone colorido e variação "+12% ↑";
- emojis na interface; textos como "Bem-vindo de volta!", "Ops!", "Que tal começar?";
- hero section, ilustrações, tudo centralizado;
- visual padrão de kit de componentes (shadcn, MUI etc.) sem decisão própria;
- ícone em cada item de menu ou botão; badges e cores sem significado;
- skeletons animados e spinners para dados locais;
- fonte Inter como "assinatura" (usar a fonte do sistema).

---

## 2. Decisões

| # | Área | Decisão |
|---|------|---------|
| D01 | Identidade | Planilha refinada |
| D02 | Navegação | Barra lateral fina, só texto: Resumo, Lançamentos, Orçamento, Categorias, Recorrências |
| D03 | Mês | Seletor fixo no topo da área de conteúdo: `‹ Dezembro 2026 ›` |
| D04 | Estilo | CSS Modules + tokens próprios em variáveis CSS; sem biblioteca de componentes |
| D05 | Tema | Claro ou escuro conforme o sistema (`prefers-color-scheme`), sem botão de troca |
| D06 | Fonte | `system-ui`, com `font-variant-numeric: tabular-nums` em todo número |
| D07 | Cor de destaque | Azul-petróleo, só para ação principal, item ativo e foco |
| D08 | Receita/despesa | Verde e vermelho sóbrios, **sempre com sinal** (`+ 5.000,00` / `− 45,90`) |
| D09 | Ícones | Quase nenhum: clipe (anexo), ↻ (recorrência), setas do mês, fechar |
| D10 | Janela | Mínimo 1024×640; abaixo de 1200px de largura, o painel lateral cobre a lista |
| D11 | Formulário | Painel lateral à direita (280px), com a lista visível |
| D12 | Valores padrão | Data = hoje (ou dia 1 se o mês selecionado não for o atual); tipo = Despesa; o resto em branco |
| D13 | Valor | Texto livre (`45`, `45,90`, `1.234,56`), formatado ao sair do campo |
| D14 | Atalhos | Conjunto mínimo (§6) |
| D15 | Lista | Data, Descrição (+ `2/3` ou ↻ e clipe), Categoria, Pagamento, Valor |
| D16 | Filtro | Só o select de categoria; as arquivadas ficam num grupo separado |
| D17 | Dashboard | Três números grandes em linha + barras horizontais em CSS + tabela orçado x realizado |
| D18 | Orçamento | Linha com realizado, limite, % e barra de 4px; acima de 100% fica vermelha |
| D19 | Gráficos | Nenhuma biblioteca de gráficos: as barras são CSS (o Recharts sai) |
| D20 | Alcance de série | Diálogo com 3 botões + Cancelar; foco inicial em "Só este" |
| D21 | Exclusão avulsa | Confirmação curta com descrição e valor |
| D22 | Tom | Direto e neutro; sem exclamação, sem emoji |
| D23 | Carregamento | Nada até 300 ms; depois, só o texto "Carregando…" |
| D24 | Acessibilidade | Tudo operável por teclado, foco sempre visível, contraste WCAG AA nos dois temas, rótulo em todo campo |
| D25 | Telas | Categorias e Recorrências são duas entradas separadas na barra lateral* |

\* D25 diverge da spec atual (FR-027 fala em uma tela). Ver §10.

---

## 3. Tokens

Definidos uma vez em `frontend/src/styles/tokens.css`. Nenhum componente usa cor, tamanho ou espaço fora destes tokens.

### Cores

| Token | Claro | Escuro | Uso |
|-------|-------|--------|-----|
| `--bg` | `#FAFAF9` | `#17191A` | Fundo da área de conteúdo |
| `--surface` | `#FFFFFF` | `#1F2224` | Painel, diálogos |
| `--surface-muted` | `#F3F3F1` | `#1B1E20` | Barra lateral |
| `--surface-hover` | `#EFEFEC` | `#262A2C` | Linha em hover |
| `--border` | `#E4E4E0` | `#2E3234` | Divisórias de linha |
| `--border-strong` | `#CFCFCA` | `#3D4245` | Cabeçalho de tabela, campos, bordas de painel |
| `--text` | `#1C1E1F` | `#E6E8E8` | Texto principal |
| `--text-secondary` | `#55595C` | `#A6ACAE` | Rótulos, navegação inativa |
| `--text-muted` | `#676C6F` | `#8A9194` | Metadados (`2/3`, "arquivada", contagens) |
| `--accent` | `#1F5F6B` | `#5FA3AF` | Botão principal, item ativo, anel de foco |
| `--accent-soft` | `rgba(31,95,107,.10)` | `rgba(95,163,175,.14)` | Fundo do item ativo, segmento selecionado |
| `--on-accent` | `#FFFFFF` | `#0E1A1C` | Texto sobre `--accent` |
| `--expense` | `#B3403A` | `#E07A72` | Valores de despesa, barra estourada, botão de excluir |
| `--income` | `#2F7A4D` | `#6FBF8C` | Valores de receita |
| `--bar` | `#8A8F92` | `#6E7578` | Barras de gastos por categoria (neutras) |
| `--veil` | `rgba(0,0,0,.25)` | `rgba(0,0,0,.45)` | Fundo atrás de diálogos |

Todas as combinações texto/fundo acima devem ter contraste ≥ 4,5:1 (AA). Verificar com uma ferramenta de contraste ao implementar a T030 e ajustar o token, não o componente.

### Tipografia

| Token | Valor | Uso |
|-------|-------|-----|
| `--font` | `system-ui, -apple-system, "Segoe UI", Ubuntu, Cantarell, sans-serif` | Tudo |
| `--font-mono` | `ui-monospace, "Cascadia Mono", "DejaVu Sans Mono", monospace` | Só nas teclas da ajuda (`kbd`) |
| `--fs-xs` | 12px | Cabeçalhos de tabela, metadados, dicas |
| `--fs-sm` | 13.5px | Base: tabelas, navegação, formulário |
| `--fs-md` | 15px | Título do mês, títulos de diálogo |
| `--fs-lg` | 22px | Números do Resumo |
| `--fw-regular` / `--fw-medium` / `--fw-bold` | 400 / 500 / 600 | — |

Números: `font-variant-numeric: tabular-nums`, alinhados à direita. Formato `1.234,56` via `Intl.NumberFormat('pt-BR')`. O "R$" aparece só em textos corridos (diálogos e mensagens), não nas colunas.

### Espaço e forma

| Token | Valor |
|-------|-------|
| `--sp-1` … `--sp-6` | 4, 8, 12, 16, 24, 32px |
| `--row-h` | 32px (linha de tabela) |
| `--sidebar-w` | 132px |
| `--panel-w` | 280px |
| `--radius` | 4px (botões, campos) |
| `--radius-dialog` | 6px |
| `--focus` | `2px solid var(--accent)`, `outline-offset: 2px` |

Sombras: nenhuma, exceto um `0 8px 24px rgba(0,0,0,.12)` opcional nos diálogos.

---

## 4. Estrutura da janela

```text
┌────────────┬─────────────────────────────────────────────────────┐
│ Gastos     │  ‹  Dezembro 2026  ›                [Novo lançamento]│
│            ├─────────────────────────────────────────────────────┤
│▍Resumo     │                                                     │
│ Lançamentos│                 conteúdo da tela                    │
│ Orçamento  │                                                     │
│ Categorias │                                                     │
│ Recorrênc. │                                                     │
│            ├─────────────────────────────────────────────────────┤
│            │ N novo · Esc fechar · Alt+←/→ mês · ? ajuda          │
└────────────┴─────────────────────────────────────────────────────┘
```

- Item ativo da barra lateral: texto em `--text` com peso 600, fundo `--accent-soft` e filete de 2px `--accent` à esquerda.
- O botão "Novo lançamento" aparece em todas as telas, exceto em Primeiro uso e Erro.
- A linha de dicas no rodapé é texto `--fs-xs` em `--text-muted`.
- O mês selecionado vale para todas as telas e é mantido ao navegar.

---

## 5. Telas

### 5.1 Resumo (US2, US8)

```text
  Receitas         Despesas          Saldo
  + 5.042,17       − 2.244,30        2.797,87

  Gastos por categoria
  Moradia       ████████████████████████  1.500,00
  Outros        ██████                      350,00
  Alimentação   ███                         177,90
  Saúde         ██                           89,40
  Lazer         █                            64,00

  Orçado x realizado
  Categoria        Realizado    Limite     %
  Moradia           1.500,00  1.500,00  100%
  ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
  Lazer                64,00     50,00  128%   ← barra e % em --expense
  Academia  arquivada   0,00    120,00    0%
```

- Os números usam `--fs-lg`, peso 500. O saldo fica em `--text`, sem cor (positivo ou negativo).
- As barras ficam ordenadas do maior para o menor, com largura proporcional ao maior valor e cor `--bar`, de 10px de altura.
- Estado vazio: "Nenhum lançamento em dezembro." no lugar das três seções.
- Mês só com receitas: despesas `0,00` e "Nenhuma despesa em dezembro." no lugar das barras.
- Percentual: inteiro, arredondado para baixo (99,875% vira `99%`). A cor segue o valor em centavos, não o percentual exibido.

### 5.2 Lançamentos (US1, US5, US7)

```text
  Categoria [Todas            ▾]   10 lançamentos

  Data   Descrição           Categoria     Pagamento        Valor
  28/12  Mercado             Alimentação   Pix            − 45,90
  20/12  Farmácia  📎        Saúde         Crédito        − 89,40
  15/12  Salário             Salário       Pix         + 5.000,00
  10/12  Aluguel  ↻          Moradia       Boleto       − 1.500,00
  10/12  Notebook  3/10      Outros        Crédito        − 350,00
```

(O 📎 acima representa o ícone de clipe monocromático; não é emoji na interface.)

- Ordem: data decrescente, depois o mais recente cadastrado.
- Os marcadores `3/10`, ↻ e o clipe ficam logo após a descrição, em `--text-muted`, `--fs-xs`.
- Clicar numa linha abre o painel em modo edição. Excluir é uma ação dentro do painel.
- Em lançamento de série, salvar ou excluir abre o diálogo de alcance (§7.1).
- Filtro: select com "Todas", grupo "Ativas" e grupo "Arquivadas". A tecla `/` foca o select.
- Estado vazio: "Nenhum lançamento em dezembro." ou "Nenhum lançamento de Lazer em dezembro." quando há filtro.

### 5.3 Painel de lançamento (US1, US5, US7)

```text
                              ┌────────────────────────────┐
                              │ Novo lançamento     Fechar │
                              │ [ Despesa | Receita ]      │
                              │ [ Avulso | Parcelado ]     │
                              │ Data       [28/12/2026]    │
                              │ Valor      [45,90     ]    │
                              │ Descrição  [Mercado   ]    │
                              │ Categoria  [Alimentação▾]  │
                              │ Pagamento  [Pix       ▾]   │
                              │ Observação [          ]    │
                              │ + anexar arquivo           │
                              │   PDF, JPG ou PNG, até 10 MB│
                              │ Descrição obrigatória.     │
                              │ [Salvar]  Cancelar         │
                              └────────────────────────────┘
```

- Ordem de foco ao abrir: Valor, depois Descrição, Categoria, Pagamento, Data, Observação, Salvar. Valor vem primeiro porque é o que muda sempre.
- Tipo e modo são controles segmentados. O modo só aparece para Despesa. O modo "Parcelado" troca Valor por **Valor total** + **Parcelas** e mostra a prévia: `3 × 33,33 + 33,34 (última)`.
- A categoria lista só as ativas do tipo escolhido. Trocar o tipo limpa a categoria. Em lançamento de série, o tipo fica desabilitado.
- Erros aparecem abaixo dos campos, em `--expense`, `--fs-xs`, um por vez e no tom neutro (§8).
- Em edição de parcela com alcance diferente de "Só este", o Valor fica desabilitado, com a dica: "Para mudar o valor de todas as parcelas, edite o total da compra." Há também a ação "Editar total da compra".
- Em anexo ausente da pasta: "Arquivo não encontrado na pasta de dados."
- Largura < 1200px: o painel cobre a lista, sem dividir a tela.

### 5.4 Orçamento (US4)

```text
  Limites copiados de novembro.

  Categoria        Realizado    Limite     %    Diferença
  Alimentação         177,90    800,00   22%       622,10
  ━━━━━━━━━──────────────────────────────────
  Lazer                64,00     50,00  128%      − 14,00
  ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━ (vermelha)
  Academia  arquivada   0,00    120,00    0%       120,00

  Definir limite para outra categoria
```

- A barra tem 4px; preenchimento `--accent` até 100% e `--expense` acima disso (a barra cheia e o % em vermelho).
- Clicar no limite o transforma em campo de edição inline (Enter salva, Esc cancela). Limite vazio remove o limite.
- "Limites copiados de novembro." aparece só no primeiro acesso do mês em que a cópia ocorreu. O mês citado é o de origem, que pode não ser o anterior.
- Sem alerta, notificação ou modal ao estourar (RN-11).
- Estado vazio: "Nenhum limite definido para dezembro." + "Definir limite".

### 5.5 Categorias (US3)

```text
                                              [Nova categoria]
  Despesas                          Receitas
  Moradia      Renomear  Excluir    Salário      Renomear  Excluir
  Alimentação  Renomear  Excluir    Rendimentos  Renomear  Excluir
  ...                               Outros       Renomear  Excluir
  Academia arquivada  Desarquivar
```

- Duas colunas (uma em largura menor). As ações são links de texto, sem ícones.
- Ao excluir uma categoria com lançamentos, o diálogo avisa: "Academia tem lançamentos e será arquivada. Ela some dos novos lançamentos, mas continua no histórico." Botões: [Arquivar] Cancelar.
- Com recorrência ativa, a categoria não é excluída nem arquivada: "Academia tem uma recorrência ativa. Encerre a recorrência ou troque a categoria dela." Botão: [Fechar].
- Ao renomear, o nome vira campo inline. Nome duplicado: "Já existe uma categoria de despesa com esse nome."

### 5.6 Recorrências (US6)

```text
                                             [Nova recorrência]
  Descrição   Dia  Categoria     Valor        Status
  Aluguel      10  Moradia       − 1.500,00   Ativa                 Encerrar
  Streaming     5  Assinaturas   − 39,90      Ativa                 Encerrar
  Salário       5  Salário       + 5.000,00   Encerrada em 10/2026
```

- "Nova recorrência" abre o mesmo painel lateral, com os campos de recorrência: Data de início, Valor, Descrição, Categoria, Pagamento e Observação.
- Início no passado: o diálogo de confirmação (§7.3) aparece antes de criar.
- Encerrar pede confirmação: "Encerrar Aluguel? Os lançamentos já gerados continuam." [Encerrar] Cancelar.

### 5.7 Primeiro uso (US9)

```text
  Controle de Gastos

  Escolha a pasta onde seus dados vão ficar.
  O app guarda nela o arquivo de dados, os anexos e as cópias de segurança.
  Use uma pasta deste computador. Sincronizar com a nuvem
  enquanto o app está aberto pode danificar os dados.

  [Escolher pasta]
```

- Coluna estreita (máx. 480px), alinhada à esquerda e com recuo; sem barra lateral, sem ilustração.
- Se o usuário cancelar o diálogo do sistema, a tela continua igual, sem mensagem de erro.

### 5.8 Erro de inicialização (US9)

```text
  Não foi possível abrir seus dados

  Sem permissão para ler ou gravar em /home/x/Gastos.
  Nenhuma alteração foi feita.

  [Tentar novamente]  Escolher outra pasta  Abrir pasta de backups  Fechar
```

- A mensagem vem do mapa de códigos de [contracts/desktop-runtime.md](./contracts/desktop-runtime.md) §3.
- O botão principal é "Tentar novamente"; as outras ações são links e só aparecem quando fazem sentido para o código.
- "Detalhes técnicos" fica recolhido (para `UNKNOWN`).
- Se o app parar durante o uso (`BACKEND_STOPPED`), o título é "O app parou de responder". O que estava digitado no formulário se perde.

---

## 6. Teclado

| Tecla | Ação | Onde |
|-------|------|------|
| `N` | Novo lançamento | Qualquer tela, fora de campo de texto |
| `Esc` | Fecha painel, diálogo ou edição inline | Global |
| `Enter` | Salva o painel ou a edição inline | Dentro de campos |
| `Alt+←` / `Alt+→` | Mês anterior / próximo | Global |
| `/` | Foca o filtro de categoria | Lançamentos |
| `?` | Abre a ajuda de atalhos | Global |

- Atalhos de uma letra não disparam com o foco em `input`, `select` ou `textarea`.
- A ajuda (`?`) é um diálogo simples com esta tabela.
- O foco volta ao elemento que abriu o painel ou o diálogo quando ele fecha.

---

## 7. Diálogos

Todos com largura de 330px, fundo `--surface`, borda `--border-strong`, `--radius-dialog` e véu `--veil`. Esc fecha (equivale a Cancelar). O foco fica preso dentro do diálogo.

### 7.1 Alcance de série (FR-025)

```text
┌── Alterar lançamento recorrente ──────────┐
│ "Aluguel" faz parte de uma série.         │
│ Aplicar a alteração em:                   │
│                                           │
│ [Só este] [Este e os futuros] [Todos]     │
│                                Cancelar   │
└───────────────────────────────────────────┘
```

- Título: "Alterar…" ou "Excluir…" + "lançamento recorrente" ou "parcela (3/10)".
- O foco inicial fica em **Só este**, o único botão em `--accent`.
- Em parcela com o valor alterado, os botões "Este e os futuros" e "Todos" ficam desabilitados, com a nota: "O valor da parcela só pode mudar em 'Só este'."

### 7.2 Excluir lançamento avulso (FR-006)

"Excluir "Mercado" (R$ 45,90)? Esta ação não pode ser desfeita." Botões: [Excluir] (`--expense`) e Cancelar, com o foco em Cancelar.

### 7.3 Recorrência no passado (FR-022)

"Serão gerados 10 lançamentos (de 10/03/2026 a 10/12/2026). Confirmar?" Botões: [Gerar 10 lançamentos] e Cancelar. Cancelar não cria nada.

---

## 8. Textos

Regras: frases curtas, voz ativa, sem exclamação, sem emoji, sem "Ops", sem "Por favor". Datas `dd/mm/aaaa` e valores `1.234,56`.

| Situação | Texto |
|----------|-------|
| Valor inválido | Valor deve ser maior que zero. |
| Valor acima do teto | Valor máximo: 9.999.999,99. |
| Descrição vazia | Descrição obrigatória. |
| Sem categoria | Escolha uma categoria. |
| Categoria de outro tipo (API) | A categoria não corresponde ao tipo do lançamento. |
| Anexo de tipo errado | Use um arquivo PDF, JPG ou PNG. |
| Anexo grande | O arquivo passa de 10 MB. |
| Parcelas inválidas | O valor total é menor que o número de parcelas. |
| Categoria com recorrência ativa | Encerre a recorrência ou troque a categoria dela. |
| Falha de gravação | Não foi possível gravar. Verifique o espaço em disco. |
| Salvo | (sem mensagem: o item aparece na lista) |
| Lista vazia | Nenhum lançamento em dezembro. |
| Mês sem despesas | Nenhuma despesa em dezembro. |
| Orçamento vazio | Nenhum limite definido para dezembro. |
| Carregando (> 300 ms) | Carregando… |
| Erro de rede local | Não foi possível falar com o app. Tente novamente. |

---

## 9. Comportamentos técnicos

- **Valores:** `parseBRL` aceita `45`, `45,9`, `45,90`, `1.234,56` e `1234,56`; rejeita negativos, letras e mais de 2 casas. A conversão é sempre para centavos inteiros, sem `float` (T028).
- **Carregamento:** um indicador só aparece se a requisição passar de 300 ms (`useDelayedFlag`).
- **Tema:** os tokens são definidos em `:root` e redefinidos em `@media (prefers-color-scheme: dark)`.
- **Janela:** `minWidth: 1024`, `minHeight: 640` no `BrowserWindow`. Uma media query em 1200px troca o painel de "divide" para "cobre".
- **Foco:** `:focus-visible` com `--focus` em todo elemento interativo; nunca `outline: none` sem substituto.
- **Sem dependências de UI:** nada de biblioteca de componentes, ícones (os poucos ícones são SVG inline) ou gráficos.

---

## 10. Impactos nos outros documentos

Aplicados em 2026-12-28:

| Documento | Ajuste |
|-----------|--------|
| spec.md FR-027 | Categorias e recorrências em telas separadas (D25) |
| contracts/openapi.yaml | `Category.inUse` (§5.5); `GET /api/budgets/{yearMonth}` devolve `BudgetMonth` com `copiedFrom` (§5.4); `Entry.series.totalCents` (§5.3); mensagens de erro iguais às de §8; CORS com `app://gastos` e, no `dev`, `http://127.0.0.1:5173` |
| contracts/desktop-runtime.md | Frontend servido por `app://gastos`; janela mínima 1024×640 |
| research.md R-12, R-13, R-14 | CORS por origem; sem Recharts e sem biblioteca de UI; protocolo `app://` |
| plan.md | Dependências do frontend sem Recharts |
| tasks.md | T019, T021, T026, T030, T038, T053, T061, T065, T070, T072 ajustadas; seção "Pontos de entrada do frontend" (F1–F6) |

Pendente (fica para a fase de frontend):

| Item | Onde |
|------|------|
| Remover `recharts` de `frontend/package.json` | T053 |
| Responder os itens de UI das checklists com base neste documento | `dominio.md` CHK009–CHK013, `seguranca-nfr.md` CHK012–CHK014 |
