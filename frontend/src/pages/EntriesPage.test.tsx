import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import type { Category } from '../api/categories';
import { resetApiConfig } from '../api/client';
import type { Entry, EntryInput } from '../api/entries';
import { MonthProvider } from '../components/MonthContext';
import { currentMonth, monthName } from '../lib/dates';
import { EntriesPage } from './EntriesPage';

const month = currentMonth();
const CATEGORIES: Category[] = [
  { id: 1, name: 'Alimentação', type: 'EXPENSE', archived: false, inUse: true },
  { id: 4, name: 'Lazer', type: 'EXPENSE', archived: false, inUse: false },
  { id: 10, name: 'Salário', type: 'INCOME', archived: false, inUse: true },
];

let entries: Entry[];
let calls: { method: string; url: URL; body?: unknown }[];

function entry(id: number, input: Partial<Entry>): Entry {
  return {
    id, date: `${month}-10`, amountCents: 4590, type: 'EXPENSE', description: 'Mercado', categoryId: 1,
    categoryName: 'Alimentação', categoryArchived: false, paymentMethod: 'PIX', note: null, attachment: null,
    series: null, ...input,
  };
}

/** API em memória: o suficiente para a tela de lançamentos. */
async function fakeApi(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const url = new URL(input instanceof Request ? input.url : String(input));
  const method = init?.method ?? 'GET';
  const body = typeof init?.body === 'string' ? (JSON.parse(init.body) as unknown) : undefined;
  calls.push({ method, url, body });
  const json = (status: number, data: unknown) => new Response(JSON.stringify(data), { status });
  const id = Number(url.pathname.split('/')[3]);

  if (url.pathname === '/api/categories') {
    return json(200, CATEGORIES);
  }
  if (url.pathname === '/api/entries' && method === 'GET') {
    const filter = url.searchParams.get('categoryId');
    return json(200, entries.filter((e) => !filter || e.categoryId === Number(filter)));
  }
  if (url.pathname === '/api/entries' && method === 'POST') {
    const data = body as EntryInput;
    const created = entry(100 + entries.length, { ...data, categoryName: CATEGORIES.find((c) => c.id === data.categoryId)?.name });
    entries = [created, ...entries];
    return json(201, created);
  }
  if (method === 'DELETE') {
    entries = entries.filter((e) => e.id !== id);
    return json(200, { deleted: 1 });
  }
  return json(404, { detail: 'Não encontrado.', code: 'NOT_FOUND' });
}

function renderPage(state?: unknown) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <MonthProvider>
        <MemoryRouter initialEntries={[{ pathname: '/lancamentos', state }]}>
          <EntriesPage />
        </MemoryRouter>
      </MonthProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  entries = [];
  calls = [];
  vi.stubGlobal('fetch', vi.fn(fakeApi));
  vi.stubEnv('VITE_API_URL', 'http://127.0.0.1:8080');
  vi.stubEnv('VITE_API_TOKEN', 'dev');
  resetApiConfig();
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

it('mostra o estado vazio do mês e do filtro', async () => {
  renderPage();
  expect(await screen.findByText(`Nenhum lançamento em ${monthName(month)}.`)).toBeInTheDocument();

  await screen.findByRole('option', { name: 'Lazer' });
  await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Lazer');

  expect(await screen.findByText(`Nenhum lançamento de Lazer em ${monthName(month)}.`)).toBeInTheDocument();
  expect(calls.some((c) => c.url.searchParams.get('categoryId') === '4')).toBe(true);
});

it('lista com sinal no valor e marca o anexo', async () => {
  entries = [
    entry(2, { description: 'Salário', type: 'INCOME', amountCents: 500000, categoryId: 10, categoryName: 'Salário' }),
    entry(1, { description: 'Farmácia', amountCents: 8940, attachment: { name: 'nota.pdf', missing: false } }),
  ];
  renderPage();

  const rows = await screen.findAllByRole('row');
  expect(rows).toHaveLength(3);
  expect(within(rows[1]!).getByText('+ 5.000,00')).toBeInTheDocument();
  expect(within(rows[2]!).getByText('− 89,40')).toBeInTheDocument();
  expect(within(rows[2]!).getByRole('img', { name: 'com anexo' })).toBeInTheDocument();
  expect(screen.getByText('2 lançamentos')).toBeInTheDocument();
});

it('cria um lançamento pelo painel aberto com N e fecha ao salvar', async () => {
  renderPage({ newEntry: true });
  expect(await screen.findByRole('heading', { name: 'Novo lançamento' })).toBeInTheDocument();
  await screen.findAllByRole('option', { name: 'Alimentação' }); // filtro e formulário

  await userEvent.type(screen.getByLabelText('Valor'), '45,9');
  await userEvent.type(screen.getByLabelText('Descrição'), 'Padaria');
  await userEvent.selectOptions(screen.getByLabelText('Categoria', { selector: 'select:not(#entries-filter)' }), 'Alimentação');
  await userEvent.selectOptions(screen.getByLabelText('Pagamento'), 'Pix');
  await userEvent.click(screen.getByRole('button', { name: 'Salvar' }));

  expect(await screen.findByText('Padaria')).toBeInTheDocument();
  expect(screen.queryByRole('heading', { name: 'Novo lançamento' })).not.toBeInTheDocument();
  expect(calls.find((c) => c.method === 'POST')?.body).toMatchObject({ amountCents: 4590, description: 'Padaria' });
});

it('exclui depois de confirmar, com o foco inicial em Cancelar', async () => {
  entries = [entry(1, { description: 'Mercado', amountCents: 4590 })];
  renderPage();

  await userEvent.click(await screen.findByText('Mercado'));
  await userEvent.click(screen.getByRole('button', { name: 'Excluir' }));

  const dialog = screen.getByRole('dialog');
  expect(dialog).toHaveTextContent('Excluir "Mercado" (R$ 45,90)? Esta ação não pode ser desfeita.');
  expect(within(dialog).getByRole('button', { name: 'Cancelar' })).toHaveFocus();

  await userEvent.click(within(dialog).getByRole('button', { name: 'Excluir' }));

  expect(await screen.findByText(`Nenhum lançamento em ${monthName(month)}.`)).toBeInTheDocument();
  expect(calls.some((c) => c.method === 'DELETE' && c.url.pathname === '/api/entries/1')).toBe(true);
});

it('Esc fecha o painel de edição', async () => {
  entries = [entry(1, {})];
  renderPage();
  await userEvent.click(await screen.findByText('Mercado'));
  expect(screen.getByRole('heading', { name: 'Editar lançamento' })).toBeInTheDocument();

  await userEvent.keyboard('{Escape}');

  expect(screen.queryByRole('heading', { name: 'Editar lançamento' })).not.toBeInTheDocument();
});
