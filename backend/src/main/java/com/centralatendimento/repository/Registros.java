package com.centralatendimento.repository;

import com.centralatendimento.model.*;
import com.centralatendimento.model.Tipos.*;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class Registros {
    private final EntityManager em;
    private final UsuarioRepository usuarios;

    public Registros(EntityManager em, UsuarioRepository usuarios) {
        this.em = em;
        this.usuarios = usuarios;
    }

    public <T> T obter(Class<T> classe, Object id) { return em.find(classe, id); }

    public <T> T travar(Class<T> classe, Object id) {
        T valor = em.find(classe, id);
        if (valor != null) em.refresh(valor, LockModeType.PESSIMISTIC_WRITE);
        return valor;
    }

    public void inserir(Object registro) { em.persist(registro); }

    public Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElse(null);
    }

    public List<Usuario> usuarios(boolean somenteAtivos, int pagina, int limite) {
        return em.createQuery("from Usuario where :ativos = false or ativo = true order by nome, id", Usuario.class)
                .setParameter("ativos", somenteAtivos).setFirstResult(pagina * limite).setMaxResults(limite + 1).getResultList();
    }

    public List<Departamento> departamentos(boolean somenteAtivos, int pagina, int limite) {
        return em.createQuery("from Departamento where :ativos = false or ativo = true order by nome, id", Departamento.class)
                .setParameter("ativos", somenteAtivos).setFirstResult(pagina * limite).setMaxResults(limite + 1).getResultList();
    }

    public List<RespostaRapida> respostas(boolean somenteAtivas, int pagina, int limite) {
        return em.createQuery("from RespostaRapida where :ativas = false or ativo = true order by atalho, id", RespostaRapida.class)
                .setParameter("ativas", somenteAtivas).setFirstResult(pagina * limite).setMaxResults(limite + 1).getResultList();
    }

    public List<Contato> contatos(String busca, int pagina, int limite) {
        return em.createQuery("""
                from Contato c where lower(c.nome) like :busca escape '!'
                or lower(c.email) like :busca escape '!' or c.telefone like :busca escape '!'
                order by c.nome, c.id
                """, Contato.class).setParameter("busca", filtro(busca))
                .setFirstResult(pagina * limite).setMaxResults(limite + 1).getResultList();
    }

    public boolean contatoAcessivel(Long contato, Usuario u) {
        return !em.createQuery("""
                select c.id from Conversa c left join c.atendente a left join c.departamento d
                where c.contato.id = :contato and
                (a.id = :usuario or (a.id is null and c.estado = :fila and (d.id is null or (d.id = :dep and d.ativo = true))))
                """, Long.class).setParameter("contato", contato).setParameter("usuario", u.id)
                .setParameter("dep", u.departamento == null ? null : u.departamento.id)
                .setParameter("fila", Estado.AGUARDANDO).setMaxResults(1).getResultList().isEmpty();
    }

    public List<Conversa> conversas(Usuario u, String busca, Estado estado, int pagina, int limite) {
        return em.createQuery("""
                select c from Conversa c join fetch c.contato ct left join fetch c.atendente a left join fetch c.departamento d
                where (:admin = true or a.id = :usuario or
                    (a.id is null and c.estado = :fila and (d.id is null or (d.id = :dep and d.ativo = true))))
                and (:estado is null or c.estado = :estado)
                and (lower(ct.nome) like :busca escape '!' or lower(ct.email) like :busca escape '!'
                    or ct.telefone like :busca escape '!')
                order by c.atualizadaEm desc, c.id desc
                """, Conversa.class).setParameter("admin", u.perfil == Perfil.ADMIN).setParameter("usuario", u.id)
                .setParameter("dep", u.departamento == null ? null : u.departamento.id)
                .setParameter("fila", Estado.AGUARDANDO).setParameter("estado", estado)
                .setParameter("busca", filtro(busca)).setFirstResult(pagina * limite)
                .setMaxResults(limite + 1).getResultList();
    }

    public Conversa ativa(Contato contato) {
        return em.createQuery("from Conversa where contato = :contato and ativa = true", Conversa.class)
                .setParameter("contato", contato).setLockMode(LockModeType.PESSIMISTIC_WRITE).getSingleResultOrNull();
    }

    public List<Mensagem> mensagens(Long conversa, Long apos, Long antes, int limite) {
        String direcao = apos != null ? "asc" : "desc";
        return em.createQuery("""
                select m from Mensagem m left join fetch m.anexo
                where m.conversa.id = :conversa and (:apos is null or m.id > :apos)
                and (:antes is null or m.id < :antes) order by m.id
                """ + " " + direcao, Mensagem.class).setParameter("conversa", conversa)
                .setParameter("apos", apos).setParameter("antes", antes).setMaxResults(limite + 1).getResultList();
    }

    public List<Mensagem> atualizacoes(Long conversa, List<Long> ids) {
        return em.createQuery("select m from Mensagem m left join fetch m.anexo where m.conversa.id = :c and m.id in :ids",
                Mensagem.class).setParameter("c", conversa).setParameter("ids", ids).getResultList();
    }

    public Mensagem idempotente(Long conversa, Direcao direcao, String clientId) {
        return em.createQuery("from Mensagem where conversa.id = :c and direcao = :d and clientId = :chave", Mensagem.class)
                .setParameter("c", conversa).setParameter("d", direcao).setParameter("chave", clientId).getSingleResultOrNull();
    }

    public long naoLidas(Long conversa) {
        return em.createQuery("select count(m) from Mensagem m where m.conversa.id = :c and m.direcao = :d and m.status <> :s", Long.class)
                .setParameter("c", conversa).setParameter("d", Direcao.ENTRADA).setParameter("s", Status.VISUALIZADA).getSingleResult();
    }

    public Mensagem idempotenteContato(Long contato, String clientId) {
        return em.createQuery("""
                from Mensagem where conversa.contato.id = :contato and direcao = :direcao and clientId = :chave
                order by id desc
                """, Mensagem.class).setParameter("contato", contato).setParameter("direcao", Direcao.ENTRADA)
                .setParameter("chave", clientId).setMaxResults(1).getSingleResultOrNull();
    }

    public void confirmar(Long conversa, Direcao direcao, Long ate, Status novo) {
        List<Status> anteriores = novo == Status.VISUALIZADA ? List.of(Status.ENVIADA, Status.ENTREGUE) : List.of(Status.ENVIADA);
        em.createQuery("update Mensagem set status = :novo where conversa.id = :c and direcao = :d and id <= :ate and status in :anteriores")
                .setParameter("novo", novo).setParameter("c", conversa).setParameter("d", direcao)
                .setParameter("ate", ate).setParameter("anteriores", anteriores).executeUpdate();
    }

    public List<Transferencia> historico(Long conversa, int pagina, int limite) {
        return em.createQuery("from Transferencia where conversa.id = :c order by id desc", Transferencia.class)
                .setParameter("c", conversa).setFirstResult(pagina * limite).setMaxResults(limite + 1).getResultList();
    }

    public void limparSessoes() {
        em.createQuery("delete from SessaoWeb where expiraEm < :agora")
                .setParameter("agora", Instant.now()).executeUpdate();
    }

    public Contato contatoWhatsapp(String numero, String nome) {
        em.createNativeQuery("""
                insert into contato (canal, identificador_externo, telefone, nome, ativo, criado_em)
                values ('WHATSAPP', :num, :num, :nome, b'1', UTC_TIMESTAMP(6))
                on duplicate key update id = id
                """).setParameter("num", numero).setParameter("nome", nome).executeUpdate();
        return em.createQuery("from Contato where canal = :canal and identificadorExterno = :num", Contato.class)
                .setParameter("canal", Canal.WHATSAPP).setParameter("num", numero)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).getSingleResult();
    }

    public Mensagem mensagemExterna(String id) {
        return em.createQuery("from Mensagem where idExterno = :id", Mensagem.class)
                .setParameter("id", id).getSingleResultOrNull();
    }

    public Mensagem mensagemCallback(String id) {
        return em.createQuery("from Mensagem where callback = :id", Mensagem.class)
                .setParameter("id", id).getSingleResultOrNull();
    }

    public StatusWhatsapp statusExterno(String id) {
        em.createNativeQuery("""
                insert into status_whatsapp (id_externo, status) values (:id, 'PENDENTE')
                on duplicate key update id_externo = id_externo
                """).setParameter("id", id).executeUpdate();
        return travar(StatusWhatsapp.class, id);
    }

    public List<Long> pendentesWhatsapp() {
        return em.createQuery("""
                select m.id from Mensagem m where m.status = :status and m.conversa.canal = :canal
                and m.direcao = :direcao and m.resultadoIncerto = false order by m.id
                """, Long.class).setParameter("status", Status.PENDENTE).setParameter("canal", Canal.WHATSAPP)
                .setParameter("direcao", Direcao.SAIDA).setMaxResults(5).getResultList();
    }

    public List<Mensagem> midiasPendentes() {
        return em.createQuery("""
                select m from Mensagem m left join fetch m.anexo a where m.midiaExterna is not null and a.id is null
                and m.erro is null and (m.proximaMidia is null or m.proximaMidia <= :agora) order by m.id
                """, Mensagem.class).setParameter("agora", Instant.now()).setMaxResults(5).getResultList();
    }

    private String filtro(String busca) {
        return "%" + busca.toLowerCase(java.util.Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
