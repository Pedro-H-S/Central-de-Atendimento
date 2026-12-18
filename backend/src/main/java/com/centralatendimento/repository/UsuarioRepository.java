package com.centralatendimento.repository;

import com.centralatendimento.model.Usuario;
import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface UsuarioRepository extends Repository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
}
