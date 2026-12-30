import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, apiBlob } from './client';
import type { components } from './schema';

export type EntryType = components['schemas']['EntryType'];
export type PaymentMethod = components['schemas']['PaymentMethod'];
export type EntryInput = components['schemas']['EntryInput'];

/** Como o backend devolve: id e categoria sempre presentes. */
export type Entry = components['schemas']['Entry'] & {
  id: number;
  categoryName: string;
  categoryArchived: boolean;
};

export const PAYMENT_METHODS: [PaymentMethod, string][] = [
  ['PIX', 'Pix'],
  ['DEBIT', 'Débito'],
  ['CREDIT', 'Crédito'],
  ['CASH', 'Dinheiro'],
  ['BOLETO', 'Boleto'],
  ['OTHER', 'Outro'],
];

export const entriesKey = ['entries'] as const;

export function useEntries(month: string, categoryId?: number) {
  return useQuery({
    queryKey: [...entriesKey, month, categoryId ?? 'all'],
    queryFn: ({ signal }) => api<Entry[]>('/api/entries', { query: { month, categoryId }, signal }),
  });
}

/** Toda mudança recarrega as listas de lançamentos e as categorias (o `inUse` pode mudar). */
function useInvalidate() {
  const client = useQueryClient();
  return () =>
    Promise.all([
      client.invalidateQueries({ queryKey: entriesKey }),
      client.invalidateQueries({ queryKey: ['categories'] }),
    ]);
}

export function useCreateEntry() {
  const invalidate = useInvalidate();
  return useMutation({
    mutationFn: (input: EntryInput) => api<Entry>('/api/entries', { method: 'POST', body: input }),
    onSuccess: invalidate,
  });
}

export function useUpdateEntry() {
  const invalidate = useInvalidate();
  return useMutation({
    mutationFn: ({ id, input }: { id: number; input: EntryInput }) =>
      api<Entry[]>(`/api/entries/${id}`, { method: 'PUT', body: input }),
    onSuccess: invalidate,
  });
}

export function useDeleteEntry() {
  const invalidate = useInvalidate();
  return useMutation({
    mutationFn: (id: number) => api<{ deleted: number }>(`/api/entries/${id}`, { method: 'DELETE' }),
    onSuccess: invalidate,
  });
}

export function useUploadAttachment() {
  const invalidate = useInvalidate();
  return useMutation({
    mutationFn: ({ id, file }: { id: number; file: File }) => {
      const form = new FormData();
      form.append('file', file);
      return api<Entry>(`/api/entries/${id}/attachment`, { method: 'PUT', body: form });
    },
    onSuccess: invalidate,
  });
}

export function useRemoveAttachment() {
  const invalidate = useInvalidate();
  return useMutation({
    mutationFn: (id: number) => api(`/api/entries/${id}/attachment`, { method: 'DELETE' }),
    onSuccess: invalidate,
  });
}

/** Baixa o anexo com o token de sessão e entrega ao navegador como download. */
export async function downloadAttachment(entry: Entry): Promise<void> {
  const blob = await apiBlob(`/api/entries/${entry.id}/attachment`);
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = entry.attachment?.name ?? 'anexo';
  link.click();
  URL.revokeObjectURL(url);
}
