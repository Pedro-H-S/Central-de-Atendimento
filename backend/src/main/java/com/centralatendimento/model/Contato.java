package com.centralatendimento.model;

import jakarta.persistence.*;
import java.time.Instant;
import com.centralatendimento.model.Tipos.*;

@Entity
@Table(name = "contato")
public class Contato {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String nome;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) public Canal canal;
    public String identificadorExterno;
    public String email;
    public String telefone;
    public boolean ativo = true;
    public Instant criadoEm = Instant.now();
    public Instant ultimaEntrada;
}
