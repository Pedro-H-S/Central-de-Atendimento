package com.centralatendimento.model;



public final class Tipos {
    private Tipos() {}
    public enum Perfil { ADMIN, ATENDENTE }
    public enum Canal { WEB, WHATSAPP }
    public enum Estado { AGUARDANDO, EM_ATENDIMENTO, ENCERRADO }
    public enum Direcao { ENTRADA, SAIDA }
    public enum Status {
        PENDENTE, ENVIADA, FALHA, ENTREGUE, VISUALIZADA;

        public Status avancar(Status recebido) {
            return ordinal() < recebido.ordinal() ? recebido : this;
        }
    }
}
