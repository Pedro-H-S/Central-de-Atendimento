package com.centralatendimento.controller;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.security.Limites;
import com.centralatendimento.service.Identidade;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final Identidade identidade;
    private final Limites limites;

    public AuthController(Identidade identidade, Limites limites) {
        this.identidade = identidade;
        this.limites = limites;
    }

    @PostMapping("/login")
    Token login(@Valid @RequestBody Login entrada, HttpServletRequest req) {
        limites.verificar("login:" + req.getRemoteAddr(), 15, Duration.ofMinutes(1));
        return identidade.login(entrada);
    }

    @GetMapping("/me")
    Pessoa usuario(@AuthenticationPrincipal Jwt jwt) { return identidade.perfil(jwt); }
}
