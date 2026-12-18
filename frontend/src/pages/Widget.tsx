import { useCallback, useRef, useState } from 'react';
import { Alert, Button, Form, Input, Spin } from 'antd';
import { ArrowRightOutlined, MessageOutlined } from '@ant-design/icons';
import { Compor, Linha, Marca } from '../components/Interface';
import { useMensagens } from '../hooks/useMensagens';
import { usePolling } from '../hooks/usePolling';
import { api, baixar, enviar, erroDe, gravarSessao, lerSessao, statusDe } from '../services/api';
import type { Estado } from '../types';

type EstadoWidget = { conversaId: number; estado: Estado; upload: boolean };
const chave = 'central:widget';
const base = '/publico';

export default function Widget() {
  const [token, setToken] = useState(() => lerSessao(chave));
  const [estado, setEstado] = useState<EstadoWidget>();
  const [erro, setErro] = useState('');
  const [aviso, setAviso] = useState(false);
  const [iniciando, setIniciando] = useState(false);

  const atualizar = useCallback(async (signal: AbortSignal) => {
    try {
      const data = await api<EstadoWidget>(base + '/estado', token, { signal });
      if (!signal.aborted) { setEstado(data); setErro(''); }
    } catch (e) {
      if (!signal.aborted) {
        setErro(erroDe(e));
        if (statusDe(e) === 401) { setToken(''); setEstado(undefined); gravarSessao(chave, ''); }
      }
      throw e;
    }
  }, [token]);
  usePolling(Boolean(token), atualizar);

  async function iniciar(dados: { nome: string; email?: string }) {
    setIniciando(true);
    try {
      const sessao = await api<{ token: string }>(base + '/sessoes', undefined, { method: 'POST', data: { ...dados, email: dados.email || null } });
      setAviso(!gravarSessao(chave, sessao.token));
      setToken(sessao.token);
      setErro('');
    } catch (e) { setErro(erroDe(e)); }
    finally { setIniciando(false); }
  }

  return <main className="widget">
    <header className="widget-topo"><Marca /><div><h1>Atendimento</h1><span><MessageOutlined /> Chat web</span></div></header>
    {aviso && <Alert banner type="info" title="Neste navegador, a sessão dura até você fechar ou atualizar o chat." />}
    {erro && <Alert banner type="warning" title={erro} />}
    {!token ? <div className="widget-inicio">
      <h2>Como podemos ajudar?</h2>
      <p>Seu nome e as mensagens serão armazenados para este atendimento. Evite enviar dados sensíveis.</p>
      <Form layout="vertical" onFinish={iniciar} requiredMark={false}>
        <Form.Item name="nome" label="Seu nome" rules={[{ required: true, whitespace: true, message: 'Informe seu nome.' }]}>
          <Input maxLength={100} autoComplete="name" />
        </Form.Item>
        <Form.Item name="email" label="E-mail (opcional)" rules={[{ type: 'email', message: 'Informe um e-mail válido.' }]}>
          <Input maxLength={190} autoComplete="email" />
        </Form.Item>
        <Button block type="primary" htmlType="submit" loading={iniciando} icon={<ArrowRightOutlined />}>Iniciar conversa</Button>
      </Form>
    </div> : estado ? <WidgetConversa key={estado.conversaId} token={token} estado={estado} atualizar={atualizar} /> :
      <div className="centralizado"><Spin /></div>}
  </main>;
}

function WidgetConversa({ token, estado, atualizar }: {
  token: string; estado: EstadoWidget; atualizar: (signal: AbortSignal) => Promise<void>;
}) {
  const linha = useMensagens(base, token, 'SAIDA');
  const tentativa = useRef<{ texto: string; arquivo?: File; chave: string } | null>(null);

  async function postar(texto: string, arquivo?: File) {
    if (tentativa.current?.texto !== texto || tentativa.current.arquivo !== arquivo)
      tentativa.current = { texto, arquivo, chave: crypto.randomUUID() };
    try {
      const item = await enviar(base, token, texto, tentativa.current.chave, arquivo);
      tentativa.current = null;
      if (estado.estado === 'ENCERRADO') void atualizar(new AbortController().signal).catch(() => {});
      else linha.mesclar([item]);
    } catch (e) { throw new Error(erroDe(e), { cause: e }); }
  }

  return <>
    {estado.estado === 'ENCERRADO' && <Alert banner type="info" title="Atendimento encerrado. Sua próxima mensagem inicia um novo atendimento." />}
    <Linha {...linha} propria="ENTRADA" baixar={async a => {
      try { await baixar(base + '/anexos/' + a.id, token, a.nome); } catch (e) { throw new Error(erroDe(e), { cause: e }); }
    }} />
    <Compor enviar={postar} upload={estado.upload} />
  </>;
}
