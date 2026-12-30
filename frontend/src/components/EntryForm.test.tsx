import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { Category } from '../api/categories';
import { ApiError } from '../api/client';
import type { Entry } from '../api/entries';
import { EntryForm } from './EntryForm';

const CATEGORIES: Category[] = [
  { id: 1, name: 'Alimentação', type: 'EXPENSE', archived: false, inUse: true },
  { id: 2, name: 'Saúde', type: 'EXPENSE', archived: false, inUse: false },
  { id: 3, name: 'Antiga', type: 'EXPENSE', archived: true, inUse: true },
  { id: 10, name: 'Salário', type: 'INCOME', archived: false, inUse: true },
];

function renderForm(props: Partial<Parameters<typeof EntryForm>[0]> = {}) {
  const onSubmit = vi.fn();
  render(
    <EntryForm
      categories={CATEGORIES}
      defaultDate="2026-12-28"
      onSubmit={onSubmit}
      onCancel={vi.fn()}
      {...props}
    />,
  );
  return { onSubmit };
}

const options = (label: string) =>
  within(screen.getByLabelText(label)).getAllByRole('option').map((option) => option.textContent);

async function fillValid() {
  await userEvent.type(screen.getByLabelText('Valor'), '1.234,5');
  await userEvent.type(screen.getByLabelText('Descrição'), 'Mercado');
  await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Alimentação');
  await userEvent.selectOptions(screen.getByLabelText('Pagamento'), 'Pix');
}

it('começa com despesa, a data padrão e o foco no valor', () => {
  renderForm();
  expect(screen.getByRole('button', { name: 'Despesa' })).toHaveAttribute('aria-pressed', 'true');
  expect(screen.getByLabelText('Data')).toHaveValue('28/12/2026');
  expect(screen.getByLabelText('Valor')).toHaveFocus();
});

it('lista só as categorias ativas do tipo escolhido e limpa a escolha ao trocar o tipo', async () => {
  renderForm();
  expect(options('Categoria')).toEqual(['Escolha', 'Alimentação', 'Saúde']);

  await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Saúde');
  await userEvent.click(screen.getByRole('button', { name: 'Receita' }));

  expect(options('Categoria')).toEqual(['Escolha', 'Salário']);
  expect(screen.getByLabelText('Categoria')).toHaveValue('');
});

it('na edição mantém a categoria atual mesmo arquivada', () => {
  const entry: Entry = {
    id: 7, date: '2026-12-01', amountCents: 4590, type: 'EXPENSE', description: 'Feira', categoryId: 3,
    categoryName: 'Antiga', categoryArchived: true, paymentMethod: 'CASH', note: null, attachment: null, series: null,
  };
  renderForm({ entry });
  expect(options('Categoria')).toEqual(['Escolha', 'Alimentação', 'Saúde', 'Antiga (arquivada)']);
  expect(screen.getByLabelText('Valor')).toHaveValue('45,90');
});

it('mostra um erro obrigatório por vez, na ordem dos campos', async () => {
  const { onSubmit } = renderForm();
  const save = screen.getByRole('button', { name: 'Salvar' });

  await userEvent.click(save);
  expect(screen.getByRole('alert')).toHaveTextContent('Valor deve ser maior que zero.');
  expect(screen.getByLabelText('Valor')).toHaveFocus();

  await userEvent.type(screen.getByLabelText('Valor'), '10');
  await userEvent.click(save);
  expect(screen.getByRole('alert')).toHaveTextContent('Descrição obrigatória.');

  await userEvent.type(screen.getByLabelText('Descrição'), '   ');
  await userEvent.click(save);
  expect(screen.getByRole('alert')).toHaveTextContent('Descrição obrigatória.');

  await userEvent.type(screen.getByLabelText('Descrição'), 'Pão');
  await userEvent.click(save);
  expect(screen.getByRole('alert')).toHaveTextContent('Escolha uma categoria.');

  await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Alimentação');
  await userEvent.click(save);
  expect(screen.getByRole('alert')).toHaveTextContent('Escolha a forma de pagamento.');

  expect(screen.getAllByRole('alert')).toHaveLength(1);
  expect(onSubmit).not.toHaveBeenCalled();
});

it('lê o valor em BRL, formata ao sair do campo e envia centavos', async () => {
  const { onSubmit } = renderForm();
  await fillValid();
  await userEvent.tab();
  expect(screen.getByLabelText('Valor')).toHaveValue('1.234,50');

  await userEvent.click(screen.getByRole('button', { name: 'Salvar' }));

  expect(onSubmit).toHaveBeenCalledWith(
    {
      date: '2026-12-28', amountCents: 123450, type: 'EXPENSE', description: 'Mercado', categoryId: 1,
      paymentMethod: 'PIX', note: null,
    },
    { kind: 'keep' },
  );
});

it('recusa valor inválido e acima do teto', async () => {
  renderForm();
  const amount = screen.getByLabelText('Valor');
  const save = screen.getByRole('button', { name: 'Salvar' });

  await userEvent.type(amount, '12,345');
  await userEvent.click(save);
  expect(screen.getByRole('alert')).toHaveTextContent('Valor deve ser maior que zero.');

  await userEvent.clear(amount);
  await userEvent.type(amount, '10.000.000,00');
  await userEvent.click(save);
  expect(screen.getByRole('alert')).toHaveTextContent('Valor máximo: 9.999.999,99.');
});

it('não mostra um erro antigo do backend ao abrir o formulário', () => {
  const error = new ApiError(422, 'CATEGORY_TYPE_MISMATCH', 'A categoria não corresponde ao tipo do lançamento.');
  renderForm({ serverError: error });
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
});

it('aponta no campo o erro que o backend devolve depois de enviar', async () => {
  const onSubmit = vi.fn();
  const props = { categories: CATEGORIES, defaultDate: '2026-12-28', onSubmit, onCancel: vi.fn() };
  const { rerender } = render(<EntryForm {...props} />);
  await fillValid();
  await userEvent.click(screen.getByRole('button', { name: 'Salvar' }));

  const error = new ApiError(422, 'CATEGORY_TYPE_MISMATCH', 'A categoria não corresponde ao tipo do lançamento.');
  rerender(<EntryForm {...props} serverError={error} />);

  expect(screen.getByRole('alert')).toHaveTextContent('A categoria não corresponde ao tipo do lançamento.');
  expect(screen.getByLabelText('Categoria')).toHaveAttribute('aria-invalid', 'true');
});

it('recusa anexo de outro tipo ou acima de 10 MB antes de enviar', async () => {
  renderForm();
  const input = screen.getByLabelText('Arquivo anexo');

  await userEvent.upload(input, new File(['x'], 'programa.exe'), { applyAccept: false });
  expect(screen.getByRole('alert')).toHaveTextContent('Use um arquivo PDF, JPG ou PNG.');

  const big = new File(['x'], 'grande.pdf');
  Object.defineProperty(big, 'size', { value: 10 * 1024 * 1024 + 1 });
  await userEvent.upload(input, big);
  expect(screen.getByRole('alert')).toHaveTextContent('O arquivo passa de 10 MB.');

  await userEvent.upload(input, new File(['%PDF'], 'nota.pdf'));
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  expect(screen.getByText('nota.pdf')).toBeInTheDocument();
});
