package com.centralatendimento.dto;

import com.centralatendimento.model.*;
import com.centralatendimento.model.Tipos.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class Api {
    private Api() {}

    public record Pagina<T>(List<T> itens, boolean mais) {
        public static <E, T> Pagina<T> montar(List<E> lista, int limite, java.util.function.Function<E, T> mapa) {
            return new Pagina<>(lista.stream().limit(limite).map(mapa).toList(), lista.size() > limite);
        }
    }

    public record Login(@NotBlank @Email @Size(max = 190) String email,
                        @NotBlank @Size(max = 72) String senha) {}
    public record Token(String token, Pessoa usuario) {}
    public record Pessoa(Long id, String nome, String email, Perfil perfil, boolean ativo, Long departamentoId) {
        public static Pessoa de(Usuario u) {
            return new Pessoa(u.id, u.nome, u.email, u.perfil, u.ativo, u.departamento == null ? null : u.departamento.id);
        }
    }
    public record SalvarUsuario(@NotBlank @Size(max = 100) String nome,
                                @NotBlank @Email @Size(max = 190) String email,
                                @Size(min = 12, max = 72) String senha, @NotNull Perfil perfil,
                                boolean ativo, @Positive Long departamentoId) {}
    public record SalvarDepartamento(@NotBlank @Size(max = 100) String nome, boolean ativo) {}
    public record Opcao(Long id, String nome, boolean ativo) {}
    public record SalvarContato(@NotBlank @Size(max = 100) String nome, @Email @Size(max = 190) String email,
                                @Size(max = 32) String telefone) {}
    public record Ficha(Long id, String nome, Canal canal, String email, String telefone, boolean ativo) {
        public static Ficha de(Contato c) {
            return new Ficha(c.id, c.nome, c.canal, c.email, c.telefone, c.ativo);
        }
    }
    public record Atendimento(Long id, Ficha contato, Canal canal, Estado estado, Long atendenteId, String atendente,
                              Long departamentoId, String departamento, long naoLidas, String previa, Instant atualizadaEm) {}
    public record Sessao(String token, Instant expiraEm, boolean upload) {}
    public record EstadoWidget(Long conversaId, Estado estado, boolean upload) {}
    public record Enviar(@Size(max = 4000) String texto,
                         @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{1,64}") String clientId) {}
    public record Confirmar(@NotNull @Positive Long ate, boolean visivel) {}
    public record Arquivo(Long id, String nome, String mime, long tamanho) {}
    public record Item(Long id, Direcao direcao, String texto, Status status, Instant criadaEm, Arquivo anexo,
                       boolean midiaPendente, String erro, boolean resultadoIncerto) {
        public static Item de(Mensagem m) {
            Anexo a = m.anexo;
            return new Item(m.id, m.direcao, m.texto, m.status, m.criadaEm,
                    a == null ? null : new Arquivo(a.id, a.nome, a.mime, a.tamanho),
                    m.midiaExterna != null && a == null && m.erro == null, m.erro, m.resultadoIncerto);
        }
    }
    public record Atualizacao(Long id, Status status, Arquivo anexo, boolean midiaPendente, String erro, boolean resultadoIncerto) {
        public static Atualizacao de(Mensagem m) {
            Item item = Item.de(m);
            return new Atualizacao(item.id(), item.status(), item.anexo(), item.midiaPendente(), item.erro(), item.resultadoIncerto());
        }
    }
    public record Destino(@Positive Long usuarioId, @Positive Long departamentoId, @Size(max = 240) String motivo) {}
    public record Movimento(Long id, String autor, String origem, String destino, String motivo, Instant criadaEm) {}
    public record SalvarResposta(@NotBlank @Size(max = 60) String atalho,
                                 @NotBlank @Size(max = 4000) String conteudo, boolean ativo) {}
    public record Resposta(Long id, String atalho, String conteudo, boolean ativo) {
        public static Resposta de(RespostaRapida r) {
            return new Resposta(r.id, r.atalho, r.conteudo, r.ativo);
        }
    }
}
