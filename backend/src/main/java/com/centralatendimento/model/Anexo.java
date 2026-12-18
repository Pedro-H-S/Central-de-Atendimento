package com.centralatendimento.model;

import jakarta.persistence.*;

@Entity
@Table(name = "anexo")
public class Anexo {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @OneToOne(optional = false) public Mensagem mensagem;
    public String nome;
    public String mime;
    public long tamanho;
    public String chave;
}
