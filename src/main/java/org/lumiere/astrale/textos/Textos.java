package org.lumiere.astrale.textos;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.lumiere.astrale.mapa.Corpo;
import org.lumiere.astrale.mapa.Signo;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Os textos do site e das interpretacoes. O padrao vem de {@code textos-padrao.txt}; o que a casa
 * edita fica no banco e vale no lugar dele. "Restaurar" apaga a edicao e o padrao volta.
 *
 * As combinacoes (planeta no signo, planeta na casa) tem o padrao em {@code textos-combinacoes.txt}
 * (os rascunhos). A que ficar vazia tem a interpretacao montada com o texto do planeta, a
 * expressao do signo e o tema da casa.
 */
@Component
public class Textos {

    public enum Formato {
        CURTO, LONGO
    }

    public record Definicao(String chave, String grupo, String rotulo, Formato formato, String padrao) {
    }

    /** Uma definicao com o que vale hoje, para a tela de edicao. */
    public record Atual(Definicao definicao, String conteudo, boolean editado) {
    }

    private final JdbcClient jdbc;
    private final Map<String, Definicao> definicoes;
    private final Map<String, String> editados = new ConcurrentHashMap<>();

    public Textos(JdbcClient jdbc) throws IOException {
        this.jdbc = jdbc;
        Map<String, Definicao> d = new LinkedHashMap<>();
        try (InputStream in = Textos.class.getResourceAsStream("/textos-padrao.txt")) {
            ler(new String(in.readAllBytes(), StandardCharsets.UTF_8), d);
        }
        // os rascunhos das combinacoes; a que faltar no arquivo comeca vazia e a leitura sai dos moldes
        Map<String, Definicao> rascunhos = new LinkedHashMap<>();
        try (InputStream in = Textos.class.getResourceAsStream("/textos-combinacoes.txt")) {
            if (in != null) {
                ler(new String(in.readAllBytes(), StandardCharsets.UTF_8), rascunhos);
            }
        }
        for (Corpo c : Corpo.values()) {
            for (Signo s : Signo.values()) {
                String chave = "combinacao." + c.chave + ".signo." + s.chave;
                d.put(chave, new Definicao(chave, "Planeta no signo", c.nome + " em " + s.nome, Formato.LONGO, rascunho(rascunhos, chave)));
            }
        }
        for (Corpo c : Corpo.values()) {
            if (c.tipo == Corpo.Tipo.ANGULO) {
                continue;
            }
            for (int casa = 1; casa <= 12; casa++) {
                String chave = "combinacao." + c.chave + ".casa." + casa;
                d.put(chave, new Definicao(chave, "Planeta na casa", c.nome + " na casa " + casa, Formato.LONGO, rascunho(rascunhos, chave)));
            }
        }
        this.definicoes = Collections.unmodifiableMap(d);
        jdbc.sql("select chave, conteudo from texto").query((rs, i) -> Map.entry(rs.getString(1), rs.getString(2)))
                .list().forEach(e -> editados.put(e.getKey(), e.getValue()));
    }

    private static String rascunho(Map<String, Definicao> rascunhos, String chave) {
        Definicao r = rascunhos.get(chave);
        return r == null ? "" : r.padrao();
    }

    /**
     * O formato do arquivo: cada texto comeca numa linha "@ chave | Grupo | Rotulo | curto|longo",
     * e o conteudo vai ate' o proximo "@". Linhas com "#" no comeco sao comentario.
     */
    static void ler(String arquivo, Map<String, Definicao> d) {
        String[] cab = null;
        StringBuilder corpo = new StringBuilder();
        for (String linha : (arquivo + "\n@").split("\n")) {
            if (linha.startsWith("@")) {
                if (cab != null) {
                    d.put(cab[0], new Definicao(cab[0], cab[1], cab[2],
                            "curto".equals(cab[3]) ? Formato.CURTO : Formato.LONGO, corpo.toString().strip()));
                }
                if (linha.length() > 1) {
                    String[] p = linha.substring(1).split("\\|");
                    cab = new String[] {p[0].strip(), p[1].strip(), p[2].strip(), p.length > 3 ? p[3].strip() : "longo"};
                }
                corpo.setLength(0);
            } else if (!linha.startsWith("#")) {
                corpo.append(linha).append('\n');
            }
        }
    }

    public String texto(String chave) {
        String e = editados.get(chave);
        if (e != null) {
            return e;
        }
        Definicao d = definicoes.get(chave);
        return d == null ? "" : d.padrao();
    }

    /** O texto ja' em HTML (paragrafos, negrito, italico e links). */
    public String html(String chave) {
        return Formatar.paraHtml(texto(chave));
    }

    /** O texto em HTML sem paragrafos, para dentro de uma frase. */
    public String linha(String chave) {
        return Formatar.linha(texto(chave).replaceAll("\\s*\\n\\s*", " "));
    }

    public boolean tem(String chave) {
        return !texto(chave).isBlank();
    }

    public Definicao definicao(String chave) {
        return definicoes.get(chave);
    }

    /** Agrupados na ordem do arquivo. */
    public Map<String, List<Atual>> porGrupo() {
        Map<String, List<Atual>> r = new LinkedHashMap<>();
        for (Definicao d : definicoes.values()) {
            r.computeIfAbsent(d.grupo(), g -> new ArrayList<>()).add(atual(d));
        }
        return r;
    }

    public Atual atual(Definicao d) {
        String e = editados.get(d.chave());
        return new Atual(d, e != null ? e : d.padrao(), e != null);
    }

    public void salvar(String chave, String conteudo) {
        if (!definicoes.containsKey(chave)) {
            throw new IllegalArgumentException("Texto desconhecido: " + chave);
        }
        String c = conteudo == null ? "" : conteudo.replace("\r\n", "\n").strip();
        if (c.equals(definicoes.get(chave).padrao())) {
            restaurar(chave);
            return;
        }
        jdbc.sql("""
                insert into texto (chave, conteudo, alterado_em) values (:c, :t, :em)
                on conflict (chave) do update set conteudo = excluded.conteudo, alterado_em = excluded.alterado_em
                """).param("c", chave).param("t", c).param("em", Instant.now().toString()).update();
        editados.put(chave, c);
    }

    public void restaurar(String chave) {
        jdbc.sql("delete from texto where chave = :c").param("c", chave).update();
        editados.remove(chave);
    }
}
