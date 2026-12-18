import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { Alert, Button, Dropdown, Empty, Input, Modal, Spin, Tooltip } from 'antd';
import {
  ArrowDownOutlined, ArrowLeftOutlined, CheckCircleOutlined, CheckOutlined,
  CloudDownloadOutlined, FileOutlined, HistoryOutlined, InfoCircleOutlined, LoadingOutlined,
  LogoutOutlined, MailOutlined, MessageOutlined, PaperClipOutlined, SearchOutlined, SendOutlined,
  SettingOutlined, SwapOutlined, ThunderboltOutlined, UserOutlined, WhatsAppOutlined,
} from '@ant-design/icons';
import type { Arquivo, Atendimento, Estado, Item, Pessoa, Resposta } from '../types';

export const estados: Record<Estado, string> = {
  AGUARDANDO: 'Aguardando', EM_ATENDIMENTO: 'Em atendimento', ENCERRADO: 'Encerrado',
};
const hora = new Intl.DateTimeFormat('pt-BR', { hour: '2-digit', minute: '2-digit' });
const dia = new Intl.DateTimeFormat('pt-BR', { day: 'numeric', month: 'long' });

export function Marca({ completa = false }: { completa?: boolean }) {
  return <div className="marca"><span className="simbolo"><MessageOutlined /></span>{completa && <span>Central<span className="marca-secundaria"> de Atendimento</span></span>}</div>;
}

export function Avatar({ nome, id = 0, grande = false }: { nome: string; id?: number; grande?: boolean }) {
  return <span aria-hidden className={`avatar cor-${id % 5} ${grande ? 'avatar-grande' : ''}`}>
    {nome.trim().split(/\s+/).slice(0, 2).map(p => p[0]).join('').toUpperCase()}
  </span>;
}

export type ComporProps = {
  enviar: (texto: string, arquivo?: File) => Promise<void>; upload?: boolean; respostas?: Resposta[];
  placeholder?: string;
};

export function Compor({ enviar, upload, respostas = [], placeholder = 'Escreva uma mensagem…' }: ComporProps) {
  const [texto, setTexto] = useState('');
  const [arquivo, setArquivo] = useState<File>();
  const [ocupado, setOcupado] = useState(false);
  const [erro, setErro] = useState('');
  const input = useRef<HTMLInputElement>(null);
  const emEnvio = useRef(false);
  async function submeter(e?: FormEvent) {
    e?.preventDefault();
    if (emEnvio.current || (!texto.trim() && !arquivo)) return;
    emEnvio.current = true;
    setOcupado(true);
    try { await enviar(texto, arquivo); setTexto(''); setArquivo(undefined); setErro(''); }
    catch (ex) { setErro(ex instanceof Error ? ex.message : 'Falha no envio.'); }
    finally { emEnvio.current = false; setOcupado(false); }
  }

  return <form className="compor" onSubmit={submeter}>
    {erro && <Alert type="error" showIcon title={erro} />}
    {arquivo && <div className="arquivo-selecionado"><FileOutlined /> {arquivo.name}
      <Button size="small" type="text" onClick={() => setArquivo(undefined)}>Remover</Button></div>}
    <div className="compor-caixa">
      <Input.TextArea aria-label="Mensagem" placeholder={placeholder} maxLength={4000} value={texto} autoSize={{ minRows: 1, maxRows: 5 }}
        disabled={ocupado} onChange={e => setTexto(e.target.value)} onPressEnter={e => {
          if (!e.shiftKey && !e.nativeEvent.isComposing) { e.preventDefault(); void submeter(); }
        }} />
      <div className="compor-acao">
        <div>
          {upload && <Tooltip title="Anexar PDF, PNG ou JPEG">
            <Button type="text" icon={<PaperClipOutlined />} aria-label="Anexar arquivo" onClick={() => input.current?.click()} />
          </Tooltip>}
          {respostas.length > 0 && <Dropdown trigger={['click']} menu={{
            items: respostas.map(r => ({ key: r.id, label: r.atalho })),
            onClick: ({ key }) => setTexto(respostas.find(r => r.id === Number(key))?.conteudo ?? ''),
          }}><Button type="text" icon={<ThunderboltOutlined />} aria-label="Respostas rápidas" /></Dropdown>}
        </div>
        <Button type="primary" htmlType="submit" icon={<SendOutlined />} loading={ocupado}
          disabled={!texto.trim() && !arquivo}>Enviar</Button>
      </div>
    </div>
    <input ref={input} hidden type="file" accept=".pdf,.png,.jpg,.jpeg" onChange={e => {
      const file = e.target.files?.[0];
      if (file && file.size > 5 * 1024 * 1024) setErro('Selecione um arquivo de até 5 MB.');
      else if (file) { setArquivo(file); setErro(''); }
      e.target.value = '';
    }} />
  </form>;
}

export type LinhaProps = {
  itens: Item[]; propria: Item['direcao']; carregando?: boolean; erro?: string;
  mais?: boolean; anterior?: boolean; carregarAnterior?: () => void; baixar?: (arquivo: Arquivo) => Promise<void>;
};

export function Linha({ itens, propria, carregando, erro, mais, anterior, carregarAnterior, baixar }: LinhaProps) {
  const scroll = useRef<HTMLDivElement>(null);
  const ultima = itens.at(-1)?.id;
  const [erroArquivo, setErroArquivo] = useState('');
  useEffect(() => {
    if (scroll.current) scroll.current.scrollTop = scroll.current.scrollHeight;
  }, [ultima]);

  return <div className="linha" ref={scroll} aria-label="Histórico de mensagens">
    {(erro || erroArquivo) && <Alert type="warning" showIcon title={erro || erroArquivo} />}
    {carregando && <div className="centralizado"><Spin /></div>}
    {!carregando && !itens.length && <div className="centralizado"><Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Nenhuma mensagem ainda" /></div>}
    {mais && <div className="data"><Button size="small" icon={<ArrowDownOutlined rotate={180} />} loading={anterior}
      onClick={carregarAnterior}>Carregar mensagens anteriores</Button></div>}
    {itens.map((item, i) => {
      const minha = item.direcao === propria;
      const quando = new Date(item.criadaEm);
      const mudouDia = i === 0 || dia.format(quando) !== dia.format(new Date(itens[i - 1].criadaEm));
      return <div key={item.id}>
        {mudouDia && <div className="data"><span>{dia.format(quando)}</span></div>}
        <div className={`mensagem ${minha ? 'minha' : ''}`}>
          {item.texto && <p>{item.texto}</p>}
          {item.anexo && <Button className="download" type="text" icon={<CloudDownloadOutlined />} onClick={() => {
            if (item.anexo && baixar) void baixar(item.anexo).catch(e => setErroArquivo(e instanceof Error ? e.message : 'Falha no download.'));
          }}>{item.anexo.nome}</Button>}
          {item.midiaPendente && <p>Processando arquivo…</p>}
          <div className="mensagem-rodape">
            <time dateTime={item.criadaEm}>{hora.format(quando)}</time>
            {minha && <Tooltip title={rotuloStatus(item)}><span className={item.status === 'VISUALIZADA' ? 'ciano' : ''} aria-label={rotuloStatus(item)}>
              {item.status === 'PENDENTE' ? <LoadingOutlined /> : item.status === 'FALHA' ? <InfoCircleOutlined />
                : item.status === 'ENVIADA' ? <CheckOutlined /> : <CheckCircleOutlined />}
            </span></Tooltip>}
          </div>
          {(item.erro || item.resultadoIncerto) && <p className="erro-mensagem">{item.erro || 'Aguardando confirmação da Meta.'}</p>}
        </div>
      </div>;
    })}
  </div>;
}

function rotuloStatus(item: Item) {
  if (item.resultadoIncerto) return 'Resultado incerto';
  return { PENDENTE: 'Pendente', ENVIADA: 'Enviada', ENTREGUE: 'Entregue', VISUALIZADA: 'Visualizada', FALHA: 'Falha' }[item.status];
}

export type ConversaViewProps = {
  conversa: Atendimento; usuario: Pessoa; linha: Omit<LinhaProps, 'propria'>; compor: ComporProps;
  acao: (acao: string) => Promise<void>; transferir?: () => void; editar?: () => void; historico?: () => void;
};

export function ConversaView({ conversa, usuario, linha, compor, acao, transferir, editar, historico }: ConversaViewProps) {
  const { contato } = conversa;
  const podeGerir = usuario.perfil === 'ADMIN' || conversa.atendenteId === usuario.id;
  const [info, setInfo] = useState(false);
  const [modal, contexto] = Modal.useModal();
  const acaoBotao = (nome: string) => {
    void modal.confirm({ title: nome === 'encerrar' ? 'Encerrar atendimento?' : 'Reabrir atendimento?',
      content: nome === 'encerrar' ? 'O histórico será preservado.' : 'A conversa voltará para os atendimentos ativos.',
      okText: nome === 'encerrar' ? 'Encerrar' : 'Reabrir', cancelText: 'Cancelar', onOk: () => acao(nome) });
  };
  return <>
    {contexto}
    <section className="conversa">
      <header className="conversa-topo">
        <div className="conversa-nome"><Avatar nome={contato.nome} id={contato.id} /><div>
          <h2>{contato.nome}</h2>
          <small>{conversa.canal === 'WEB' ? <MessageOutlined /> : <WhatsAppOutlined />}
            {conversa.canal === 'WEB' ? ' Chat web' : ' WhatsApp'}</small>
        </div></div>
        <div className="conversa-acoes">
          {conversa.estado === 'AGUARDANDO' && <Button onClick={() => void acao('assumir')}>Assumir</Button>}
          {podeGerir && conversa.estado === 'EM_ATENDIMENTO' && <Button icon={<CheckCircleOutlined />} onClick={() => acaoBotao('encerrar')}>Encerrar</Button>}
          {podeGerir && conversa.estado === 'ENCERRADO' && <Button onClick={() => acaoBotao('reabrir')}>Reabrir</Button>}
          {transferir && podeGerir && conversa.estado !== 'ENCERRADO' &&
            <Tooltip title="Transferir"><Button aria-label="Transferir" icon={<SwapOutlined />} onClick={transferir} /></Tooltip>}
          <Button className="mostrar-info" aria-label="Detalhes do contato" aria-expanded={info} icon={<InfoCircleOutlined />} onClick={() => setInfo(!info)} />
        </div>
      </header>
      <Linha {...linha} propria="SAIDA" />
      {podeGerir && conversa.estado === 'EM_ATENDIMENTO' ? <Compor {...compor} /> :
        <div className="compor bloqueado">{conversa.estado === 'ENCERRADO' ? 'Atendimento encerrado.' : 'Assuma o atendimento para responder.'}</div>}
    </section>
    <aside className={`detalhes ${info ? 'detalhes-abertos' : ''}`}>
      <header><h3>Detalhes do contato</h3>{editar && <Button size="small" type="link" onClick={editar}>Editar</Button>}</header>
      <div className="perfil-contato"><Avatar nome={contato.nome} id={contato.id} grande /><h3>{contato.nome}</h3>
        <span className="origem">{conversa.canal === 'WEB' ? <MessageOutlined /> : <WhatsAppOutlined />}
          {conversa.canal === 'WEB' ? 'Chat web' : 'WhatsApp'}</span></div>
      <dl>
        <dt><MailOutlined /> E-mail</dt><dd>{contato.email || 'Não informado'}</dd>
        <dt><UserOutlined /> Telefone</dt><dd>{contato.telefone || 'Não informado'}</dd>
      </dl>
      <div className="detalhes-atendimento">
        <h3>Atendimento <span>#{conversa.id}</span></h3>
        <dl>
          <dt>Status</dt><dd><span className={`selo estado-${conversa.estado}`}><i />{estados[conversa.estado]}</span></dd>
          <dt>Responsável</dt><dd>{conversa.atendente || 'Sem atribuição'}</dd>
          <dt>Departamento</dt><dd>{conversa.departamento || 'Fila geral'}</dd>
        </dl>
        {historico && <Button block className="botao-historico" icon={<HistoryOutlined />} onClick={historico}>Transferências</Button>}
      </div>
    </aside>
  </>;
}

type CaixaProps = {
  usuario: Pessoa; conversas: Atendimento[]; selecionada: number | null; selecionar: (id: number | null) => void;
  busca: string; pesquisar: (texto: string) => void; estado: Estado | ''; filtrar: (estado: Estado | '') => void;
  carregando?: boolean; erro?: string; aviso?: ReactNode; children?: ReactNode; sair?: () => void;
  gestao?: () => void; pagina?: number; mais?: boolean; paginar?: (pagina: number) => void;
};

export function Caixa({ usuario, conversas, selecionada, selecionar, busca, pesquisar, estado, filtrar,
  carregando, erro, aviso, children, sair, gestao, pagina = 0, mais, paginar }: CaixaProps) {
  return <div className={`app ${selecionada !== null ? 'com-selecao' : ''}`}>
    <nav className="trilho" aria-label="Menu principal">
      <Marca />
      <div className="trilho-itens">
        <Tooltip title="Caixa de entrada" placement="right"><button className="trilho-ativo" aria-label="Caixa de entrada" onClick={() => selecionar(null)}><MessageOutlined /></button></Tooltip>
        {gestao && <Tooltip title="Cadastros" placement="right"><button aria-label="Cadastros" onClick={gestao}><SettingOutlined /></button></Tooltip>}
      </div>
      <div className="trilho-final">
        {sair && <Tooltip title="Sair" placement="right"><button aria-label="Sair" onClick={sair}><LogoutOutlined /></button></Tooltip>}
        <Tooltip title={usuario.nome} placement="right"><span><Avatar nome={usuario.nome} id={usuario.id} /></span></Tooltip>
      </div>
    </nav>
    <main className="principal">
      <header className="barra"><Marca completa />{aviso}<span className="barra-usuario"><i />{usuario.perfil === 'ADMIN' ? 'Administrador' : 'Atendente'}</span></header>
      {erro && <Alert banner type="warning" title={erro} />}
      <div className="grade">
        <section className="caixa" aria-label="Lista de conversas">
          <div className="caixa-topo">
            <div className="titulo-caixa"><h1>Caixa de entrada</h1><span>{conversas.length}</span></div>
            <Input prefix={<SearchOutlined />} aria-label="Buscar conversas" placeholder="Buscar conversas" allowClear maxLength={100}
              value={busca} onChange={e => pesquisar(e.target.value)} />
            <div className="filtros" aria-label="Filtrar por status">
              {([['', 'Todas'], ['AGUARDANDO', 'Fila'], ['EM_ATENDIMENTO', 'Ativas'], ['ENCERRADO', 'Encerradas']] as const)
                .map(([valor, texto]) => <button className={estado === valor ? 'filtro-ativo' : ''} aria-pressed={estado === valor}
                  key={valor} onClick={() => filtrar(valor)}>{texto}</button>)}
            </div>
          </div>
          <div className="lista">
            {carregando && <div className="centralizado"><Spin /></div>}
            {!carregando && !conversas.length && <div className="centralizado"><Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Nenhuma conversa encontrada" /></div>}
            {conversas.map(c => <button key={c.id} className={`cartao ${selecionada === c.id ? 'selecionado' : ''}`}
              aria-current={selecionada === c.id ? 'true' : undefined} onClick={() => selecionar(c.id)}>
              <Avatar nome={c.contato.nome} id={c.contato.id} />
              <span className="cartao-corpo"><strong>{c.contato.nome}</strong><span>{c.previa || 'Aguardando a primeira mensagem'}</span>
                <small><i className={'ponto estado-' + c.estado} />{estados[c.estado]} <span>·</span>
                  {c.canal === 'WEB' ? 'Web' : 'WhatsApp'}</small></span>
              <span className="cartao-meta"><time dateTime={c.atualizadaEm}>{hora.format(new Date(c.atualizadaEm))}</time>
                {c.naoLidas > 0 && <span className="nao-lidas" aria-label={c.naoLidas + ' não lidas'}>{c.naoLidas > 99 ? '99+' : c.naoLidas}</span>}</span>
            </button>)}
          </div>
          {paginar && (pagina > 0 || mais) && <div className="paginacao">
            <Button size="small" disabled={!pagina} onClick={() => paginar(pagina - 1)}>Anterior</Button>
            <span>{pagina + 1}</span>
            <Button size="small" disabled={!mais} onClick={() => paginar(pagina + 1)}>Próxima</Button>
          </div>}
        </section>
        {selecionada !== null && <Button className="voltar-lista" icon={<ArrowLeftOutlined />} onClick={() => selecionar(null)}>Conversas</Button>}
        {children ?? <div className="sem-conversa centralizado"><Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Selecione uma conversa" /></div>}
      </div>
    </main>
  </div>;
}
