package com.centralatendimento.model;

import jakarta.persistence.*;

@Entity
@Table(name = "departamento")
public class Departamento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String nome;
    public boolean ativo = true;
}
