package com.centralatendimento.model;

import jakarta.persistence.*;

@Entity
@Table(name = "resposta_rapida")
public class RespostaRapida {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String atalho;
    public String conteudo;
    public boolean ativo = true;
    @ManyToOne(optional = false) public Usuario autor;
}
