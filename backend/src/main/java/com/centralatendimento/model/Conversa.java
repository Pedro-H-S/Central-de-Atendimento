package com.centralatendimento.model;

import jakarta.persistence.*;
import java.time.Instant;
import com.centralatendimento.model.Tipos.*;

@Entity
@Table(name = "conversa")
public class Conversa {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false) public Contato contato;
    @ManyToOne public Usuario atendente;
    @ManyToOne public Departamento departamento;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) public Canal canal;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) public Estado estado = Estado.AGUARDANDO;
    public Boolean ativa = true;
    public Instant criadaEm = Instant.now();
    public Instant atualizadaEm = criadaEm;
    @Version public long versao;

    public void mudarEstado(Estado novoEstado) {
        estado = novoEstado;
        ativa = novoEstado == Estado.ENCERRADO ? null : true;
        atualizadaEm = Instant.now();
    }
}
