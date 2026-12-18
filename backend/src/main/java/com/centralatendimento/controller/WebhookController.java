package com.centralatendimento.controller;

import com.centralatendimento.exception.Problema;
import com.centralatendimento.integration.whatsapp.Graph;
import com.centralatendimento.service.Whatsapp;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.Instant;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.*;

@RestController
@RequestMapping("/api/webhooks/whatsapp")
public class WebhookController {
    private final Graph graph;
    private final Whatsapp whatsapp;
    private final ObjectMapper json;

    public WebhookController(Graph graph, Whatsapp whatsapp, ObjectMapper json) {
        this.graph = graph;
        this.whatsapp = whatsapp;
        this.json = json;
    }

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    String verificar(@RequestParam(name = "hub.mode", required = false) String modo,
                     @RequestParam(name = "hub.verify_token", required = false) String token,
                     @RequestParam(name = "hub.challenge", required = false) String desafio) {
        return graph.desafio(modo, token, desafio);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.OK)
    void receber(HttpServletRequest request, @RequestHeader(value = "X-Hub-Signature-256", required = false) String assinatura)
            throws IOException {
        graph.exigirAtivo();
        int limite = 1024 * 1024;
        byte[] corpo = request.getInputStream().readNBytes(limite + 1);
        if (corpo.length > limite) throw new Problema(HttpStatus.CONTENT_TOO_LARGE, "Evento acima do limite.");
        graph.verificar(corpo, assinatura);
        JsonNode raiz;
        try { raiz = json.readTree(corpo); }
        catch (JacksonException e) { throw Problema.invalido("Evento inválido."); }
        if (raiz == null || !"whatsapp_business_account".equals(raiz.path("object").asString(""))) return;
        for (JsonNode entrada : raiz.path("entry")) {
            for (JsonNode change : entrada.path("changes")) {
                if (!"messages".equals(change.path("field").asString(""))) continue;
                JsonNode value = change.path("value");
                if (!graph.mesmoNumero(value.path("metadata").path("phone_number_id").asString(""))) continue;
                for (JsonNode mensagem : value.path("messages")) receberMensagem(value, mensagem);
                for (JsonNode status : value.path("statuses")) {
                    whatsapp.status(status.path("id").asString(""), status.path("status").asString(""),
                            status.path("biz_opaque_callback_data").asString(""));
                }
            }
        }
    }

    private void receberMensagem(JsonNode value, JsonNode mensagem) {
        String numero = mensagem.path("from").asString("");
        String nome = numero;
        for (JsonNode contato : value.path("contacts")) {
            if (numero.equals(contato.path("wa_id").asString(""))) nome = contato.path("profile").path("name").asString(numero);
        }
        String tipo = mensagem.path("type").asString("");
        JsonNode dados = mensagem.path(tipo);
        if (!tipo.equals("text") && !tipo.equals("image") && !tipo.equals("document")) return;
        String texto = tipo.equals("text") ? dados.path("body").asString("") : dados.path("caption").asString("");
        String midia = tipo.equals("text") ? null : dados.path("id").asString("");
        Instant data;
        try { data = Instant.ofEpochSecond(Long.parseLong(mensagem.path("timestamp").asString(""))); }
        catch (RuntimeException e) { return; }
        whatsapp.receber(numero, nome, mensagem.path("id").asString(""), texto, midia, dados.path("filename").asString("arquivo"), data);
    }
}
