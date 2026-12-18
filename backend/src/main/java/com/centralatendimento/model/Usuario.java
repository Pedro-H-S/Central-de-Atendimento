package com.centralatendimento.model;

import jakarta.persistence.*;
import com.centralatendimento.model.Tipos.*;

@Entity
@Table(name = "usuario")
public class Usuario {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String nome;
    public String email;
    public String senhaHash;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) public Perfil perfil;
    public boolean ativo = true;
    @ManyToOne public Departamento departamento;
}
