package com.centralatendimento.model;

import jakarta.persistence.*;
import com.centralatendimento.model.Tipos.*;

@Entity
@Table(name = "status_whatsapp")
public class StatusWhatsapp {
    @Id public String idExterno;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) public Status status;
}
