package com.centralatendimento.config;

import com.centralatendimento.service.Identidade;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;

@Configuration
class Bootstrap {
    @Bean
    ApplicationRunner administrador(Identidade identidade, @Value("${app.admin-email}") String email,
                                    @Value("${app.admin-password}") String senha) {
        return args -> identidade.bootstrap(email, senha);
    }
}
