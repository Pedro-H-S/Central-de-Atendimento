package com.centralatendimento.exception;

import org.springframework.http.HttpStatus;

public class Problema extends RuntimeException {
    private final HttpStatus status;

    public Problema(HttpStatus status, String mensagem) {
        super(mensagem);
        this.status = status;
    }

    public HttpStatus status() { return status; }
    public static Problema ausente() { return new Problema(HttpStatus.NOT_FOUND, "Registro indisponível."); }
    public static Problema proibido() { return new Problema(HttpStatus.FORBIDDEN, "Ação sem permissão."); }
    public static Problema invalido(String mensagem) { return new Problema(HttpStatus.BAD_REQUEST, mensagem); }
    public static Problema conflito(String mensagem) { return new Problema(HttpStatus.CONFLICT, mensagem); }
    public static Problema sessao() { return new Problema(HttpStatus.UNAUTHORIZED, "Sessão inválida ou expirada."); }
}
