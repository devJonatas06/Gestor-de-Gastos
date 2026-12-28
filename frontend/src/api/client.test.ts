import { api, ApiError, resetApiConfig } from './client';

const fetchMock = vi.fn<typeof fetch>();

function respond(status: number, body?: unknown) {
  fetchMock.mockResolvedValueOnce(new Response(body === undefined ? null : JSON.stringify(body), { status }));
}

beforeEach(() => {
  fetchMock.mockReset();
  vi.stubGlobal('fetch', fetchMock);
  vi.stubEnv('VITE_API_URL', 'http://127.0.0.1:8080');
  vi.stubEnv('VITE_API_TOKEN', 'dev');
  resetApiConfig();
});

afterEach(() => {
  delete window.gastos;
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

function sentHeaders(): Headers {
  return new Headers(fetchMock.mock.calls[0]?.[1]?.headers);
}

it('usa a porta e o token do Electron quando existem', async () => {
  const getApiConfig = vi.fn().mockResolvedValue({ baseUrl: 'http://127.0.0.1:53127', token: 'abc' });
  window.gastos = { getApiConfig, chooseDataDir: vi.fn(), openPath: vi.fn() };
  respond(200, []);
  respond(200, []);

  await api('/api/categories', { query: { type: 'EXPENSE', includeArchived: true, month: undefined } });
  await api('/api/categories');

  expect(fetchMock.mock.calls[0]?.[0]).toBe('http://127.0.0.1:53127/api/categories?type=EXPENSE&includeArchived=true');
  expect(sentHeaders().get('X-Session-Token')).toBe('abc');
  expect(getApiConfig).toHaveBeenCalledTimes(1);
});

it('usa as variáveis do Vite fora do Electron e envia JSON', async () => {
  respond(201, { id: 1 });

  await expect(api('/api/entries', { method: 'POST', body: { amountCents: 4590 } })).resolves.toEqual({ id: 1 });

  expect(fetchMock.mock.calls[0]?.[1]).toMatchObject({ method: 'POST', body: '{"amountCents":4590}' });
  expect(sentHeaders().get('X-Session-Token')).toBe('dev');
  expect(sentHeaders().get('Content-Type')).toBe('application/json');
});

it('deixa o navegador definir o cabeçalho de um anexo', async () => {
  respond(200, {});
  const form = new FormData();

  await api('/api/entries/1/attachment', { method: 'PUT', body: form });

  expect(fetchMock.mock.calls[0]?.[1]?.body).toBe(form);
  expect(sentHeaders().has('Content-Type')).toBe(false);
});

it('aceita resposta sem corpo', async () => {
  respond(204);
  await expect(api('/api/budgets/2026-12/1', { method: 'DELETE' })).resolves.toBeUndefined();
});

it('transforma ProblemDetail em erro tipado', async () => {
  respond(422, {
    code: 'VALIDATION_ERROR',
    detail: 'Descrição obrigatória.',
    errors: [{ field: 'description', message: 'Descrição obrigatória.' }],
  });

  const error = await api('/api/entries', { method: 'POST', body: {} }).catch((e: unknown) => e);

  expect(error).toBeInstanceOf(ApiError);
  expect(error).toMatchObject({ status: 422, code: 'VALIDATION_ERROR', message: 'Descrição obrigatória.' });
  expect((error as ApiError).fieldErrors).toEqual({ description: 'Descrição obrigatória.' });
});

it('explica resposta de erro fora do formato', async () => {
  fetchMock.mockResolvedValueOnce(new Response('<html>', { status: 500 }));
  await expect(api('/api/health')).rejects.toMatchObject({ status: 500, code: 'UNEXPECTED_ERROR', message: 'Erro inesperado.' });
});

it('explica falha de conexão e busca a configuração de novo depois', async () => {
  const getApiConfig = vi.fn().mockResolvedValue({ baseUrl: 'http://127.0.0.1:1', token: 'abc' });
  window.gastos = { getApiConfig, chooseDataDir: vi.fn(), openPath: vi.fn() };
  fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'));
  respond(200, {});

  await expect(api('/api/health')).rejects.toMatchObject({
    code: 'NETWORK_ERROR',
    message: 'Não foi possível falar com o app. Tente novamente.',
  });
  await api('/api/health');

  expect(getApiConfig).toHaveBeenCalledTimes(2);
});

it('repassa o cancelamento sem virar erro de conexão', async () => {
  fetchMock.mockRejectedValueOnce(new DOMException('cancelado', 'AbortError'));
  await expect(api('/api/health', { signal: new AbortController().signal })).rejects.toMatchObject({ name: 'AbortError' });
});

it('avisa quando não há configuração', async () => {
  vi.stubEnv('VITE_API_URL', '');
  await expect(api('/api/health')).rejects.toMatchObject({ code: 'NETWORK_ERROR' });
});
