package org.lumiere.astrale.cidades;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.lumiere.astrale.Configuracao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * As cidades do mundo com mais de mil habitantes (GeoNames, CC BY 4.0): coordenadas e o fuso
 * IANA, que traz o historico do horario de verao de cada lugar. A busca e' local: o lugar de
 * nascimento de ninguem sai daqui para um servico de fora.
 */
@Component
public class Cidades {

    private static final Logger log = LoggerFactory.getLogger(Cidades.class);
    private static final Locale PT = Locale.forLanguageTag("pt-BR");
    private static final Pattern LATINO = Pattern.compile("[\\p{IsLatin}][\\p{IsLatin}\\s'’.\\-()]{1,58}");

    public record Cidade(long id, String nome, String regiao, String pais, double latitude, double longitude, String fuso,
                         long populacao) {

        public ZoneId zona() {
            return ZoneId.of(fuso);
        }

        public String nomeDoPais() {
            return Locale.of("", pais).getDisplayCountry(PT);
        }

        /** "Recife, Pernambuco, Brasil" */
        public String descricao() {
            StringBuilder s = new StringBuilder(nome);
            if (regiao != null && !regiao.isBlank() && !normalizar(regiao).equals(normalizar(nome))) {
                s.append(", ").append(regiao);
            }
            return s.append(", ").append(nomeDoPais()).toString();
        }
    }

    /** Uma resposta da busca: o nome como a pessoa o escreveu (Lisboa) e a cidade (Lisbon). */
    public record Achada(String exibicao, Cidade cidade) {

        public String rotulo() {
            Cidade c = cidade;
            String base = normalizar(exibicao).equals(normalizar(c.nome())) ? c.nome() : exibicao + " (" + c.nome() + ")";
            StringBuilder s = new StringBuilder(base);
            if (c.regiao() != null && !c.regiao().isBlank() && !normalizar(c.regiao()).equals(normalizar(c.nome()))) {
                s.append(", ").append(c.regiao());
            }
            return s.append(", ").append(c.nomeDoPais()).toString();
        }
    }

    private final JdbcClient jdbc;
    private final DataSource dados;
    private final Configuracao config;
    private volatile boolean prontas;

    public Cidades(JdbcClient jdbc, DataSource dados, Configuracao config) {
        this.jdbc = jdbc;
        this.dados = dados;
        this.config = config;
    }

    public boolean prontas() {
        return prontas;
    }

    public List<Achada> buscar(String texto, int limite) {
        String chave = normalizar(texto);
        if (chave.length() < 2) {
            return List.of();
        }
        // a faixa [chave, chave + '~') usa o indice; o LIKE do SQLite nao
        List<Achada> linhas = jdbc.sql("""
                select n.exibicao, c.id, c.nome, c.regiao, c.pais, c.latitude, c.longitude, c.fuso, c.populacao
                  from nome_de_cidade n join cidade c on c.id = n.cidade_id
                 where n.chave >= :de and n.chave < :ate
                 order by c.populacao desc, c.id
                 limit 400
                """).param("de", chave).param("ate", chave + "~")
                .query((rs, i) -> new Achada(rs.getString(1), new Cidade(rs.getLong(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getDouble(6), rs.getDouble(7), rs.getString(8),
                        rs.getLong(9))))
                .list();
        // uma linha por cidade: o nome principal quando e' ele que a pessoa digitou (Sao Paulo, e nao
        // "Sao Paolo"); senao, o nome alternativo mais curto que bate (Lisboa, para Lisbon)
        Map<Long, Achada> porCidade = new java.util.LinkedHashMap<>();
        for (Achada a : linhas) {
            Cidade c = a.cidade();
            Achada atual = porCidade.get(c.id());
            if (normalizar(c.nome()).startsWith(chave)) {
                porCidade.put(c.id(), new Achada(c.nome(), c));
            } else if (atual == null || (!atual.exibicao().equals(c.nome())
                                         && a.exibicao().length() < atual.exibicao().length())) {
                porCidade.put(c.id(), a);
            }
        }
        return porCidade.values().stream().limit(limite).toList();
    }

    public Optional<Cidade> porId(long id) {
        return jdbc.sql("select id, nome, regiao, pais, latitude, longitude, fuso, populacao from cidade where id = :id")
                .param("id", id)
                .query((rs, i) -> new Cidade(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getDouble(5), rs.getDouble(6), rs.getString(7), rs.getLong(8)))
                .optional();
    }

    public static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        return n.replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Na primeira subida, importa o arquivo do GeoNames; depois, so' confere. */
    @EventListener(ApplicationReadyEvent.class)
    public void preparar() {
        Integer ja = jdbc.sql("select count(*) from cidade").query(Integer.class).single();
        if (ja > 0) {
            prontas = true;
            log.info("{} cidades no banco", ja);
            return;
        }
        Path pasta = config.geonames() == null ? null : Path.of(config.geonames());
        if (pasta == null || !Files.isReadable(pasta.resolve("cities1000.txt"))) {
            log.warn("Sem o arquivo de cidades do GeoNames em {}: a busca de cidades fica vazia", pasta);
            return;
        }
        try {
            importar(pasta);
            prontas = true;
        } catch (Exception e) {
            log.error("Nao deu para importar as cidades", e);
        }
    }

    private void importar(Path pasta) throws Exception {
        long inicio = System.currentTimeMillis();
        Map<String, String> regioes = new HashMap<>();
        Path admin1 = pasta.resolve("admin1CodesASCII.txt");
        if (Files.isReadable(admin1)) {
            for (String linha : Files.readAllLines(admin1, StandardCharsets.UTF_8)) {
                String[] c = linha.split("\t");
                if (c.length >= 2) {
                    regioes.put(c[0], c[1]);
                }
            }
        }
        int cidades = 0, nomes = 0;
        try (var con = dados.getConnection();
             BufferedReader in = Files.newBufferedReader(pasta.resolve("cities1000.txt"), StandardCharsets.UTF_8)) {
            con.setAutoCommit(false);
            try (var pc = con.prepareStatement("insert into cidade values (?,?,?,?,?,?,?,?)");
                 var pn = con.prepareStatement("insert or ignore into nome_de_cidade values (?,?,?)")) {
                String linha;
                while ((linha = in.readLine()) != null) {
                    String[] c = linha.split("\t", -1);
                    if (c.length < 18 || c[17].isBlank()) {
                        continue;
                    }
                    long id = Long.parseLong(c[0]);
                    pc.setLong(1, id);
                    pc.setString(2, c[1]);
                    pc.setString(3, regioes.get(c[8] + "." + c[10]));
                    pc.setString(4, c[8]);
                    pc.setDouble(5, Double.parseDouble(c[4]));
                    pc.setDouble(6, Double.parseDouble(c[5]));
                    pc.setString(7, c[17]);
                    pc.setLong(8, c[14].isBlank() ? 0 : Long.parseLong(c[14]));
                    pc.addBatch();
                    cidades++;

                    Set<String> vistos = new LinkedHashSet<>();
                    for (String nome : nomesDa(c)) {
                        String chave = normalizar(nome);
                        if (chave.length() >= 2 && vistos.add(chave)) {
                            pn.setString(1, chave);
                            pn.setString(2, nome);
                            pn.setLong(3, id);
                            pn.addBatch();
                            nomes++;
                        }
                    }
                    if (cidades % 5000 == 0) {
                        pc.executeBatch();
                        pn.executeBatch();
                    }
                }
                pc.executeBatch();
                pn.executeBatch();
            }
            con.commit();
            con.setAutoCommit(true);
        }
        log.info("{} cidades e {} nomes importados em {} s", cidades, nomes, (System.currentTimeMillis() - inicio) / 1000);
    }

    /** O nome, o nome sem acento e os nomes alternativos em letras latinas (Lisboa, Bruxelas...). */
    private static List<String> nomesDa(String[] c) {
        LinkedHashSet<String> r = new LinkedHashSet<>();
        r.add(c[1]);
        r.add(c[2]);
        if (!c[3].isBlank()) {
            for (String alt : c[3].split(",")) {
                String a = alt.trim();
                // siglas de aeroporto e codigos (LIS, BRU) ficam de fora
                boolean sigla = a.length() <= 4 && a.equals(a.toUpperCase(Locale.ROOT));
                if (!sigla && LATINO.matcher(a).matches()) {
                    r.add(a);
                }
            }
        }
        return List.copyOf(r);
    }
}
