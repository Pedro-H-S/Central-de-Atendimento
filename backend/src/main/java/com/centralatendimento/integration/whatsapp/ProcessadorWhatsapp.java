package com.centralatendimento.integration.whatsapp;

import com.centralatendimento.exception.Problema;
import com.centralatendimento.service.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class ProcessadorWhatsapp {
    private final Graph graph;
    private final Whatsapp whatsapp;
    private final Anexos anexos;

    public ProcessadorWhatsapp(Graph graph, Whatsapp whatsapp, Anexos anexos) {
        this.graph = graph;
        this.whatsapp = whatsapp;
        this.anexos = anexos;
    }

    @Scheduled(fixedDelay = 3000)
    void processar() {
        if (!graph.habilitado()) return;
        for (Long id : whatsapp.pendentes()) {
            Whatsapp.Envio envio = whatsapp.preparar(id);
            if (envio != null) {
                var resultado = graph.enviar(envio.numero(), envio.texto(), whatsapp.callback(id),
                        envio.arquivo(), envio.nome(), envio.mime());
                whatsapp.finalizar(id, resultado);
            }
        }
        for (Whatsapp.Midia midia : whatsapp.midias()) {
            Anexos.Conteudo conteudo = null;
            boolean invalida = false;
            try { conteudo = anexos.validar(graph.baixar(midia.externo()), midia.nome()); }
            catch (RestClientException | tools.jackson.core.JacksonException e) { /* nova tentativa limitada */ }
            catch (Problema | IllegalArgumentException e) { invalida = true; }
            whatsapp.salvarMidia(midia.id(), conteudo, invalida);
        }
    }
}
