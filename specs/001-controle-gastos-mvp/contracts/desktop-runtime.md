# Contrato: Electron ↔ backend ↔ interface

**Referências**: FR-033 a FR-036, R-11, R-12, R-14.

## 1. Inicialização do backend (Electron → backend)

O Electron inicia o JAR com o JRE embutido:

```text
<jre>/bin/java -jar backend.jar --app.data-dir=<pasta escolhida> --server.address=127.0.0.1 --server.port=0
```

Variável de ambiente: `GASTOS_SESSION_TOKEN=<64 hex>`, gerada pelo Electron a cada execução. Ela nunca é gravada em disco nem aparece em argumentos (que ficam visíveis em `ps`).

## 2. Sinal de pronto (backend → Electron, stdout)

Quando o servidor está no ar, o Flyway terminou e a recorrência já foi gerada, o backend escreve uma linha:

```text
GASTOS_READY {"port":53127}
```

O Electron só carrega a interface depois dessa linha. Timeout: 60 s, tratado como erro `STARTUP_TIMEOUT`.

## 3. Falha de inicialização (backend → Electron, stderr + código de saída)

Em qualquer falha antes do "pronto", o backend **não altera nada** e encerra com uma linha:

```text
GASTOS_ERROR {"code":"DATA_DIR_NOT_WRITABLE","path":"/home/x/Gastos"}
```

| Código | Saída | Quando | Mensagem na tela (pt-BR) |
|--------|-------|--------|--------------------------|
| `DATA_DIR_NOT_FOUND` | 10 | Pasta não existe | "A pasta de dados não foi encontrada: {path}. Escolha a pasta novamente." |
| `DATA_DIR_NOT_WRITABLE` | 11 | Sem leitura/escrita | "Sem permissão para ler ou gravar em {path}." |
| `DATABASE_CORRUPTED` | 12 | `integrity_check` ≠ ok | "O arquivo de dados está danificado. Nenhuma alteração foi feita." + caminho dos backups |
| `BACKUP_FAILED` | 13 | Falha ao criar backup pré-migração | "Não foi possível criar a cópia de segurança. A atualização foi cancelada." |
| `MIGRATION_FAILED` | 14 | Erro no Flyway | "A atualização dos dados falhou. Seus dados não foram alterados; há uma cópia em {backup}." |
| `STARTUP_TIMEOUT` | (Electron) | Sem `GASTOS_READY` em 60 s | "O app não conseguiu iniciar." |
| `UNKNOWN` | 1 | Outro erro | "Erro inesperado ao iniciar." + detalhe técnico recolhível |

A tela de erro oferece: **Tentar novamente**, **Escolher outra pasta** (só para códigos de pasta), **Abrir pasta de backups** e **Fechar**.

## 4. Ponte para a interface (preload, `contextBridge`)

```ts
window.gastos = {
  getApiConfig(): Promise<{ baseUrl: string; token: string }>;
  chooseDataDir(): Promise<string | null>;   // diálogo nativo; usado no primeiro uso e na tela de erro
  openPath(path: string): Promise<void>;      // abrir pasta de backups/anexo no sistema
}
```

Nada além disso é exposto (`nodeIntegration: false`, `contextIsolation: true`, `sandbox: true`).

O frontend é carregado de `app://gastos/index.html`, um protocolo registrado com `protocol.handle` que serve `resources/frontend/`. Essa é a única origem aceita pelo CORS do backend fora do perfil `dev` (R-12). Janela: `minWidth: 1024`, `minHeight: 640`.

## 5. Primeiro uso

1. O Electron lê `userData/config.json`. Se não houver `dataDir`, mostra a tela "Escolha onde guardar seus dados".
2. Pasta escolhida → grava `{ "dataDir": "..." }` e inicia o backend (§1).
3. O backend cria `gastos.db`, `attachments/` e `backups/` dentro da pasta.

## 6. Encerramento

Ao fechar a janela, o Electron envia SIGTERM (no Windows, `taskkill /PID`) e aguarda até 10 s. O Spring faz shutdown gracioso e fecha o SQLite.

## Layout da pasta de dados

```text
<dataDir>/
├── gastos.db
├── attachments/<uuid>.<pdf|jpg|png>
└── backups/gastos-<yyyyMMdd-HHmmss>-v<versão>.db
```
