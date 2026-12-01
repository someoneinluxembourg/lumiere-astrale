package org.lumiere.astrale.copias;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.lumiere.astrale.Configuracao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * A copia diaria do que so' existe aqui: os textos editados e as chaves da API.
 *
 * As cidades ficam de fora (voltam do GeoNames na proxima subida), e por isso a copia e' pequena:
 * um banco SQLite com as duas tabelas, {@code astrale-AAAA-MM-DD.db}, um por dia, os ultimos
 * {@value #DIAS}. Para restaurar, veja o README.
 */
@Component
public class Copias {

    static final int DIAS = 30;
    private static final Logger log = LoggerFactory.getLogger(Copias.class);

    private final DataSource banco;
    private final Configuracao config;

    Copias(DataSource banco, Configuracao config) {
        this.banco = banco;
        this.config = config;
    }

    /** Tambem a cada subida: depois de uma atualizacao, a copia do dia ja' sai da versao nova. */
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    void todoDia() {
        if (config.copias() == null || config.copias().isBlank()) {
            return;
        }
        try {
            copiar();
        } catch (Exception e) {
            log.error("a copia diaria falhou", e);
        }
    }

    /** Faz a copia de hoje (refaz, se ja' houver) e apaga as que passaram de {@value #DIAS}. */
    public Path copiar() throws IOException, SQLException {
        Path pasta = Path.of(config.copias());
        Files.createDirectories(pasta);
        Path destino = pasta.resolve("astrale-" + LocalDate.now(ZoneOffset.UTC) + ".db");
        Path provisorio = pasta.resolve(destino.getFileName() + ".parte");
        Files.deleteIfExists(provisorio);
        // ATTACH vale so' para a conexao: tudo aqui usa a mesma
        try (Connection c = banco.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("attach database ? as copia")) {
                ps.setString(1, provisorio.toString());
                ps.execute();
            }
            try (Statement s = c.createStatement()) {
                s.execute("create table copia.texto as select * from main.texto");
                s.execute("create table copia.chave_de_api as select * from main.chave_de_api");
                s.execute("detach database copia");
            }
        }
        Files.move(provisorio, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        apagarAntigas(pasta);
        log.info("copia de hoje em {}", destino);
        return destino;
    }

    private void apagarAntigas(Path pasta) throws IOException {
        List<Path> copias;
        try (Stream<Path> s = Files.list(pasta)) {
            copias = s.filter(p -> p.getFileName().toString().matches("astrale-\\d{4}-\\d{2}-\\d{2}\\.db")).sorted().toList();
        }
        for (int i = 0; i < copias.size() - DIAS; i++) {
            Files.delete(copias.get(i));
        }
    }
}
