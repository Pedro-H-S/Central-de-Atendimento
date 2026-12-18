export type Perfil = 'ADMIN' | 'ATENDENTE';
export type Estado = 'AGUARDANDO' | 'EM_ATENDIMENTO' | 'ENCERRADO';
export type Status = 'PENDENTE' | 'ENVIADA' | 'ENTREGUE' | 'VISUALIZADA' | 'FALHA';
export type Canal = 'WEB' | 'WHATSAPP';
export type Pagina<T> = { itens: T[]; mais: boolean };
export type Pessoa = { id: number; nome: string; email: string; perfil: Perfil; ativo: boolean; departamentoId: number | null };
export type Ficha = { id: number; nome: string; canal: Canal; email: string | null; telefone: string | null; ativo: boolean };
export type Opcao = { id: number; nome: string; ativo: boolean };
export type Resposta = { id: number; atalho: string; conteudo: string; ativo: boolean };
export type Movimento = { id: number; autor: string; origem: string; destino: string; motivo: string | null; criadaEm: string };
export type Atendimento = {
  id: number; contato: Ficha; canal: Canal; estado: Estado; atendenteId: number | null; atendente: string | null;
  departamentoId: number | null; departamento: string | null; naoLidas: number; previa: string; atualizadaEm: string;
};
export type Arquivo = { id: number; nome: string; mime: string; tamanho: number };
export type Item = {
  id: number; direcao: 'ENTRADA' | 'SAIDA'; texto: string; status: Status; criadaEm: string;
  anexo?: Arquivo | null; midiaPendente?: boolean; erro?: string | null; resultadoIncerto?: boolean;
};
