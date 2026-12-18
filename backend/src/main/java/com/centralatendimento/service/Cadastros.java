package com.centralatendimento.service;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.exception.Problema;
import com.centralatendimento.model.*;
import com.centralatendimento.model.Tipos.Canal;
import com.centralatendimento.repository.Registros;
import java.util.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Cadastros {
    private final Registros dados;
    private final Identidade identidade;
    private static final int LIMITE = 30;

    public Cadastros(Registros dados, Identidade identidade) {
        this.dados = dados;
        this.identidade = identidade;
    }

    @Transactional(readOnly = true)
    public Pagina<Pessoa> usuarios(Jwt jwt, int pagina) {
        identidade.admin(jwt);
        return Pagina.montar(dados.usuarios(false, pagina, LIMITE), LIMITE, Pessoa::de);
    }

    @Transactional
    public Pessoa usuario(Jwt jwt, Long id, SalvarUsuario entrada) {
        Usuario admin = identidade.admin(jwt);
        Usuario u = id == null ? new Usuario() : exigir(dados.travar(Usuario.class, id));
        if (Objects.equals(id, admin.id) && (!entrada.ativo() || entrada.perfil() != admin.perfil))
            throw Problema.conflito("Seu próprio acesso administrativo deve permanecer ativo.");
        u.nome = entrada.nome().strip();
        u.email = Identidade.email(entrada.email());
        if (id == null || entrada.senha() != null) u.senhaHash = identidade.codificar(entrada.senha());
        u.perfil = entrada.perfil();
        u.ativo = entrada.ativo();
        u.departamento = entrada.departamentoId() == null ? null : exigir(dados.obter(Departamento.class, entrada.departamentoId()));
        if (u.departamento != null && !u.departamento.ativo) throw Problema.invalido("Departamento inativo.");
        if (id == null) dados.inserir(u);
        return Pessoa.de(u);
    }

    @Transactional(readOnly = true)
    public Pagina<Opcao> destinos(Jwt jwt, boolean departamentos, int pagina) {
        identidade.atual(jwt);
        if (departamentos) return Pagina.montar(dados.departamentos(true, pagina, LIMITE), LIMITE, this::opcao);
        return Pagina.montar(dados.usuarios(true, pagina, LIMITE), LIMITE, u -> new Opcao(u.id, u.nome, u.ativo));
    }

    @Transactional(readOnly = true)
    public Pagina<Opcao> departamentos(Jwt jwt, int pagina) {
        identidade.admin(jwt);
        return Pagina.montar(dados.departamentos(false, pagina, LIMITE), LIMITE, this::opcao);
    }

    @Transactional
    public Opcao departamento(Jwt jwt, Long id, SalvarDepartamento entrada) {
        identidade.admin(jwt);
        Departamento d = id == null ? new Departamento() : exigir(dados.travar(Departamento.class, id));
        d.nome = entrada.nome().strip();
        d.ativo = entrada.ativo();
        if (id == null) dados.inserir(d);
        return opcao(d);
    }

    @Transactional(readOnly = true)
    public Pagina<Resposta> respostas(Jwt jwt, boolean todas, int pagina) {
        if (todas) identidade.admin(jwt);
        else identidade.atual(jwt);
        return Pagina.montar(dados.respostas(!todas, pagina, LIMITE), LIMITE, Resposta::de);
    }

    @Transactional
    public Resposta resposta(Jwt jwt, Long id, SalvarResposta entrada) {
        Usuario admin = identidade.admin(jwt);
        RespostaRapida r = id == null ? new RespostaRapida() : exigir(dados.travar(RespostaRapida.class, id));
        if (id == null) r.autor = admin;
        r.atalho = entrada.atalho().strip();
        r.conteudo = entrada.conteudo().strip();
        r.ativo = entrada.ativo();
        if (id == null) dados.inserir(r);
        return Resposta.de(r);
    }

    @Transactional(readOnly = true)
    public Pagina<Ficha> contatos(Jwt jwt, String busca, int pagina) {
        identidade.admin(jwt);
        return Pagina.montar(dados.contatos(busca, pagina, LIMITE), LIMITE, Ficha::de);
    }

    @Transactional
    public Ficha contato(Jwt jwt, Long id, SalvarContato entrada) {
        Usuario u = identidade.atual(jwt);
        if (id == null && u.perfil != com.centralatendimento.model.Tipos.Perfil.ADMIN) throw Problema.proibido();
        Contato c = id == null ? new Contato() : exigir(dados.travar(Contato.class, id));
        if (id != null && u.perfil != com.centralatendimento.model.Tipos.Perfil.ADMIN && !dados.contatoAcessivel(id, u))
            throw Problema.ausente();
        c.nome = entrada.nome().strip();
        c.email = entrada.email();
        if (c.canal != Canal.WHATSAPP) c.telefone = entrada.telefone();
        if (id == null) {
            c.canal = Canal.WEB;
            c.identificadorExterno = UUID.randomUUID().toString();
            dados.inserir(c);
        }
        return Ficha.de(c);
    }

    @Transactional
    public void desativarContato(Jwt jwt, Long id) {
        identidade.admin(jwt);
        exigir(dados.travar(Contato.class, id)).ativo = false;
    }

    private Opcao opcao(Departamento d) { return new Opcao(d.id, d.nome, d.ativo); }
    private <T> T exigir(T registro) {
        if (registro == null) throw Problema.ausente();
        return registro;
    }
}
