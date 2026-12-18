package com.centralatendimento.service;

import com.centralatendimento.dto.Api.*;
import com.centralatendimento.exception.Problema;
import com.centralatendimento.model.Usuario;
import com.centralatendimento.model.Tipos.Perfil;
import com.centralatendimento.repository.Registros;
import com.centralatendimento.security.Seguranca;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Identidade {
    private final Registros dados;
    private final PasswordEncoder senhas;
    private final JwtEncoder jwt;
    private final String senhaAlternativa;

    public Identidade(Registros dados, PasswordEncoder senhas, JwtEncoder jwt) {
        this.dados = dados;
        this.senhas = senhas;
        this.jwt = jwt;
        this.senhaAlternativa = senhas.encode(java.util.UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public Token login(Login login) {
        if (login.senha().getBytes(StandardCharsets.UTF_8).length > 72) throw Problema.sessao();
        Usuario usuario = dados.usuario(email(login.email()));
        if (!senhas.matches(login.senha(), usuario == null ? senhaAlternativa : usuario.senhaHash)
                || usuario == null || !usuario.ativo) throw Problema.sessao();
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(Seguranca.EMISSOR).subject(usuario.id.toString())
                .issuedAt(agora).expiresAt(agora.plus(Duration.ofHours(2))).build();
        String token = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Token(token, Pessoa.de(usuario));
    }

    @Transactional(readOnly = true)
    public Usuario atual(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || !jwt.getSubject().matches("[0-9]{1,18}")) throw Problema.sessao();
        Usuario u = dados.obter(Usuario.class, Long.valueOf(jwt.getSubject()));
        if (u == null || !u.ativo) throw Problema.sessao();
        return u;
    }

    public Usuario admin(Jwt jwt) {
        Usuario u = atual(jwt);
        if (u.perfil != Perfil.ADMIN) throw Problema.proibido();
        return u;
    }

    @Transactional(readOnly = true)
    public Pessoa perfil(Jwt jwt) { return Pessoa.de(atual(jwt)); }

    @Transactional
    public void bootstrap(String email, String senha) {
        if (email.isBlank() && senha.isBlank()) return;
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || email.length() > 190 || senha.isBlank())
            throw new IllegalStateException("Configure ADMIN_EMAIL e ADMIN_PASSWORD para o bootstrap.");
        if (dados.usuario(email(email)) != null) return;
        Usuario u = new Usuario();
        u.nome = "Administrador";
        u.email = email(email);
        u.senhaHash = codificar(senha);
        u.perfil = Perfil.ADMIN;
        dados.inserir(u);
    }

    public String codificar(String senha) {
        if (senha == null || senha.isBlank() || senha.length() < 12 || senha.getBytes(StandardCharsets.UTF_8).length > 72)
            throw Problema.invalido("Use uma senha de pelo menos 12 caracteres e até 72 bytes.");
        return senhas.encode(senha);
    }

    public static String email(String valor) { return valor.trim().toLowerCase(Locale.ROOT); }
}
