import { useEffect, useState } from 'react';
import { Button } from 'antd';
import { ExperimentOutlined } from '@ant-design/icons';
import { Caixa, ConversaView } from '../components/Interface';
import type { Estado } from '../types';
import { cenaInicial, operador, responderDemo, respostasDemo, type Cena } from './demoDados';

const chave = 'central:demo:v1';
function iniciar() {
  try { const salvo = sessionStorage.getItem(chave); if (salvo) return JSON.parse(salvo) as Cena; } catch { /* sessão em memória */ }
  return cenaInicial();
}

export default function Demo() {
  const [cena, setCena] = useState(iniciar);
  const [id, selecionar] = useState<number | null>(1042);
  const [busca, pesquisar] = useState('');
  const [estado, filtrar] = useState<Estado | ''>('');
  const conversa = cena.conversas.find(c => c.id === id);
  useEffect(() => {
    try { sessionStorage.setItem(chave, JSON.stringify(cena)); } catch { /* sessão em memória */ }
  }, [cena]);

  function abrir(novo: number | null) {
    selecionar(novo);
    if (novo) setCena(c => ({ ...c, conversas: c.conversas.map(i => i.id === novo ? { ...i, naoLidas: 0 } : i) }));
  }

  return <Caixa usuario={operador} selecionada={id} selecionar={abrir} busca={busca} pesquisar={pesquisar}
    estado={estado} filtrar={filtrar} conversas={cena.conversas.filter(c => (!estado || c.estado === estado) &&
      (c.contato.nome + ' ' + c.previa).toLocaleLowerCase('pt-BR').includes(busca.toLocaleLowerCase('pt-BR')))
      .sort((a, b) => b.atualizadaEm.localeCompare(a.atualizadaEm))}
    aviso={<div className="modo-demo"><span><ExperimentOutlined /> Demonstração · dados e status simulados</span>
      <Button href="/admin" size="small">Acessar painel</Button></div>}>
    {conversa && <ConversaView key={conversa.id} conversa={conversa} usuario={operador}
      linha={{ itens: cena.mensagens[conversa.id] ?? [] }} compor={{ respostas: respostasDemo,
        enviar: async texto => setCena(c => responderDemo(c, conversa.id, texto, new Date().toISOString())) }}
      acao={async acao => setCena(c => ({ ...c, conversas: c.conversas.map(i => i.id !== conversa.id ? i : {
        ...i, estado: acao === 'encerrar' ? 'ENCERRADO' : 'EM_ATENDIMENTO', atendenteId: operador.id, atendente: operador.nome,
      }) }))} />}
  </Caixa>;
}
