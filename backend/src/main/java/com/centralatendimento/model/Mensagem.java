package com.centralatendimento.model;

import jakarta.persistence.*;
import java.time.Instant;
import com.centralatendimento.model.Tipos.*;

@Entity
@Table(name = "mensagem")
public class Mensagem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false) public Conversa conversa;
    @ManyToOne public Usuario autor;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) public Direcao direcao;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) public Status status = Status.ENVIADA;
    public String texto;
    public String idExterno;
    public String clientId;
    public String midiaExterna;
    public String nomeMidia;
    @Column(name = "callback_id")
    public String callback;
    public int tentativasMidia;
    public Instant proximaMidia;
    public String erro;
    public boolean resultadoIncerto;
    public Instant criadaEm = Instant.now();
    @OneToOne(mappedBy = "mensagem") public Anexo anexo;
}
