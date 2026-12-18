import { useEffect } from 'react';

export function usePolling(ativo: boolean, tarefa: (signal: AbortSignal) => Promise<void>, intervalo = 4000) {
  useEffect(() => {
    if (!ativo) return;
    let timer: number | undefined;
    let controle: AbortController | undefined;
    let falhas = 0;
    let executando = false;
    let desmontado = false;
    async function rodar() {
      if (desmontado || document.hidden || executando) return;
      executando = true;
      const atual = new AbortController();
      controle = atual;
      try {
        await tarefa(atual.signal);
        falhas = 0;
      } catch {
        if (!atual.signal.aborted) falhas = Math.min(falhas + 1, 4);
      } finally {
        executando = false;
        if (!desmontado && !document.hidden) {
          timer = window.setTimeout(rodar, atual.signal.aborted ? 0 : intervalo * 2 ** falhas);
        }
      }
    }
    function visibilidade() {
      window.clearTimeout(timer);
      if (document.hidden) controle?.abort();
      else void rodar();
    }
    document.addEventListener('visibilitychange', visibilidade);
    void rodar();
    return () => {
      desmontado = true;
      document.removeEventListener('visibilitychange', visibilidade);
      window.clearTimeout(timer);
      controle?.abort();
    };
  }, [ativo, tarefa, intervalo]);
}
