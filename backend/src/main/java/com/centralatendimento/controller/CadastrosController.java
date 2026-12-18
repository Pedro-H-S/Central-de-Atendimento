package com.centralatendimento.controller;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.service.Cadastros;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CadastrosController {
    private final Cadastros service;

    public CadastrosController(Cadastros service) { this.service = service; }

    @GetMapping("/usuarios")
    Pagina<Pessoa> usuarios(@AuthenticationPrincipal Jwt jwt,
                            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int pagina) {
        return service.usuarios(jwt, pagina);
    }

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    Pessoa novoUsuario(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SalvarUsuario entrada) {
        return service.usuario(jwt, null, entrada);
    }

    @PutMapping("/usuarios/{id}")
    Pessoa usuario(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id, @Valid @RequestBody SalvarUsuario entrada) {
        return service.usuario(jwt, id, entrada);
    }

    @GetMapping("/departamentos")
    Pagina<Opcao> departamentos(@AuthenticationPrincipal Jwt jwt,
                                @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int pagina) {
        return service.departamentos(jwt, pagina);
    }

    @PostMapping("/departamentos")
    @ResponseStatus(HttpStatus.CREATED)
    Opcao novoDepartamento(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SalvarDepartamento entrada) {
        return service.departamento(jwt, null, entrada);
    }

    @PutMapping("/departamentos/{id}")
    Opcao departamento(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id,
                       @Valid @RequestBody SalvarDepartamento entrada) {
        return service.departamento(jwt, id, entrada);
    }

    @GetMapping("/destinos")
    Pagina<Opcao> destinos(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "false") boolean departamentos,
                          @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int pagina) {
        return service.destinos(jwt, departamentos, pagina);
    }

    @GetMapping("/respostas-rapidas")
    Pagina<Resposta> respostas(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "false") boolean todas,
                               @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int pagina) {
        return service.respostas(jwt, todas, pagina);
    }

    @PostMapping("/respostas-rapidas")
    @ResponseStatus(HttpStatus.CREATED)
    Resposta novaResposta(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SalvarResposta entrada) {
        return service.resposta(jwt, null, entrada);
    }

    @PutMapping("/respostas-rapidas/{id}")
    Resposta resposta(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id, @Valid @RequestBody SalvarResposta entrada) {
        return service.resposta(jwt, id, entrada);
    }

    @GetMapping("/contatos")
    Pagina<Ficha> contatos(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "") @Size(max = 100) String busca,
                           @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int pagina) {
        return service.contatos(jwt, busca, pagina);
    }

    @PostMapping("/contatos")
    @ResponseStatus(HttpStatus.CREATED)
    Ficha novoContato(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SalvarContato entrada) {
        return service.contato(jwt, null, entrada);
    }

    @PutMapping("/contatos/{id}")
    Ficha contato(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id, @Valid @RequestBody SalvarContato entrada) {
        return service.contato(jwt, id, entrada);
    }

    @DeleteMapping("/contatos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desativar(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive Long id) {
        service.desativarContato(jwt, id);
    }
}
