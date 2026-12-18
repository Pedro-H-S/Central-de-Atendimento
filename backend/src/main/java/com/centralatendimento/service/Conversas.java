package com.centralatendimento.service;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.exception.Problema;
import com.centralatendimento.model.*;
import com.centralatendimento.model.Tipos.*;
import com.centralatendimento.repository.Registros;
import java.time.Instant;
import java.util.*;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Conversas {
    private final Registros dados;
    private final Identidade identidade;
    private final Anexos anexos;
    public static final int LIMITE = 30;

    public Conversas(Registros dados, Identidade identidade, Anexos anexos) {
        this.dados = dados;
        this.identidade = identidade;
        this.anexos = anexos;
    }

    @Transactional(readOnly = true)
    public Pagina<Atendimento> listar(Jwt jwt, String busca, Estado estado, int pagina) {
        Usuario u = identidade.atual(jwt);
        return Pagina.montar(dados.conversas(u, busca, estado, pagina, LIMITE), LIMITE, this::resumo);
    }

    @Transactional(readOnly = true)
    public Atendimento detalhe(Jwt jwt, Long id) {
        return resumo(autorizar(identidade.atual(jwt), dados.obter(Conversa.class, id)));
    }

    @Transactional
    public Atendimento acao(Jwt jwt, Long id, String acao) {
        Usuario u = identidade.atual(jwt);
        Conversa atual = autorizar(u, dados.obter(Conversa.class, id));
        if ("reabrir".equals(acao)) dados.travar(Contato.class, atual.contato.id);
        Conversa c = autorizar(u, dados.travar(Conversa.class, id));
        switch (acao) {
            case "assumir" -> {
                exigirEstado(c, Estado.AGUARDANDO);
                if (c.departamento != null && !c.departamento.ativo) throw Problema.conflito("Departamento inativo. Transfira primeiro.");
                c.atendente = u;
                c.mudarEstado(Estado.EM_ATENDIMENTO);
            }
            case "encerrar" -> {
                exigirResponsavel(u, c);
                exigirEstado(c, Estado.EM_ATENDIMENTO);
                c.mudarEstado(Estado.ENCERRADO);
            }
            case "reabrir" -> {
                exigirResponsavel(u, c);
                exigirEstado(c, Estado.ENCERRADO);
                if (dados.ativa(c.contato) != null) throw Problema.conflito("Já existe um atendimento ativo para este contato.");
                if (c.atendente == null || !c.atendente.ativo) {
                    c.atendente = null;
                    c.mudarEstado(Estado.AGUARDANDO);
                } else c.mudarEstado(Estado.EM_ATENDIMENTO);
            }
            default -> throw Problema.ausente();
        }
        return resumo(c);
    }

    @Transactional
    public Atendimento transferir(Jwt jwt, Long id, Destino destino) {
        Usuario u = identidade.atual(jwt);
        Conversa c = autorizar(u, dados.travar(Conversa.class, id));
        exigirResponsavel(u, c);
        if (c.estado == Estado.ENCERRADO) throw Problema.conflito("Reabra o atendimento antes de transferir.");
        if ((destino.usuarioId() == null) == (destino.departamentoId() == null))
            throw Problema.invalido("Selecione um usuário ou um departamento.");
        Transferencia movimento = new Transferencia();
        movimento.conversa = c;
        movimento.autor = u;
        movimento.origem = destinoAtual(c);
        movimento.motivo = destino.motivo();
        if (destino.usuarioId() != null) {
            Usuario novo = dados.travar(Usuario.class, destino.usuarioId());
            if (novo == null || !novo.ativo || novo.departamento != null && !novo.departamento.ativo)
                throw Problema.invalido("Usuário indisponível para transferência.");
            c.atendente = novo;
            c.departamento = novo.departamento;
            c.mudarEstado(Estado.EM_ATENDIMENTO);
        } else {
            Departamento dep = dados.travar(Departamento.class, destino.departamentoId());
            if (dep == null || !dep.ativo) throw Problema.invalido("Departamento indisponível.");
            c.atendente = null;
            c.departamento = dep;
            c.mudarEstado(Estado.AGUARDANDO);
        }
        movimento.destino = destinoAtual(c);
        dados.inserir(movimento);
        return resumo(c);
    }

    @Transactional(readOnly = true)
    public Pagina<Movimento> historico(Jwt jwt, Long id, int pagina) {
        autorizar(identidade.atual(jwt), dados.obter(Conversa.class, id));
        return Pagina.montar(dados.historico(id, pagina, LIMITE), LIMITE,
                t -> new Movimento(t.id, t.autor.nome, t.origem, t.destino, t.motivo, t.criadaEm));
    }

    @Transactional(readOnly = true)
    public Pagina<Item> ler(Jwt jwt, Long id, Long apos, Long antes) {
        autorizar(identidade.atual(jwt), dados.obter(Conversa.class, id));
        return pagina(id, apos, antes);
    }

    @Transactional(readOnly = true)
    public List<Atualizacao> atualizacoes(Jwt jwt, Long id, List<Long> ids) {
        autorizar(identidade.atual(jwt), dados.obter(Conversa.class, id));
        return atualizacoes(id, ids);
    }

    @Transactional
    public void confirmar(Jwt jwt, Long id, Confirmar recibo) {
        Conversa c = autorizar(identidade.atual(jwt), dados.travar(Conversa.class, id));
        confirmar(c, Direcao.ENTRADA, recibo);
    }

    @Transactional
    public Item responder(Jwt jwt, Long id, Enviar entrada, Anexos.Conteudo arquivo, boolean whatsappHabilitado) {
        Usuario u = identidade.atual(jwt);
        Conversa c = autorizar(u, dados.travar(Conversa.class, id));
        exigirResponsavel(u, c);
        Mensagem existente = dados.idempotente(id, Direcao.SAIDA, entrada.clientId());
        if (existente != null) return Item.de(existente);
        exigirEstado(c, Estado.EM_ATENDIMENTO);
        if (c.canal == Canal.WHATSAPP) {
            if (!whatsappHabilitado) throw Problema.conflito("Integração WhatsApp desativada.");
            if (c.contato.ultimaEntrada == null || c.contato.ultimaEntrada.plusSeconds(86400).isBefore(Instant.now()))
                throw Problema.conflito("Janela de 24 horas encerrada. A Meta exige um template aprovado.");
        }
        return Item.de(salvar(c, u, Direcao.SAIDA, entrada, arquivo));
    }

    @Transactional(readOnly = true)
    public ResponseEntity<Resource> arquivo(Jwt jwt, Long id) {
        Anexo a = dados.obter(Anexo.class, id);
        autorizar(identidade.atual(jwt), a == null ? null : a.mensagem.conversa);
        return anexos.baixar(a);
    }

    Conversa autorizar(Usuario u, Conversa c) {
        if (c == null) throw Problema.ausente();
        if (u.perfil == Perfil.ADMIN) return c;
        if (c.atendente != null && Objects.equals(c.atendente.id, u.id)) return c;
        if (c.atendente == null && c.estado == Estado.AGUARDANDO && (c.departamento == null ||
                c.departamento.ativo && u.departamento != null && Objects.equals(c.departamento.id, u.departamento.id))) return c;
        throw Problema.ausente();
    }

    Conversa nova(Contato contato) {
        Conversa c = new Conversa();
        c.contato = contato;
        c.canal = contato.canal;
        dados.inserir(c);
        return c;
    }

    Pagina<Item> pagina(Long id, Long apos, Long antes) {
        if (apos != null && antes != null) throw Problema.invalido("Use apenas um cursor.");
        Pagina<Item> pagina = Pagina.montar(dados.mensagens(id, apos, antes, LIMITE), LIMITE, Item::de);
        return apos == null ? new Pagina<>(pagina.itens().reversed(), pagina.mais()) : pagina;
    }

    List<Atualizacao> atualizacoes(Long id, List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        return dados.atualizacoes(id, ids).stream().map(Atualizacao::de).toList();
    }

    void confirmar(Conversa c, Direcao direcao, Confirmar recibo) {
        Mensagem limite = dados.obter(Mensagem.class, recibo.ate());
        if (limite == null || !Objects.equals(limite.conversa.id, c.id) || limite.direcao != direcao)
            throw Problema.ausente();
        if (c.canal == Canal.WEB || recibo.visivel()) {
            dados.confirmar(c.id, direcao, recibo.ate(), recibo.visivel() ? Status.VISUALIZADA : Status.ENTREGUE);
        }
    }

    Mensagem salvar(Conversa c, Usuario u, Direcao direcao, Enviar entrada, Anexos.Conteudo arquivo) {
        String texto = Objects.requireNonNullElse(entrada.texto(), "").strip();
        if (texto.isEmpty() && arquivo == null) throw Problema.invalido("Escreva uma mensagem ou selecione um arquivo.");
        if (c.canal == Canal.WHATSAPP && arquivo != null && texto.length() > 1024)
            throw Problema.invalido("A legenda do WhatsApp deve ter até 1024 caracteres.");
        Mensagem m = new Mensagem();
        m.conversa = c;
        m.autor = u;
        m.direcao = direcao;
        m.texto = texto;
        m.clientId = entrada.clientId();
        if (c.canal == Canal.WHATSAPP && direcao == Direcao.SAIDA) {
            m.status = Status.PENDENTE;
            m.callback = UUID.randomUUID().toString();
        }
        c.atualizadaEm = m.criadaEm;
        dados.inserir(m);
        anexos.salvar(m, arquivo);
        return m;
    }

    private Atendimento resumo(Conversa c) {
        List<Mensagem> ultimas = dados.mensagens(c.id, null, null, 1);
        String previa = ultimas.isEmpty() ? "" : ultimas.getFirst().texto;
        if (!ultimas.isEmpty() && previa.isBlank()) previa = "Anexo";
        return new Atendimento(c.id, Ficha.de(c.contato), c.canal, c.estado,
                c.atendente == null ? null : c.atendente.id, c.atendente == null ? null : c.atendente.nome,
                c.departamento == null ? null : c.departamento.id, c.departamento == null ? null : c.departamento.nome,
                dados.naoLidas(c.id), previa.codePoints().limit(180)
                        .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString(), c.atualizadaEm);
    }

    private void exigirResponsavel(Usuario u, Conversa c) {
        if (u.perfil != Perfil.ADMIN && (c.atendente == null || !Objects.equals(c.atendente.id, u.id)))
            throw Problema.proibido();
    }

    private void exigirEstado(Conversa c, Estado estado) {
        if (c.estado != estado) throw Problema.conflito("O estado do atendimento mudou. Atualize antes de continuar.");
    }

    private String destinoAtual(Conversa c) {
        if (c.atendente != null) return c.atendente.nome + " • usuário #" + c.atendente.id;
        if (c.departamento != null) return c.departamento.nome + " • departamento #" + c.departamento.id;
        return "Fila geral";
    }
}
