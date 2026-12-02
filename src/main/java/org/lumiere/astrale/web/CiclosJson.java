package org.lumiere.astrale.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.lumiere.astrale.mapa.Corpo;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.mapa.Revolucao;
import org.lumiere.astrale.mapa.Sinastria;
import org.lumiere.astrale.mapa.TipoDeAspecto;
import org.lumiere.astrale.mapa.Transitos;
import org.lumiere.astrale.textos.Textos;

/** Os transitos, a revolucao solar e a sinastria no JSON da API. */
final class CiclosJson {

    private CiclosJson() {
    }

    static Map<String, Object> transitos(Transitos.Resultado r, Leitura leitura, LeituraDosCiclos ciclos, Textos textos,
                                         boolean comTextos) {
        Map<String, Object> j = new LinkedHashMap<>();
        j.put("natal", MapaJson.de(r.natal(), leitura, textos, false));
        j.put("momento", r.momento().toString());
        List<Map<String, Object>> corpos = new ArrayList<>();
        r.posicoes().forEach(p -> corpos.add(MapaJson.corpo(p)));
        j.put("corpos", corpos);
        List<Map<String, Object>> aspectos = new ArrayList<>();
        for (Transitos.Transito t : r.aspectos()) {
            Map<String, Object> a = aspecto(t.transito().corpo(), t.natal(), t.tipo(), t.orbe());
            a.put("aplicativo", t.aplicativo());
            if (comTextos) {
                a.put("titulo", ciclos.titulo(t));
                a.put("interpretacaoHtml", ciclos.transito(t));
            }
            aspectos.add(a);
        }
        j.put("aspectos", aspectos);
        List<Map<String, Object>> eventos = new ArrayList<>();
        for (Transitos.Evento e : r.periodo()) {
            Map<String, Object> x = aspecto(e.transito(), e.natal(), e.tipo(), 0);
            x.remove("orbe");
            x.put("data", e.data().toString());
            x.put("retrogrado", e.retrogrado());
            eventos.add(x);
        }
        j.put("periodo", Map.of("de", r.de().toString(), "ate", r.ate().toString(), "eventos", eventos));
        if (comTextos) {
            j.put("introducaoHtml", ciclos.introducao("transito.introducao"));
        }
        return j;
    }

    static Map<String, Object> revolucao(Revolucao.Resultado r, Leitura leitura, LeituraDosCiclos ciclos, Textos textos,
                                         boolean comTextos) {
        Map<String, Object> j = MapaJson.de(r.mapa(), leitura, textos, comTextos);
        Map<String, Object> rev = new LinkedHashMap<>();
        rev.put("ano", r.ano());
        rev.put("instante", r.instante().toString());
        rev.put("local", r.mapa().momento().local().toString());
        rev.put("lugar", r.mapa().pedido().local().nome());
        j.put("revolucao", rev);
        if (comTextos) {
            j.put("introducaoHtml", ciclos.introducao("revolucao.introducao"));
        }
        return j;
    }

    static Map<String, Object> sinastria(Sinastria.Resultado r, Leitura leitura, LeituraDosCiclos ciclos, Textos textos,
                                         boolean comTextos) {
        String na = nome(r.a(), "Pessoa 1"), nb = nome(r.b(), "Pessoa 2");
        Map<String, Object> j = new LinkedHashMap<>();
        j.put("a", MapaJson.de(r.a(), leitura, textos, false));
        j.put("b", MapaJson.de(r.b(), leitura, textos, false));
        List<Map<String, Object>> aspectos = new ArrayList<>();
        for (Sinastria.Cruzado c : r.aspectos()) {
            Map<String, Object> a = aspecto(c.a(), c.b(), c.tipo(), c.orbe());
            if (comTextos) {
                a.put("titulo", ciclos.titulo(c, na, nb));
                a.put("interpretacaoHtml", ciclos.sinastria(c, na, nb));
            }
            aspectos.add(a);
        }
        j.put("aspectos", aspectos);
        j.put("aNasCasasDeB", casas(r.deANasCasasDeB(), ciclos, comTextos, na, nb));
        j.put("bNasCasasDeA", casas(r.deBNasCasasDeA(), ciclos, comTextos, nb, na));
        if (comTextos) {
            j.put("introducaoHtml", ciclos.introducao("sinastria.introducao"));
        }
        return j;
    }

    static String nome(Mapa m, String padrao) {
        return m.pedido().nome() == null || m.pedido().nome().isBlank() ? padrao : m.pedido().nome();
    }

    private static List<Map<String, Object>> casas(List<Sinastria.NaCasa> l, LeituraDosCiclos ciclos, boolean comTextos,
                                                   String pessoa, String outra) {
        List<Map<String, Object>> r = new ArrayList<>();
        for (Sinastria.NaCasa n : l) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("corpo", n.corpo().chave);
            x.put("nome", n.corpo().nome);
            x.put("glifo", MapaJson.glifo(n.corpo()));
            x.put("casa", n.casa());
            if (comTextos) {
                x.put("interpretacaoHtml", ciclos.naCasa(n, pessoa, outra));
            }
            r.add(x);
        }
        return r;
    }

    private static Map<String, Object> aspecto(Corpo a, Corpo b, TipoDeAspecto t, double orbe) {
        Map<String, Object> x = new LinkedHashMap<>();
        x.put("a", a.chave);
        x.put("b", b.chave);
        x.put("nomeA", a.nome);
        x.put("nomeB", b.nome);
        x.put("glifoA", MapaJson.glifo(a));
        x.put("glifoB", MapaJson.glifo(b));
        x.put("tipo", t.chave);
        x.put("tipoNome", t.nome);
        x.put("glifo", Character.toString(t.glifo));
        x.put("natureza", t.natureza.name().toLowerCase());
        x.put("orbe", orbe);
        return x;
    }
}
