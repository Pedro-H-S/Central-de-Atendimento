package com.centralatendimento.security;

import com.centralatendimento.exception.Problema;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class Limites {
    private record Janela(long ate, int total) {}
    private final Map<String, Janela> janelas = new HashMap<>();
    private long limparEm;

    public synchronized void verificar(String chave, int limite, Duration intervalo) {
        long agora = System.currentTimeMillis();
        if (agora >= limparEm) {
            janelas.values().removeIf(j -> j.ate <= agora);
            limparEm = agora + 15_000;
        }
        Janela janela = janelas.get(chave);
        if (janela == null || janela.ate <= agora) {
            if (janela == null && janelas.size() >= 8192) rejeitar();
            janelas.put(chave, new Janela(agora + intervalo.toMillis(), 1));
            return;
        }
        if (janela.total >= limite) rejeitar();
        janelas.put(chave, new Janela(janela.ate, janela.total + 1));
    }

    private void rejeitar() {
        throw new Problema(HttpStatus.TOO_MANY_REQUESTS, "Limite de requisições atingido. Aguarde e tente novamente.");
    }
}
