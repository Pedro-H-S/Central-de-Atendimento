import axios, { type AxiosRequestConfig } from 'axios';
import type { Item, Pagina } from '../types';

const http = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || '/api', timeout: 12000 });
export async function api<T>(url: string, token?: string, config?: AxiosRequestConfig) {
  const resposta = await http.request<T>({ ...config, url, headers: token ? { Authorization: 'Bearer ' + token } : {} });
  return resposta.data;
}

export function erroDe(erro: unknown) {
  if (axios.isAxiosError(erro)) {
    const mensagem = erro.response?.data?.mensagem;
    if (typeof mensagem === 'string') return mensagem;
    if (erro.response?.status === 401) return 'Sessão inválida ou expirada.';
    if (erro.response?.status === 403 || erro.response?.status === 404) return 'Este registro está indisponível para você.';
    if (erro.response?.status === 429) return 'Muitas solicitações. Aguarde e tente novamente.';
  }
  return 'Não foi possível concluir a solicitação. Tente novamente.';
}

export function statusDe(erro: unknown) {
  return axios.isAxiosError(erro) ? erro.response?.status : undefined;
}

export function enviar(base: string, token: string, texto: string, clientId: string, arquivo?: File) {
  const mensagem = { texto, clientId };
  if (!arquivo) return api<Item>(base + '/mensagens', token, { method: 'POST', data: mensagem });
  const data = new FormData();
  data.append('mensagem', new Blob([JSON.stringify(mensagem)], { type: 'application/json' }));
  data.append('arquivo', arquivo);
  return api<Item>(base + '/mensagens', token, { method: 'POST', data });
}

export async function paginas<T>(url: string, token: string, signal?: AbortSignal): Promise<T[]> {
  const itens: T[] = [];
  for (let pagina = 0; ; pagina++) {
    const separador = url.includes('?') ? '&' : '?';
    const dados = await api<Pagina<T>>(url + separador + 'pagina=' + pagina, token, { signal });
    itens.push(...dados.itens);
    if (!dados.mais) return itens;
  }
}

export async function baixar(url: string, token: string, nome: string) {
  const blob = await api<Blob>(url, token, { responseType: 'blob' });
  const href = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = href;
  link.download = nome;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(href), 1000);
}

export function lerSessao(chave: string) {
  try { return sessionStorage.getItem(chave) ?? ''; } catch { return ''; }
}

export function gravarSessao(chave: string, valor: string) {
  try {
    if (valor) sessionStorage.setItem(chave, valor);
    else sessionStorage.removeItem(chave);
    return true;
  } catch { return false; }
}
