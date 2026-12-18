package com.centralatendimento.controller;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.security.Limites;
import com.centralatendimento.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/publico")
public class WidgetController {
    private final Widget widget;
    private final Limites limites;
    private final Anexos anexos;

    public WidgetController(Widget widget, Limites limites, Anexos anexos) {
        this.widget = widget;
        this.limites = limites;
        this.anexos = anexos;
    }

    @PostMapping("/sessoes")
    @ResponseStatus(HttpStatus.CREATED)
    Sessao criar(@Valid @RequestBody SalvarContato entrada, HttpServletRequest req) {
        limites.verificar("criar:" + req.getRemoteAddr(), 8, Duration.ofMinutes(10));
        return widget.criar(entrada);
    }

    @GetMapping("/estado")
    EstadoWidget estado(@RequestHeader(value = "Authorization", required = false) String auth, HttpServletRequest req) {
        limitar(req);
        return widget.estado(auth);
    }

    @GetMapping("/mensagens")
    Pagina<Item> ler(@RequestHeader(value = "Authorization", required = false) String auth, HttpServletRequest req,
                     @RequestParam(required = false) @PositiveOrZero Long apos,
                     @RequestParam(required = false) @Positive Long antes) {
        limitar(req);
        return widget.ler(auth, apos, antes);
    }

    @PostMapping(value = "/mensagens", consumes = MediaType.APPLICATION_JSON_VALUE)
    Item enviar(@RequestHeader(value = "Authorization", required = false) String auth, HttpServletRequest req,
                @Valid @RequestBody Enviar entrada) {
        limitar(req);
        return widget.enviar(auth, entrada, null);
    }

    @PostMapping(value = "/mensagens", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Item upload(@RequestHeader(value = "Authorization", required = false) String auth, HttpServletRequest req,
                @Valid @RequestPart("mensagem") Enviar entrada, @RequestPart MultipartFile arquivo) {
        limitar(req);
        widget.verificarUpload(auth);
        return widget.enviar(auth, entrada, anexos.ler(arquivo));
    }

    @GetMapping("/atualizacoes")
    List<Atualizacao> atualizacoes(@RequestHeader(value = "Authorization", required = false) String auth, HttpServletRequest req,
                            @RequestParam @Size(max = 60) List<@Positive Long> ids) {
        limitar(req);
        return widget.atualizacoes(auth, ids);
    }

    @PostMapping("/leitura")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leitura(@RequestHeader(value = "Authorization", required = false) String auth, HttpServletRequest req,
                 @Valid @RequestBody Confirmar recibo) {
        limitar(req);
        widget.confirmar(auth, recibo);
    }

    @GetMapping("/anexos/{id}")
    ResponseEntity<Resource> arquivo(@RequestHeader(value = "Authorization", required = false) String auth,
                                     HttpServletRequest req, @PathVariable @Positive Long id) {
        limitar(req);
        return widget.arquivo(auth, id);
    }

    private void limitar(HttpServletRequest req) {
        limites.verificar("publico:" + req.getRemoteAddr(), 240, Duration.ofMinutes(1));
    }
}
