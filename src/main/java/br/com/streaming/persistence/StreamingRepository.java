package br.com.streaming.persistence;

import br.com.streaming.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class StreamingRepository {
    private final JdbcTemplate jdbc;
    private static final RowMapper<Usuario> USUARIO = (rs, row) -> new Usuario(rs.getLong("id"), rs.getLong("conta_id"),
            rs.getString("nome"), rs.getString("email"), rs.getString("senha"), rs.getInt("idade"),
            TipoUsuario.valueOf(rs.getString("tipo")), rs.getBoolean("permite_adulto"));

    public StreamingRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public static String normalizarEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }
    public Optional<Usuario> usuario(String email) {
        return jdbc.query("SELECT * FROM usuario WHERE email=?", USUARIO, normalizarEmail(email)).stream().findFirst();
    }
    public Optional<Usuario> usuarioPorId(long id) {
        return jdbc.query("SELECT * FROM usuario WHERE id=?", USUARIO, id).stream().findFirst();
    }
    public long criarConta(Plano plano) {
        return jdbc.queryForObject("INSERT INTO conta(plano) VALUES (?) RETURNING id", Long.class, plano.name());
    }
    public Usuario criarUsuario(long contaId, String nome, String email, String senha, int idade, TipoUsuario tipo, boolean permiteAdulto) {
        long id = jdbc.queryForObject("""
                INSERT INTO usuario(conta_id,nome,email,senha,idade,tipo,permite_adulto)
                VALUES (?,?,?,?,?,?,?) RETURNING id
                """, Long.class, contaId, nome.trim(), normalizarEmail(email), senha, idade, tipo.name(), permiteAdulto);
        return new Usuario(id, contaId, nome.trim(), normalizarEmail(email), senha, idade, tipo, permiteAdulto);
    }
    public Optional<Conta> conta(long id, boolean bloquear) {
        return jdbc.query("SELECT * FROM conta WHERE id=?" + (bloquear ? " FOR UPDATE" : ""),
                (rs, row) -> new Conta(rs.getLong("id"), Plano.valueOf(rs.getString("plano"))), id).stream().findFirst();
    }
    public int convidados(long contaId) {
        return jdbc.queryForObject("SELECT count(*) FROM usuario WHERE conta_id=? AND tipo='NAO_ASSINANTE'", Integer.class, contaId);
    }
    public Optional<Usuario> usuarioDaConta(long contaId, long id) {
        return jdbc.query("SELECT * FROM usuario WHERE conta_id=? AND id=?", USUARIO, contaId, id).stream().findFirst();
    }
    public void removerUsuario(long id) { jdbc.update("DELETE FROM usuario WHERE id=?", id); }
    public void removerConta(long id) { jdbc.update("DELETE FROM conta WHERE id=?", id); }
    public void removerConvidados(long contaId) { jdbc.update("DELETE FROM usuario WHERE conta_id=? AND tipo='NAO_ASSINANTE'", contaId); }
    public void mudarPlano(long contaId, Plano plano) { jdbc.update("UPDATE conta SET plano=? WHERE id=?", plano.name(), contaId); }
    public List<Filme> filmes() {
        return jdbc.query("SELECT * FROM filme ORDER BY id", (rs, row) -> new Filme(rs.getLong("id"), rs.getString("titulo"),
                rs.getString("genero"), rs.getInt("classificacao"), Plano.valueOf(rs.getString("plano_minimo")), rs.getInt("duracao_segundos")));
    }
    public Optional<Filme> filme(long id) { return filmes().stream().filter(f -> f.id() == id).findFirst(); }
    public Historico registrar(long usuarioId, Filme filme, Instant instante) {
        long id = jdbc.queryForObject("INSERT INTO historico(usuario_id,filme_id,assistido_em) VALUES (?,?,?) RETURNING id",
                Long.class, usuarioId, filme.id(), Timestamp.from(instante));
        return new Historico(id, filme.id(), filme.titulo(), instante);
    }
    public List<Historico> historico(long usuarioId) {
        return jdbc.query("""
                SELECT h.id,h.filme_id,f.titulo,h.assistido_em FROM historico h
                JOIN filme f ON f.id=h.filme_id WHERE h.usuario_id=? ORDER BY h.assistido_em,h.id
                """, (rs, row) -> new Historico(rs.getLong("id"), rs.getLong("filme_id"), rs.getString("titulo"),
                rs.getTimestamp("assistido_em").toInstant()), usuarioId);
    }
}
