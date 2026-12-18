package com.centralatendimento.controller;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.model.Tipos.Estado;
import com.centralatendimento.service.*;
import com.centralatendimento.integration.whatsapp.Graph;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class PainelController {
    private final Conversas conversas;
    private final Anexos anexos;
    private final Graph graph;

    public PainelController(Conversas conversas, Anexos anexos, Graph graph) {
        this.conversas = conversas;
        this.anexos = anexos;
        this.graph = graph;
    }

    @GetMapping("/conversas")
    Pagina<Atendimento> listar(@AuthenticationPrincipal Jwt jwt,
                               @RequestParam(defaultValue = "") @Size(max = 100) String busca,
                               @RequestParam(required = false) Estado estado,
                               @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int pagina) {
        return conversas.listar(jwt, busca, estado, pagina);
    }

    @GetMapping("/conversas/{id}")
    Atendimento detalhe(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id) {
        return conversas.detalhe(jwt, id);
    }

    @PostMapping("/conversas/{id}/{acao:assumir|encerrar|reabrir}")
    Atendimento acao(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id, @PathVariable String acao) {
        return conversas.acao(jwt, id, acao);
    }

    @PostMapping("/conversas/{id}/transferencias")
    Atendimento transferir(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id,
                            @Valid @RequestBody Destino destino) {
        return conversas.transferir(jwt, id, destino);
    }

    @GetMapping("/conversas/{id}/transferencias")
    Pagina<Movimento> historico(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id,
                               @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int pagina) {
        return conversas.historico(jwt, id, pagina);
    }

    @GetMapping("/conversas/{id}/mensagens")
    Pagina<Item> ler(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id,
                     @RequestParam(required = false) @PositiveOrZero Long apos,
                     @RequestParam(required = false) @Positive Long antes) {
        return conversas.ler(jwt, id, apos, antes);
    }

    @PostMapping(value = "/conversas/{id}/mensagens", consumes = MediaType.APPLICATION_JSON_VALUE)
    Item responder(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id, @Valid @RequestBody Enviar entrada) {
        return conversas.responder(jwt, id, entrada, null, graph.habilitado());
    }

    @PostMapping(value = "/conversas/{id}/mensagens", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Item upload(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id,
                @Valid @RequestPart("mensagem") Enviar entrada, @RequestPart MultipartFile arquivo) {
        conversas.detalhe(jwt, id);
        return conversas.responder(jwt, id, entrada, anexos.ler(arquivo), graph.habilitado());
    }

    @GetMapping("/conversas/{id}/atualizacoes")
    List<Atualizacao> atualizacoes(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id,
                            @RequestParam @Size(max = 60) List<@Positive Long> ids) {
        return conversas.atualizacoes(jwt, id, ids);
    }

    @PostMapping("/conversas/{id}/leitura")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmar(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id, @Valid @RequestBody Confirmar recibo) {
        conversas.confirmar(jwt, id, recibo);
    }

    @GetMapping("/anexos/{id}")
    ResponseEntity<Resource> baixar(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id) {
        return conversas.arquivo(jwt, id);
    }
}
