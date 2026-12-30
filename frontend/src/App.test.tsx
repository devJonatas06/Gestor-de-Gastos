import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { App } from './App';
import { addMonths, currentMonth, formatMonth } from './lib/dates';

const month = (delta: number) => formatMonth(addMonths(currentMonth(), delta));

beforeEach(() => {
  window.location.hash = '#/';
});

/** A tela de lançamentos usa TanStack Query; sem API configurada, ela só mostra o erro. */
function renderApp() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <App />
    </QueryClientProvider>,
  );
}

it('mostra a navegação e marca a tela ativa', async () => {
  renderApp();
  const nav = screen.getByRole('navigation', { name: 'Telas' });

  expect(within(nav).getAllByRole('link').map((a) => a.textContent)).toEqual([
    'Resumo', 'Lançamentos', 'Orçamento', 'Categorias', 'Recorrências',
  ]);
  expect(within(nav).getByRole('link', { name: 'Resumo' })).toHaveAttribute('aria-current', 'page');

  await userEvent.click(within(nav).getByRole('link', { name: 'Orçamento' }));

  expect(screen.getByRole('heading', { name: 'Orçamento' })).toBeInTheDocument();
  expect(within(nav).getByRole('link', { name: 'Resumo' })).not.toHaveAttribute('aria-current');
});

it('mantém o mês escolhido ao trocar de tela', async () => {
  renderApp();
  expect(screen.getByText(month(0))).toBeInTheDocument();

  await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
  await userEvent.click(screen.getByRole('link', { name: 'Lançamentos' }));

  expect(screen.getByText(month(-1))).toBeInTheDocument();
});

it('troca o mês com Alt e setas', async () => {
  renderApp();

  await userEvent.keyboard('{Alt>}{ArrowRight}{ArrowRight}{/Alt}');
  expect(screen.getByText(month(2))).toBeInTheDocument();

  await userEvent.keyboard('{Alt>}{ArrowLeft}{/Alt}');
  expect(screen.getByText(month(1))).toBeInTheDocument();
});

it('N leva para lançamentos', async () => {
  renderApp();
  await userEvent.keyboard('n');
  // Na US1, N abre a tela de lançamentos já com o painel de novo lançamento.
  expect(await screen.findByRole('heading', { name: 'Novo lançamento' })).toBeInTheDocument();
  expect(within(screen.getByRole('navigation', { name: 'Telas' })).getByRole('link', { name: 'Lançamentos' }))
    .toHaveAttribute('aria-current', 'page');
});

it('atalhos de uma letra não disparam em campos nem com modificador', async () => {
  render(<><App /><input aria-label="campo" /></>);

  await userEvent.type(screen.getByLabelText('campo'), 'n?');
  expect(screen.getByLabelText('campo')).toHaveValue('n?');
  screen.getByLabelText('campo').blur();
  await userEvent.keyboard('{Control>}n{/Control}');

  expect(screen.getByRole('heading', { name: 'Resumo' })).toBeInTheDocument();
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
});

it('? abre a ajuda, que bloqueia os outros atalhos até fechar', async () => {
  renderApp();
  await userEvent.keyboard('?');
  const help = screen.getByRole('dialog', { name: 'Atalhos' });
  expect(within(help).getByText('Novo lançamento')).toBeInTheDocument();

  await userEvent.keyboard('n');
  expect(screen.getByRole('heading', { name: 'Resumo' })).toBeInTheDocument();

  await userEvent.click(within(help).getByRole('button', { name: 'Fechar' }));
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
});

it.each([
  ['#/primeiro-uso', 'Controle de Gastos'],
  ['#/erro?code=DATABASE_CORRUPTED', 'Não foi possível abrir seus dados'],
])('%s não mostra barra lateral nem responde a atalhos', async (hash, title) => {
  window.location.hash = hash;
  renderApp();

  await userEvent.keyboard('n?');

  expect(screen.getByRole('heading', { name: title })).toBeInTheDocument();
  expect(screen.queryByRole('navigation')).not.toBeInTheDocument();
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
});

it('rota desconhecida volta ao resumo', () => {
  window.location.hash = '#/nao-existe';
  renderApp();
  expect(screen.getByRole('heading', { name: 'Resumo' })).toBeInTheDocument();
});
