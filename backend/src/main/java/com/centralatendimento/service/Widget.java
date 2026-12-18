package com.centralatendimento.service;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.exception.Problema;
import com.centralatendimento.model.*;
import com.centralatendimento.model.Tipos.*;
import com.centralatendimento.repository.Registros;
import com.centralatendimento.security.Limites;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Widget {
    private final Registros dados;
    private final Conversas conversas;
    private final Anexos anexos;
    private final Limites limites;
    private final boolean upload;
    private final SecureRandom random = new SecureRandom();

    public Widget(Registros dados, Conversas conversas, Anexos anexos, Limites limites,
                  @Value("${app.public-upload}") boolean upload) {
        this.dados = dados;
        this.conversas = conversas;
        this.anexos = anexos;
        this.limites = limites;
        this.upload = upload;
    }

    @Transactional
    public Sessao criar(SalvarContato entrada) {
        Contato contato = new Contato();
        contato.nome = entrada.nome().strip();
        contato.email = entrada.email();
        contato.canal = Canal.WEB;
        contato.identificadorExterno = UUID.randomUUID().toString();
        dados.inserir(contato);
        SessaoWeb sessao = new SessaoWeb();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessao.segredoHash = hash(token);
        sessao.contato = contato;
        sessao.conversa = conversas.nova(contato);
        sessao.expiraEm = Instant.now().plus(Duration.ofHours(24));
        dados.inserir(sessao);
        return new Sessao(token, sessao.expiraEm, upload);
    }

    @Transactional(readOnly = true)
    public EstadoWidget estado(String auth) {
        Conversa c = sessao(auth, false).conversa;
        return new EstadoWidget(c.id, c.estado, upload);
    }

    @Transactional(readOnly = true)
    public Pagina<Item> ler(String auth, Long apos, Long antes) {
        return conversas.pagina(sessao(auth, false).conversa.id, apos, antes);
    }

    @Transactional(readOnly = true)
    public List<Atualizacao> atualizacoes(String auth, List<Long> ids) {
        return conversas.atualizacoes(sessao(auth, false).conversa.id, ids);
    }

    @Transactional
    public void confirmar(String auth, Confirmar recibo) {
        SessaoWeb s = sessao(auth, true);
        conversas.confirmar(dados.travar(Conversa.class, s.conversa.id), Direcao.SAIDA, recibo);
    }

    @Transactional(readOnly = true)
    public void verificarUpload(String auth) {
        if (!upload) throw Problema.proibido();
        limites.verificar("upload:" + sessao(auth, false).segredoHash, 6, Duration.ofMinutes(1));
    }

    @Transactional
    public Item enviar(String auth, Enviar entrada, Anexos.Conteudo arquivo) {
        SessaoWeb s = sessao(auth, true);
        limites.verificar("mensagem:" + s.segredoHash, 18, Duration.ofMinutes(1));
        if (arquivo != null && !upload) throw Problema.proibido();
        Contato contato = dados.travar(Contato.class, s.contato.id);
        if (!contato.ativo) throw Problema.proibido();
        Conversa c = dados.travar(Conversa.class, s.conversa.id);
        Mensagem anterior = dados.idempotenteContato(contato.id, entrada.clientId());
        if (anterior != null) {
            if (!Objects.equals(s.conversa.id, anterior.conversa.id)) throw Problema.conflito("Mensagem já recebida em atendimento anterior.");
            return Item.de(anterior);
        }
        if (c.estado == Estado.ENCERRADO) {
            c = dados.ativa(contato);
            if (c == null) c = conversas.nova(contato);
            if (c.canal != Canal.WEB) throw Problema.proibido();
            s.conversa = c;
        }
        return Item.de(conversas.salvar(c, null, Direcao.ENTRADA, entrada, arquivo));
    }

    @Transactional(readOnly = true)
    public ResponseEntity<Resource> arquivo(String auth, Long id) {
        Long conversa = sessao(auth, false).conversa.id;
        Anexo a = dados.obter(Anexo.class, id);
        if (a == null || !Objects.equals(a.mensagem.conversa.id, conversa)) throw Problema.ausente();
        return anexos.baixar(a);
    }

    @Scheduled(fixedDelay = 3600000)
    @Transactional
    public void limpar() { dados.limparSessoes(); }

    private SessaoWeb sessao(String auth, boolean lock) {
        String chave = segredo(auth);
        limites.verificar("sessao:" + chave, 100, Duration.ofMinutes(1));
        SessaoWeb s = lock ? dados.travar(SessaoWeb.class, chave) : dados.obter(SessaoWeb.class, chave);
        if (s == null || !s.expiraEm.isAfter(Instant.now())) throw Problema.sessao();
        return s;
    }

    private String segredo(String auth) {
        if (auth == null || !auth.matches("Bearer [A-Za-z0-9_-]{43}")) throw Problema.sessao();
        return hash(auth.substring(7));
    }

    private static String hash(String valor) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
