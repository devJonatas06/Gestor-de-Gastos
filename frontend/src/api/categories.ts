import { useQuery } from '@tanstack/react-query';
import { api } from './client';
import type { components } from './schema';

type EntryType = components['schemas']['EntryType'];

/** Como o backend devolve: todos os campos presentes. */
export interface Category {
  id: number;
  name: string;
  type: EntryType;
  archived: boolean;
  inUse: boolean;
}

export const categoriesKey = ['categories'] as const;

/** Todas as categorias, inclusive arquivadas; cada tela filtra o que precisa. */
export function useCategories() {
  return useQuery({
    queryKey: categoriesKey,
    queryFn: ({ signal }) => api<Category[]>('/api/categories', { query: { includeArchived: true }, signal }),
  });
}

/** Opções de um novo lançamento: só ativas do tipo (FR-012). `keepId` mantém a atual na edição. */
export function categoryOptions(categories: Category[], type: EntryType, keepId?: number): Category[] {
  return categories.filter((c) => c.type === type && (!c.archived || c.id === keepId));
}
