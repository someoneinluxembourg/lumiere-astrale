package org.lumiere.astrale.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * As chaves de acesso a' API. A chave so' aparece uma vez, na criacao; o banco guarda o resumo
 * (SHA-256), como se guarda uma senha.
 */
@Component
public class ChavesDeApi {

    public record Chave(long id, String nome, String prefixo, String criadaEm, String revogadaEm, String usadaEm, long usos) {

        public boolean ativa() {
            return revogadaEm == null;
        }
    }

    private static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private final SecureRandom sorte = new SecureRandom();
    private final JdbcClient jdbc;

    public ChavesDeApi(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Cria e devolve a chave inteira, que nao sera' mostrada de novo. */
    public String criar(String nome) {
        StringBuilder s = new StringBuilder("la_");
        for (int i = 0; i < 36; i++) {
            s.append(LETRAS.charAt(sorte.nextInt(LETRAS.length())));
        }
        String chave = s.toString();
        jdbc.sql("insert into chave_de_api (nome, prefixo, resumo, criada_em) values (:n, :p, :r, :em)")
                .param("n", nome.strip()).param("p", chave.substring(0, 9)).param("r", resumo(chave))
                .param("em", Instant.now().toString()).update();
        return chave;
    }

    public Optional<Chave> conferir(String chave) {
        if (chave == null || !chave.startsWith("la_")) {
            return Optional.empty();
        }
        Optional<Chave> c = jdbc.sql("""
                select id, nome, prefixo, criada_em, revogada_em, usada_em, usos from chave_de_api
                 where resumo = :r and revogada_em is null
                """).param("r", resumo(chave)).query(this::ler).optional();
        c.ifPresent(x -> jdbc.sql("update chave_de_api set usada_em = :em, usos = usos + 1 where id = :id")
                .param("em", Instant.now().toString()).param("id", x.id()).update());
        return c;
    }

    public List<Chave> todas() {
        return jdbc.sql("select id, nome, prefixo, criada_em, revogada_em, usada_em, usos from chave_de_api order by id desc")
                .query(this::ler).list();
    }

    public void revogar(long id) {
        jdbc.sql("update chave_de_api set revogada_em = :em where id = :id and revogada_em is null")
                .param("em", Instant.now().toString()).param("id", id).update();
    }

    private Chave ler(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new Chave(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getString(6), rs.getLong(7));
    }

    static String resumo(String chave) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(chave.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
