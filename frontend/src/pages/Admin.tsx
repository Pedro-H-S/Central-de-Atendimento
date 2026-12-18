import { useCallback, useEffect, useRef, useState } from 'react';
import { Alert, Button, Form, Input, Modal, Select, Spin } from 'antd';
import { ArrowLeftOutlined, LockOutlined } from '@ant-design/icons';
import { Caixa, ConversaView, Marca } from '../components/Interface';
import { useMensagens } from '../hooks/useMensagens';
import { usePolling } from '../hooks/usePolling';
import { api, baixar, enviar, erroDe, gravarSessao, lerSessao, paginas, statusDe } from '../services/api';
import type { Atendimento, Estado, Movimento, Opcao, Pagina, Pessoa, Resposta } from '../types';
import { ContatoForm, Gestao } from './Gestao';

const chave = 'central:painel';

export default function Admin() {
  const [token, setToken] = useState(() => lerSessao(chave));
  const [usuario, setUsuario] = useState<Pessoa>();
  const [erro, setErro] = useState('');
  const [entrando, setEntrando] = useState(false);
  const [tentativa, reconectar] = useState(0);

  const sair = useCallback(() => {
    gravarSessao(chave, '');
    setToken('');
    setUsuario(undefined);
  }, []);

  useEffect(() => {
    if (!token || usuario) return;
    const c = new AbortController();
    void api<Pessoa>('/auth/me', token, { signal: c.signal })
      .then(setUsuario)
      .catch(e => { if (!c.signal.aborted) { setErro(erroDe(e)); if (statusDe(e) === 401) sair(); } });
    return () => c.abort();
  }, [token, usuario, sair, tentativa]);

  async function entrar(dados: { email: string; senha: string }) {
    setEntrando(true);
    setErro('');
    try {
      const resposta = await api<{ usuario: Pessoa; token: string }>('/auth/login', undefined, { method: 'POST', data: dados });
      gravarSessao(chave, resposta.token);
      setUsuario(resposta.usuario);
      setToken(resposta.token);
    } catch (e) { setErro(erroDe(e)); }
    finally { setEntrando(false); }
  }

  if (token && usuario) return <Painel token={token} usuario={usuario} sair={sair} />;
  return <main className="login">
    <section className="login-card">
      <Marca completa />
      <div className="login-icon"><LockOutlined /></div>
      <h1>Painel de atendimento</h1><p>Entre com sua conta de atendente ou administrador.</p>
      {erro && <Alert showIcon type="error" title={erro} />}
      {token ? <div className="login-espera">{erro ? <>
        <Button onClick={() => { setErro(''); reconectar(v => v + 1); }}>Tentar novamente</Button>
        <Button type="text" onClick={sair}>Sair</Button>
      </> : <Spin />}</div> : <Form layout="vertical" onFinish={entrar} requiredMark={false}>
        <Form.Item name="email" label="E-mail" rules={[{ required: true, type: 'email', message: 'Informe seu e-mail.' }]}>
          <Input placeholder="nome@exemplo.com" maxLength={190} autoComplete="username" />
        </Form.Item>
        <Form.Item name="senha" label="Senha" rules={[{ required: true, message: 'Informe sua senha.' }]}>
          <Input.Password autoComplete="current-password" maxLength={72} />
        </Form.Item>
        <Button block type="primary" htmlType="submit" loading={entrando}>Entrar</Button>
      </Form>}
      <Button type="link" href="/demo" icon={<ArrowLeftOutlined />}>Ver demonstração</Button>
    </section>
  </main>;
}

function Painel({ token, usuario, sair }: { token: string; usuario: Pessoa; sair: () => void }) {
  const [id, selecionar] = useState<number | null>(null);
  const [detalhe, setDetalhe] = useState<Atendimento>();
  const [lista, setLista] = useState<Pagina<Atendimento>>({ itens: [], mais: false });
  const [busca, setBusca] = useState('');
  const [estado, setEstado] = useState<Estado | ''>('');
  const [pagina, setPagina] = useState(0);
  const [gestao, setGestao] = useState(false);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState('');
  const [versao, recarregar] = useState(0);
  const atual = useCallback(async (signal: AbortSignal) => {
    try {
      const data = await api<Pagina<Atendimento>>('/conversas', token, { params: { busca, estado: estado || undefined, pagina }, signal });
      if (!signal.aborted) { setLista(data); setCarregando(false); setErro(''); }
      if (id !== null) {
        const d = data.itens.find(c => c.id === id) || await api<Atendimento>('/conversas/' + id, token, { signal });
        if (!signal.aborted) setDetalhe(d);
      }
    } catch (e) {
      if (!signal.aborted) {
        setCarregando(false);
        setErro(erroDe(e));
        if (statusDe(e) === 401) sair();
        else if (statusDe(e) === 404 && id !== null) { selecionar(null); setDetalhe(undefined); }
      }
      throw e;
    }
  }, [token, busca, estado, pagina, id, sair]);
  const poll = useCallback((signal: AbortSignal) => atual(signal), [atual, versao]); // eslint-disable-line react-hooks/exhaustive-deps
  usePolling(true, poll);

  function abrir(novo: number | null) {
    selecionar(novo);
    setDetalhe(lista.itens.find(c => c.id === novo));
  }

  return <Caixa usuario={usuario} conversas={lista.itens} selecionada={id} selecionar={abrir} sair={sair}
    busca={busca} pesquisar={texto => { setBusca(texto); setPagina(0); }}
    estado={estado} filtrar={novo => { setEstado(novo); setPagina(0); }}
    carregando={carregando} erro={erro} gestao={usuario.perfil === 'ADMIN' ? () => setGestao(true) : undefined}
    pagina={pagina} mais={lista.mais} paginar={setPagina}>
    {detalhe && detalhe.id === id && <PainelConversa key={id} token={token} usuario={usuario} conversa={detalhe}
      mudar={c => { setDetalhe(c); recarregar(v => v + 1); }} atualizar={() => recarregar(v => v + 1)}
      transferida={() => { abrir(null); recarregar(v => v + 1); }} />}
    {id === null && <div className="sem-conversa centralizado"><div className="sem-conversa-texto"><Marca />
      <h2>Selecione uma conversa</h2><p>Use a caixa de entrada para acompanhar a fila e retomar seus atendimentos.</p></div></div>}
    {gestao && <Gestao token={token} fechar={() => setGestao(false)} atualiza={() => recarregar(v => v + 1)} />}
  </Caixa>;
}

function PainelConversa({ token, usuario, conversa, mudar, transferida, atualizar }: {
  token: string; usuario: Pessoa; conversa: Atendimento; mudar: (c: Atendimento) => void;
  transferida: () => void; atualizar: () => void;
}) {
  const base = '/conversas/' + conversa.id;
  const linha = useMensagens(base, token, 'ENTRADA');
  const [respostas, setRespostas] = useState<Resposta[]>([]);
  const [dialogo, setDialogo] = useState<'' | 'transferir' | 'contato' | 'historico'>('');
  const [erro, setErro] = useState('');
  const tentativa = useRef<{ texto: string; arquivo?: File; chave: string } | null>(null);

  useEffect(() => {
    const c = new AbortController();
    void paginas<Resposta>('/respostas-rapidas', token, c.signal).then(setRespostas)
      .catch(e => { if (!c.signal.aborted) setErro(erroDe(e)); });
    return () => c.abort();
  }, [token]);

  async function acao(nome: string) {
    try {
      mudar(await api<Atendimento>(base + '/' + nome, token, { method: 'POST' }));
      setErro('');
    } catch (e) { setErro(erroDe(e)); atualizar(); }
  }

  async function postar(texto: string, arquivo?: File) {
    if (tentativa.current?.texto !== texto || tentativa.current.arquivo !== arquivo)
      tentativa.current = { texto, arquivo, chave: crypto.randomUUID() };
    try {
      const item = await enviar(base, token, texto, tentativa.current.chave, arquivo);
      tentativa.current = null;
      linha.mesclar([item]);
      atualizar();
    } catch (e) { throw new Error(erroDe(e), { cause: e }); }
  }

  return <>
    <ConversaView conversa={conversa} usuario={usuario} linha={{ ...linha, erro: erro || linha.erro, baixar: async a => {
      try { await baixar('/anexos/' + a.id, token, a.nome); } catch (e) { throw new Error(erroDe(e), { cause: e }); }
    } }} compor={{ respostas, enviar: postar, upload: true }} acao={acao}
      editar={() => setDialogo('contato')} transferir={() => setDialogo('transferir')} historico={() => setDialogo('historico')} />
    {dialogo === 'contato' && <Modal open title="Editar contato" footer={null} onCancel={() => setDialogo('')}>
      <ContatoForm token={token} contato={conversa.contato} salvar={contato => { mudar({ ...conversa, contato }); setDialogo(''); }} />
    </Modal>}
    {dialogo === 'transferir' && <Transferir base={base} token={token} fechar={() => setDialogo('')}
      transferida={() => { setDialogo(''); transferida(); }} />}
    {dialogo === 'historico' && <Historico base={base} token={token} fechar={() => setDialogo('')} />}
  </>;
}

function Transferir({ base, token, fechar, transferida }: { base: string; token: string; fechar: () => void; transferida: () => void }) {
  const [tipo, setTipo] = useState('usuario');
  const [opcoes, setOpcoes] = useState<Opcao[]>([]);
  const [erro, setErro] = useState('');
  const [ocupado, setOcupado] = useState(false);
  const [carregando, setCarregando] = useState(true);
  const [form] = Form.useForm();

  useEffect(() => {
    const c = new AbortController();
    void paginas<Opcao>('/destinos?departamentos=' + (tipo === 'departamento'), token, c.signal)
      .then(setOpcoes).catch(e => { if (!c.signal.aborted) setErro(erroDe(e)); })
      .finally(() => { if (!c.signal.aborted) setCarregando(false); });
    return () => c.abort();
  }, [token, tipo]);

  return <Modal title="Transferir atendimento" open onCancel={fechar} footer={null}>
    {erro && <Alert type="error" showIcon title={erro} />}
    <Form layout="vertical" form={form} onFinish={async ({ id, motivo }: { id: number; motivo?: string }) => {
      setOcupado(true);
      try {
        await api(base + '/transferencias', token, { method: 'POST', data: { [tipo + 'Id']: id, motivo } });
        transferida();
      } catch (e) { setErro(erroDe(e)); }
      finally { setOcupado(false); }
    }}>
      <Form.Item label="Transferir para"><Select value={tipo} onChange={t => {
        setTipo(t); setCarregando(true); form.resetFields(['id']); setErro('');
      }} options={[{ value: 'usuario', label: 'Atendente' }, { value: 'departamento', label: 'Departamento' }]} /></Form.Item>
      <Form.Item label="Destino" name="id" rules={[{ required: true, message: 'Selecione um destino.' }]}>
        <Select showSearch={{ optionFilterProp: 'label' }} loading={carregando} disabled={carregando}
          options={opcoes.map(o => ({ value: o.id, label: o.nome }))} /></Form.Item>
      <Form.Item label="Motivo (opcional)" name="motivo"><Input.TextArea maxLength={240} /></Form.Item>
      <Button type="primary" htmlType="submit" loading={ocupado}>Transferir</Button>
    </Form>
  </Modal>;
}

function Historico({ base, token, fechar }: { base: string; token: string; fechar: () => void }) {
  const [dados, setDados] = useState<Movimento[]>();
  const [erro, setErro] = useState('');
  useEffect(() => {
    const c = new AbortController();
    void paginas<Movimento>(base + '/transferencias', token, c.signal).then(setDados)
      .catch(e => { if (!c.signal.aborted) setErro(erroDe(e)); });
    return () => c.abort();
  }, [base, token]);

  return <Modal title="Histórico de transferências" open footer={null} onCancel={fechar}>
    {erro ? <Alert type="error" title={erro} /> : !dados ? <Spin /> : !dados.length ? <p>Nenhuma transferência registrada.</p> :
      <ul className="movimentos">{dados.map(d => <li key={d.id}><strong>{d.origem} → {d.destino}</strong>
        <p>{d.autor} · {new Date(d.criadaEm).toLocaleString('pt-BR')}</p>{d.motivo && <p>{d.motivo}</p>}</li>)}</ul>}
  </Modal>;
}
