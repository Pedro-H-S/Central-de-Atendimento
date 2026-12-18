import type { Atendimento, Item, Pessoa, Resposta } from '../types';

export const operador: Pessoa = { id: 7, nome: 'Beatriz Ramos', email: 'beatriz@example.test', perfil: 'ATENDENTE', ativo: true, departamentoId: 1 };

export type Cena = { conversas: Atendimento[]; mensagens: Record<number, Item[]> };
const hoje = new Date();
const horario = (h: number, m: number) => new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate(), h, m).toISOString();

export function cenaInicial(): Cena {
  const criar = (id: number, nome: string, email: string, previa: string, estado: Atendimento['estado'],
    atualizadaEm: string, naoLidas = 0, canal: Atendimento['canal'] = 'WEB'): Atendimento => ({
    id, contato: { id, nome, canal, email, telefone: null, ativo: true }, canal, estado, atendenteId: estado === 'AGUARDANDO' ? null : operador.id,
    atendente: estado === 'AGUARDANDO' ? null : operador.nome, departamento: estado === 'AGUARDANDO' ? null : 'Suporte', departamentoId: estado === 'AGUARDANDO' ? null : 1,
    naoLidas, previa, atualizadaEm,
  });
  const conversas = [
    criar(1042, 'Marina Costa', 'marina@example.test', 'Obrigada! Posso acompanhar o envio por aqui?', 'EM_ATENDIMENTO', horario(10, 42)),
    criar(1041, 'Rafael Almeida', 'rafael@example.test', 'Preciso atualizar o endereço da entrega.', 'AGUARDANDO', horario(10, 38), 1),
    criar(1040, 'Camila Ribeiro', 'camila@example.test', 'Como faço para acessar a segunda via?', 'AGUARDANDO', horario(10, 24), 1, 'WHATSAPP'),
    criar(1039, 'Lucas Martins', 'lucas@example.test', 'Certo, vou conferir e retorno.', 'EM_ATENDIMENTO', horario(10, 12)),
    criar(1038, 'Ana Souza', 'ana@example.test', 'Tudo resolvido. Obrigada pela ajuda!', 'ENCERRADO', horario(9, 55)),
    criar(1037, 'Gabriel Lima', 'gabriel@example.test', 'Recebi o comprovante por e-mail.', 'ENCERRADO', horario(9, 31), 0, 'WHATSAPP'),
  ];
  const mensagens: Record<number, Item[]> = {};
  for (const c of conversas) mensagens[c.id] = [{
    id: c.id * 10 + 9, direcao: 'ENTRADA', texto: c.previa, status: c.naoLidas ? 'ENVIADA' : 'VISUALIZADA', criadaEm: c.atualizadaEm,
  }];
  mensagens[1042].unshift(
    { id: 10421, direcao: 'ENTRADA', texto: 'Olá! Gostaria de saber se o meu pedido já foi separado para envio.', status: 'VISUALIZADA', criadaEm: horario(10, 35) },
    { id: 10422, direcao: 'SAIDA', texto: 'Olá, Marina! Seu pedido já foi separado e está aguardando a coleta da transportadora.', status: 'VISUALIZADA', criadaEm: horario(10, 39) },
    { id: 10423, direcao: 'SAIDA', texto: 'Assim que sair para entrega, você recebe o código de rastreamento.', status: 'VISUALIZADA', criadaEm: horario(10, 39) },
  );
  return { conversas, mensagens };
}

export function responderDemo(cena: Cena, id: number, texto: string, agora: string): Cena {
  const mensagem: Item = { id: Date.parse(agora), texto, criadaEm: agora, direcao: 'SAIDA', status: 'ENTREGUE' };
  return {
    conversas: cena.conversas.map(c => c.id === id ? { ...c, previa: texto, atualizadaEm: agora } : c),
    mensagens: { ...cena.mensagens, [id]: [...(cena.mensagens[id] ?? []), mensagem] },
  };
}

export const respostasDemo: Resposta[] = [
  { id: 1, atalho: 'Primeiro contato', conteudo: 'Olá! Como posso ajudar você hoje?', ativo: true },
  { id: 2, atalho: 'Acompanhamento', conteudo: 'Vou verificar e retorno com uma atualização por aqui.', ativo: true },
];
