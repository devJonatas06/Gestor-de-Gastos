import type { components } from './schema';

type Problem = components['schemas']['Problem'];

export interface ApiConfig {
  baseUrl: string;
  token: string;
}

declare global {
  interface Window {
    /** Ponte do preload (contracts/desktop-runtime.md §4); não existe no navegador comum. */
    gastos?: {
      getApiConfig(): Promise<ApiConfig>;
      chooseDataDir(): Promise<string | null>;
      openPath(path: string): Promise<void>;
    };
  }
}

/** Erro da API; `message` já é o texto em pt-BR para mostrar ao usuário. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE';
  query?: Record<string, string | number | boolean | undefined>;
  body?: unknown;
  signal?: AbortSignal;
}

let config: Promise<ApiConfig> | undefined;

/** Porta e token mudam quando o backend reinicia; a próxima chamada busca de novo. */
export function resetApiConfig(): void {
  config = undefined;
}

async function loadConfig(): Promise<ApiConfig> {
  if (window.gastos) {
    return window.gastos.getApiConfig();
  }
  const baseUrl = import.meta.env.VITE_API_URL as string | undefined;
  const token = import.meta.env.VITE_API_TOKEN as string | undefined;
  if (!baseUrl || !token) {
    throw new Error('API não configurada');
  }
  return { baseUrl, token };
}

async function send(path: string, { method = 'GET', query = {}, body, signal }: RequestOptions): Promise<Response> {
  config ??= loadConfig();
  const { baseUrl, token } = await config;
  const url = new URL(path, baseUrl);
  for (const [name, value] of Object.entries(query)) {
    if (value !== undefined) {
      url.searchParams.set(name, String(value));
    }
  }
  const headers = new Headers({ 'X-Session-Token': token });
  const isForm = body instanceof FormData;
  if (body !== undefined && !isForm) {
    headers.set('Content-Type', 'application/json');
  }
  return fetch(url.toString(), {
    method,
    headers,
    body: isForm ? body : JSON.stringify(body),
    signal,
  });
}

async function toError(response: Response): Promise<ApiError> {
  const problem = (await response.json().catch(() => ({}))) as Problem;
  const fields = (problem.errors ?? []).map(({ field, message }) => [field ?? '', message ?? '']);
  return new ApiError(
    response.status,
    problem.code ?? 'UNEXPECTED_ERROR',
    problem.detail ?? 'Erro inesperado.',
    Object.fromEntries(fields) as Record<string, string>,
  );
}

async function request(path: string, options: RequestOptions): Promise<Response> {
  let response: Response;
  try {
    response = await send(path, options);
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error;
    }
    resetApiConfig();
    throw new ApiError(0, 'NETWORK_ERROR', 'Não foi possível falar com o app. Tente novamente.');
  }
  if (!response.ok) {
    throw await toError(response);
  }
  return response;
}

export async function api<T = void>(path: string, options: RequestOptions = {}): Promise<T> {
  const response = await request(path, options);
  return (response.status === 204 ? undefined : await response.json()) as T;
}

/** Para downloads: o arquivo vem como Blob, com o mesmo tratamento de erro. */
export async function apiBlob(path: string, options: RequestOptions = {}): Promise<Blob> {
  return (await request(path, options)).blob();
}
