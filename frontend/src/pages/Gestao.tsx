import { useEffect, useState } from 'react';
import { Alert, Button, Checkbox, Drawer, Form, Input, Modal, Select, Space, Spin, Tabs } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { api, erroDe, paginas } from '../services/api';
import type { Ficha, Opcao, Pagina, Pessoa, Resposta } from '../types';

type Registro = Ficha | Opcao | Pessoa | Resposta;
type Tipo = 'usuarios' | 'departamentos' | 'respostas-rapidas' | 'contatos';
const rotulos: Record<Tipo, string> = {
  usuarios: 'Usuários', departamentos: 'Departamentos', 'respostas-rapidas': 'Respostas rápidas', contatos: 'Contatos',
};
type FichaEntrada = { nome: string; email?: string; telefone?: string };
const nomeRules = [{ required: true, whitespace: true, message: 'Informe um valor.' }];

export function ContatoForm({ token, contato, salvar }: { token: string; contato?: Ficha; salvar: (contato: Ficha) => void }) {
  const [erro, setErro] = useState('');
  const [ocupado, setOcupado] = useState(false);
  return <Form layout="vertical" initialValues={contato} onFinish={async (v: FichaEntrada) => {
    setOcupado(true);
    try { salvar(await api<Ficha>('/contatos' + (contato ? '/' + contato.id : ''), token, {
      method: contato ? 'PUT' : 'POST', data: { ...v, email: v.email || null, telefone: v.telefone || null },
    })); }
    catch (e) { setErro(erroDe(e)); }
    finally { setOcupado(false); }
  }}>
    {erro && <Alert type="error" showIcon title={erro} />}
    <Form.Item name="nome" label="Nome" rules={nomeRules}><Input maxLength={100} /></Form.Item>
    <Form.Item name="email" label="E-mail" rules={[{ type: 'email' }]}><Input maxLength={190} /></Form.Item>
    <Form.Item name="telefone" label="Telefone"><Input maxLength={32} disabled={contato?.canal === 'WHATSAPP'} /></Form.Item>
    <Button type="primary" htmlType="submit" loading={ocupado}>Salvar</Button>
  </Form>;
}

export function Gestao({ token, fechar, atualiza }: { token: string; fechar: () => void; atualiza: () => void }) {
  const [tipo, setTipo] = useState<Tipo>('contatos');
  return <Drawer title="Cadastros" open onClose={fechar} size="large">
    <Tabs activeKey={tipo} onChange={valor => setTipo(valor as Tipo)}
      items={Object.entries(rotulos).map(([key, label]) => ({ key, label }))} />
    <Lista key={tipo} tipo={tipo} token={token} atualiza={atualiza} />
  </Drawer>;
}

function Lista({ tipo, token, atualiza }: { tipo: Tipo; token: string; atualiza: () => void }) {
  const [dados, setDados] = useState<Pagina<Registro>>();
  const [pagina, setPagina] = useState(0);
  const [busca, setBusca] = useState('');
  const [aberto, setAberto] = useState(false);
  const [registro, setRegistro] = useState<Registro>();
  const [erro, setErro] = useState('');
  const [versao, setVersao] = useState(0);
  const [modal, contexto] = Modal.useModal();

  useEffect(() => {
    const c = new AbortController();
    void api<Pagina<Registro>>('/' + tipo, token, {
      params: { pagina, busca: tipo === 'contatos' ? busca : undefined, todas: tipo === 'respostas-rapidas' ? true : undefined },
      signal: c.signal,
    }).then(data => { if (!c.signal.aborted) { setDados(data); setErro(''); } })
      .catch(e => { if (!c.signal.aborted) setErro(erroDe(e)); });
    return () => c.abort();
  }, [tipo, token, pagina, busca, versao]);

  function editar(item?: Registro) { setRegistro(item); setAberto(true); }
  function salvo() { setAberto(false); setVersao(v => v + 1); atualiza(); }

  return <>
    {contexto}
    <div className="gestao-topo">
      {tipo === 'contatos' && <Input.Search placeholder="Buscar contatos" maxLength={100} allowClear
        onSearch={texto => { setBusca(texto); setPagina(0); }} />}
      <Button type="primary" icon={<PlusOutlined />} onClick={() => editar()}>Novo cadastro</Button>
    </div>
    {erro && <Alert showIcon type="error" title={erro} />}
    {!dados && !erro && <Spin />}
    {dados && <ul className="lista-gestao">
      {!dados.itens.length && <li>Nenhum registro encontrado.</li>}
      {dados.itens.map(item => <li key={item.id}>
        <div><strong>{'nome' in item ? item.nome : item.atalho}</strong>
          {'email' in item && item.email && <small>{item.email}</small>}
          {!item.ativo && <small>Inativo</small>}</div>
        <Space wrap>
          <Button size="small" onClick={() => editar(item)}>Editar</Button>
          {tipo === 'contatos' && item.ativo && <Button size="small" danger onClick={() => {
            void modal.confirm({ title: 'Desativar contato?', content: 'O histórico será preservado.',
              okText: 'Desativar', cancelText: 'Cancelar', onOk: async () => {
                try { await api('/contatos/' + item.id, token, { method: 'DELETE' }); salvo(); }
                catch (e) { setErro(erroDe(e)); }
              } });
          }}>Desativar</Button>}
        </Space>
      </li>)}
    </ul>}
    {(pagina > 0 || dados?.mais) && <div className="paginacao">
      <Button disabled={!pagina} onClick={() => setPagina(pagina - 1)}>Anterior</Button>
      <span>{pagina + 1}</span><Button disabled={!dados?.mais} onClick={() => setPagina(pagina + 1)}>Próxima</Button>
    </div>}
    {aberto && <Modal open onCancel={() => setAberto(false)} footer={null} title={registro ? 'Editar cadastro' : 'Novo cadastro'}>
      {tipo === 'contatos' ? <ContatoForm token={token} contato={registro as Ficha | undefined} salvar={salvo} /> :
        <CadastroForm token={token} tipo={tipo} registro={registro} salvo={salvo} />}
    </Modal>}
  </>;
}

function CadastroForm({ tipo, token, registro, salvo }: { tipo: Tipo; token: string; registro?: Registro; salvo: () => void }) {
  const [departamentos, setDepartamentos] = useState<Opcao[]>([]);
  const [erro, setErro] = useState('');
  const [ocupado, setOcupado] = useState(false);
  useEffect(() => {
    if (tipo !== 'usuarios') return;
    const c = new AbortController();
    void paginas<Opcao>('/destinos?departamentos=true', token, c.signal).then(setDepartamentos)
      .catch(e => { if (!c.signal.aborted) setErro(erroDe(e)); });
    return () => c.abort();
  }, [tipo, token]);

  return <Form layout="vertical" initialValues={registro || { ativo: true, perfil: 'ATENDENTE' }}
    onFinish={async (data: Record<string, unknown>) => {
      setOcupado(true);
      try {
        if (data.senha === '') delete data.senha;
        await api('/' + tipo + (registro ? '/' + registro.id : ''), token, { method: registro ? 'PUT' : 'POST', data });
        salvo();
      } catch (e) { setErro(erroDe(e)); }
      finally { setOcupado(false); }
    }}>
    {erro && <Alert type="error" showIcon title={erro} />}
    {tipo === 'respostas-rapidas' ? <>
      <Form.Item name="atalho" label="Atalho" rules={nomeRules}><Input maxLength={60} /></Form.Item>
      <Form.Item name="conteudo" label="Mensagem" rules={nomeRules}><Input.TextArea rows={4} maxLength={4000} /></Form.Item>
    </> : <Form.Item name="nome" label="Nome" rules={nomeRules}><Input maxLength={100} /></Form.Item>}
    {tipo === 'usuarios' && <>
      <Form.Item name="email" label="E-mail" rules={[{ required: true, type: 'email' }]}><Input maxLength={190} /></Form.Item>
      <Form.Item name="senha" label={registro ? 'Nova senha (opcional)' : 'Senha'} rules={[{ required: !registro, min: 12 }]}>
        <Input.Password maxLength={72} autoComplete="new-password" /></Form.Item>
      <Form.Item name="perfil" label="Perfil" rules={[{ required: true }]}>
        <Select options={[{ value: 'ADMIN', label: 'Administrador' }, { value: 'ATENDENTE', label: 'Atendente' }]} />
      </Form.Item>
      <Form.Item name="departamentoId" label="Departamento"><Select allowClear options={departamentos.map(d => ({ value: d.id, label: d.nome }))} /></Form.Item>
    </>}
    <Form.Item name="ativo" valuePropName="checked"><Checkbox>Ativo</Checkbox></Form.Item>
    <Button type="primary" htmlType="submit" loading={ocupado}>Salvar</Button>
  </Form>;
}
