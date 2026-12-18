package com.centralatendimento.service;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.exception.Problema;
import com.centralatendimento.model.*;
import com.centralatendimento.model.Tipos.*;
import com.centralatendimento.repository.Registros;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegrasTest {
    private final Registros dados = mock(Registros.class);
    private final Identidade identidade = mock(Identidade.class);
    private final Anexos anexos = mock(Anexos.class);
    private final Conversas conversas = new Conversas(dados, identidade, anexos);
    private final Whatsapp whatsapp = new Whatsapp(dados, conversas, anexos);

    @Test void filaRespeitaDepartamentoEAtribuicao() {
        Usuario u = new Usuario();
        u.id = 1L;
        u.perfil = Perfil.ATENDENTE;
        Conversa c = new Conversa();
        c.departamento = new Departamento();
        c.departamento.id = 80L;
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(Problema.class, () -> conversas.autorizar(u, c)).status());
        u.departamento = c.departamento;
        assertSame(c, conversas.autorizar(u, c));
        c.atendente = new Usuario();
        c.atendente.id = 2L;
        assertThrows(Problema.class, () -> conversas.autorizar(u, c));
    }

    @Test void reabrirFalhaQuandoJaExisteAtendimentoAtivo() {
        Usuario admin = new Usuario();
        admin.perfil = Perfil.ADMIN;
        Contato contato = new Contato();
        contato.id = 3L;
        Conversa c = new Conversa();
        c.id = 4L;
        c.contato = contato;
        c.mudarEstado(Estado.ENCERRADO);
        when(identidade.atual(null)).thenReturn(admin);
        when(dados.obter(Conversa.class, c.id)).thenReturn(c);
        when(dados.travar(Conversa.class, c.id)).thenReturn(c);
        when(dados.ativa(contato)).thenReturn(new Conversa());
        assertEquals(HttpStatus.CONFLICT, assertThrows(Problema.class, () -> conversas.acao(null, c.id, "reabrir")).status());
        assertNull(c.ativa);
    }

    @Test void webhookRepetidoNaoPersisteNovaMensagem() {
        Contato contato = new Contato();
        when(dados.contatoWhatsapp("15550101", "Fictício")).thenReturn(contato);
        when(dados.mensagemExterna("wamid.ficticio")).thenReturn(new Mensagem());
        whatsapp.receber("+15550101", "Fictício", "wamid.ficticio", "Olá", null, "arquivo", Instant.now());
        verify(dados, never()).inserir(any());
    }

    @Test void statusForaDeOrdemNaoRegrideLeitura() {
        StatusWhatsapp registro = new StatusWhatsapp();
        registro.status = Status.PENDENTE;
        Mensagem m = new Mensagem();
        m.id = 7L;
        m.idExterno = "wamid.ficticio";
        m.direcao = Direcao.SAIDA;
        when(dados.statusExterno(m.idExterno)).thenReturn(registro);
        when(dados.mensagemExterna(m.idExterno)).thenReturn(m);
        when(dados.travar(Mensagem.class, m.id)).thenReturn(m);
        whatsapp.status(m.idExterno, "read", "");
        whatsapp.status(m.idExterno, "failed", "");
        whatsapp.status(m.idExterno, "delivered", "");
        assertEquals(Status.VISUALIZADA, m.status);
        assertEquals(Status.VISUALIZADA, registro.status);
    }

    @Test void envioJaDisparadoNaoPodeSerAssumidoDeNovo() {
        Mensagem m = new Mensagem();
        m.status = Status.PENDENTE;
        m.resultadoIncerto = true;
        when(dados.travar(Mensagem.class, 4L)).thenReturn(m);
        assertNull(whatsapp.preparar(4L));
    }

    @Test void anexoRejeitaConteudoEMaximo(@TempDir Path pasta) {
        Anexos validacao = new Anexos(pasta.toString(), dados);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(Problema.class, () -> validacao.validar("<html>".getBytes(), "foto.png")).status());
        assertEquals(HttpStatus.CONTENT_TOO_LARGE,
                assertThrows(Problema.class, () -> validacao.validar(new byte[Anexos.LIMITE + 1], "documento.pdf")).status());
    }
}
