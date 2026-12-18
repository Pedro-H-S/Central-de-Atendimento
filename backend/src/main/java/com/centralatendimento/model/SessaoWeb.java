package com.centralatendimento.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "sessao_web")
public class SessaoWeb {
    @Id public String segredoHash;
    @ManyToOne(optional = false) public Contato contato;
    @ManyToOne(optional = false) public Conversa conversa;
    public Instant expiraEm;
}
