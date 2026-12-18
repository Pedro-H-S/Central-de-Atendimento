package com.centralatendimento.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "transferencia")
public class Transferencia {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false) public Conversa conversa;
    @ManyToOne(optional = false) public Usuario autor;
    public String origem;
    public String destino;
    public String motivo;
    public Instant criadaEm = Instant.now();
}
