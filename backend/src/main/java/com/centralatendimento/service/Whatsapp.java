package com.centralatendimento.service;

import com.centralatendimento.exception.Problema;
import com.centralatendimento.integration.whatsapp.Graph;
import com.centralatendimento.model.*;
import com.centralatendimento.model.Tipos.*;
import com.centralatendimento.repository.Registros;
import java.time.Instant;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Whatsapp {
    public record Envio(Long id, String numero, String texto, Resource arquivo, String nome, String mime) {}
    public record Midia(Long id, String externo, String nome) {}
    private final Registros dados;
    private final Conversas conversas;
    private final Anexos anexos;

    public Whatsapp(Registros dados, Conversas conversas, Anexos anexos) {
        this.dados = dados;
        this.conversas = conversas;
        this.anexos = anexos;
    }

    @Transactional
    public void receber(String numero, String nome, String id, String texto, String midia, String nomeMidia, Instant hora) {
        String normalizado = numero.startsWith("+") ? numero.substring(1) : numero;
        if (!normalizado.matches("[1-9][0-9]{5,19}") || !Graph.idValido(id) || hora.isBefore(Instant.EPOCH)) return;
        if (midia != null && !midia.matches("[0-9]{1,100}")) return;
        String rotulo = limitar(nome.strip(), 100);
        Contato contato = dados.contatoWhatsapp(normalizado, rotulo.isBlank() ? normalizado : rotulo);
        if (dados.mensagemExterna(id) != null) return;
        if (!contato.ativo) return;
        Conversa conversa = dados.ativa(contato);
        if (conversa == null) conversa = conversas.nova(contato);
        Instant agora = Instant.now();
        Instant recebida = hora.isAfter(agora) ? agora : hora;
        if (contato.ultimaEntrada == null || recebida.isAfter(contato.ultimaEntrada)) contato.ultimaEntrada = recebida;
        Mensagem mensagem = new Mensagem();
        mensagem.conversa = conversa;
        mensagem.direcao = Direcao.ENTRADA;
        mensagem.texto = limitar(texto, 4000);
        mensagem.idExterno = id;
        mensagem.midiaExterna = midia;
        mensagem.nomeMidia = limitar(nomeMidia, 150);
        mensagem.criadaEm = agora;
        conversa.atualizadaEm = agora;
        dados.inserir(mensagem);
    }

    @Transactional
    public void status(String id, String evento, String callback) {
        if (!Graph.idValido(id)) return;
        Status novo = switch (evento) {
            case "sent" -> Status.ENVIADA;
            case "delivered" -> Status.ENTREGUE;
            case "read" -> Status.VISUALIZADA;
            case "failed" -> Status.FALHA;
            default -> null;
        };
        if (novo == null) return;
        StatusWhatsapp registro = dados.statusExterno(id);
        registro.status = registro.status.avancar(novo);
        Mensagem vinculada = dados.mensagemExterna(id);
        if (vinculada == null && callback.matches("central:[a-f0-9-]{36}"))
            vinculada = dados.mensagemCallback(callback.substring(8));
        if (vinculada != null && vinculada.direcao == Direcao.SAIDA) {
            Mensagem mensagem = dados.travar(Mensagem.class, vinculada.id);
            if (mensagem.idExterno == null || mensagem.idExterno.equals(id)) {
                mensagem.idExterno = id;
                aplicar(mensagem, registro.status);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Long> pendentes() { return dados.pendentesWhatsapp(); }

    @Transactional
    public Envio preparar(Long id) {
        Mensagem m = dados.travar(Mensagem.class, id);
        if (m == null || m.status != Status.PENDENTE || m.resultadoIncerto) return null;
        Contato c = m.conversa.contato;
        if (!c.ativo || m.conversa.estado == Estado.ENCERRADO ||
                c.ultimaEntrada == null || !c.ultimaEntrada.plusSeconds(86400).isAfter(Instant.now())) {
            m.status = Status.FALHA;
            m.erro = "Atendimento indisponível ou janela de 24 horas encerrada.";
            return null;
        }
        Resource arquivo;
        try { arquivo = m.anexo == null ? null : anexos.recurso(m.anexo); }
        catch (Problema e) {
            m.status = Status.FALHA;
            m.erro = "Arquivo indisponível no armazenamento.";
            return null;
        }
        m.resultadoIncerto = true;
        m.erro = "Envio em processamento. Em caso de interrupção, verifique na Meta antes de reenviar.";
        return new Envio(m.id, c.identificadorExterno, m.texto, arquivo, m.anexo == null ? null : m.anexo.nome,
                m.anexo == null ? null : m.anexo.mime);
    }

    @Transactional
    public void finalizar(Long id, Graph.Resultado resultado) {
        StatusWhatsapp recebido = resultado.id() == null ? null : dados.statusExterno(resultado.id());
        Mensagem m = dados.travar(Mensagem.class, id);
        if (recebido != null) {
            if (m.idExterno == null || m.idExterno.equals(resultado.id())) {
                m.idExterno = resultado.id();
                aplicar(m, Status.ENVIADA.avancar(recebido.status));
            }
        } else if (m.idExterno == null) {
            m.resultadoIncerto = resultado.falha().incerta();
            m.erro = resultado.falha().mensagem();
            if (!m.resultadoIncerto) m.status = Status.FALHA;
        }
    }

    @Transactional(readOnly = true)
    public String callback(Long id) { return dados.obter(Mensagem.class, id).callback; }

    @Transactional(readOnly = true)
    public List<Midia> midias() { return dados.midiasPendentes().stream().map(m -> new Midia(m.id, m.midiaExterna, m.nomeMidia)).toList(); }

    @Transactional
    public void salvarMidia(Long id, Anexos.Conteudo conteudo, boolean invalida) {
        Mensagem m = dados.travar(Mensagem.class, id);
        if (m == null || m.anexo != null || m.erro != null) return;
        if (conteudo != null) {
            anexos.salvar(m, conteudo);
        } else if (invalida || ++m.tentativasMidia >= 3) {
            m.erro = "Arquivo indisponível ou fora dos formatos e limites aceitos.";
        } else {
            m.proximaMidia = Instant.now().plusSeconds(20L * m.tentativasMidia);
        }
    }

    private void aplicar(Mensagem m, Status status) {
        m.status = m.status.avancar(status);
        m.resultadoIncerto = false;
        m.erro = m.status == Status.FALHA ? "A Meta informou falha na entrega." : null;
    }

    private String limitar(String valor, int limite) {
        return valor.codePoints().limit(limite)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }
}
