import { useCallback, useEffect, useRef, useState } from 'react';
import { api, erroDe } from '../services/api';
import type { Item, Pagina } from '../types';
import { usePolling } from './usePolling';

type Atualizacao = Omit<Item, 'direcao' | 'texto' | 'criadaEm'>;

export function useMensagens(base: string, token: string, direcao: Item['direcao'], ativo = true) {
  const [itens, setItens] = useState<Item[]>([]);
  const [mais, setMais] = useState(false);
  const [erro, setErro] = useState('');
  const [carregando, setCarregando] = useState(true);
  const [anterior, setAnterior] = useState(false);
  const atuais = useRef<Item[]>([]);
  const ultimaConfirmacao = useRef(0);
  const cursor = useRef<number | null>(null);
  const vida = useRef<AbortController | null>(null);

  useEffect(() => {
    const controle = new AbortController();
    vida.current = controle;
    return () => controle.abort();
  }, []);

  const mesclar = useCallback((novos: Item[]) => {
    const unicos = new Map(atuais.current.map(item => [item.id, item]));
    novos.forEach(item => unicos.set(item.id, item));
    atuais.current = [...unicos.values()].sort((a, b) => a.id - b.id);
    setItens(atuais.current);
  }, []);

  const atualizar = useCallback(async (signal: AbortSignal) => {
    try {
      const dados = await api<Pagina<Item>>(base + '/mensagens', token, {
        params: cursor.current === null ? {} : { apos: cursor.current }, signal,
      });
      if (signal.aborted) return;
      if (cursor.current === null) setMais(dados.mais);
      cursor.current = dados.itens.at(-1)?.id ?? cursor.current ?? 0;
      mesclar(dados.itens);
      setCarregando(false);
      const max = atuais.current.findLast(m => m.direcao === direcao)?.id ?? 0;
      if (max > ultimaConfirmacao.current && !document.hidden) {
        await api(base + '/leitura', token, { method: 'POST', data: { ate: max, visivel: true }, signal });
        ultimaConfirmacao.current = max;
      }
      const ids = atuais.current.filter(m => m.status !== 'VISUALIZADA' || m.midiaPendente).slice(-60).map(m => m.id);
      if (ids.length) {
        const alteradas = await api<Atualizacao[]>(base + '/atualizacoes?ids=' + ids.join(','), token, { signal });
        if (!signal.aborted) {
          const porId = new Map(alteradas.map(item => [item.id, item]));
          atuais.current = atuais.current.map(item => ({ ...item, ...porId.get(item.id) }));
          setItens(atuais.current);
        }
      }
      if (!signal.aborted) setErro('');
    } catch (e) {
      if (!signal.aborted) { setErro(erroDe(e)); setCarregando(false); }
      throw e;
    }
  }, [base, token, direcao, mesclar]);

  usePolling(ativo, atualizar);

  async function carregarAnterior() {
    const antes = atuais.current[0]?.id;
    const signal = vida.current?.signal;
    if (!antes || anterior) return;
    setAnterior(true);
    try {
      const dados = await api<Pagina<Item>>(base + '/mensagens', token, { params: { antes }, signal });
      if (!signal?.aborted) { mesclar(dados.itens); setMais(dados.mais); setErro(''); }
    } catch (e) {
      if (!signal?.aborted) setErro(erroDe(e));
    } finally {
      if (!signal?.aborted) setAnterior(false);
    }
  }

  return { itens, mais, erro, carregando, anterior, carregarAnterior, mesclar };
}
