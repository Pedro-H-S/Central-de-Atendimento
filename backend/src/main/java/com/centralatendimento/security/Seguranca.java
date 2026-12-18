package com.centralatendimento.security;

import jakarta.servlet.DispatcherType;
import java.net.URI;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;

@Configuration
public class Seguranca {
    public static final String EMISSOR = "central-atendimento";

    @Bean
    SecurityFilterChain filtro(HttpSecurity http, CorsConfigurationSource cors) {
        DefaultBearerTokenResolver bearer = new DefaultBearerTokenResolver();
        return http.csrf(csrf -> csrf.disable()).cors(c -> c.configurationSource(cors))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/api/publico/**", "/api/webhooks/whatsapp").permitAll()
                        .requestMatchers("/api/**").authenticated().anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.bearerTokenResolver(req ->
                        (req.getServletPath().startsWith("/api/publico/") || req.getServletPath().equals("/api/webhooks/whatsapp"))
                                ? null : bearer.resolve(req)).jwt(j -> {}))
                .headers(h -> h.cacheControl(c -> {}).frameOptions(f -> f.deny()))
                .build();
    }

    @Bean
    CorsConfigurationSource cors(@Value("${app.cors-origin}") String origem) {
        CorsConfiguration regras = new CorsConfiguration();
        if (!origem.isBlank()) {
            URI uri = URI.create(origem);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null
                    || !uri.getRawPath().isEmpty() || uri.getRawUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException("APP_CORS_ORIGIN requer uma origem HTTP(S) exata.");
            }
            regras.setAllowedOrigins(List.of(origem));
        }
        regras.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        regras.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        regras.setExposedHeaders(List.of("Content-Disposition"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", regras);
        return source;
    }

    @Bean PasswordEncoder senhas() { return new BCryptPasswordEncoder(12); }

    @Bean SecretKey chave(@Value("${app.jwt-secret}") String valor) {
        byte[] bytes = Base64.getDecoder().decode(valor);
        if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET requer pelo menos 32 bytes em Base64.");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean JwtEncoder encoder(SecretKey chave) {
        return NimbusJwtEncoder.withSecretKey(chave).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean JwtDecoder decoder(SecretKey chave) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISSOR));
        return decoder;
    }
}
