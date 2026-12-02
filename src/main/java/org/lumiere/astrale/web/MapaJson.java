package org.lumiere.astrale.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.lumiere.astrale.mapa.Calculador;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.mapa.Signo;
import org.lumiere.astrale.textos.Textos;

/** O mapa no JSON da API, com as chaves em portugues. */
final class MapaJson {

    private MapaJson() {
    }

    static Map<String, Object> de(Mapa m, Leitura leitura, Textos textos, boolean comTextos) {
        Map<String, Object> r = new LinkedHashMap<>();
        var p = m.pedido();
        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("nome", p.nome());
        pedido.put("data", p.data().toString());
        pedido.put("hora", p.hora() != null ? p.hora().toString() : null);
        pedido.put("local", Map.of("nome", p.local().nome(), "latitude", p.local().latitude(), "longitude",
                p.local().longitude(), "fuso", p.local().fuso().getId()));
        pedido.put("zodiaco", p.zodiaco().name().toLowerCase());
        r.put("pedido", pedido);

        var mo = m.momento();
        Map<String, Object> momento = new LinkedHashMap<>();
        momento.put("local", mo.local().toString());
        momento.put("deslocamento", mo.deslocamento().getId().equals("Z") ? "+00:00" : mo.deslocamento().getId());
        momento.put("fuso", mo.fuso());
        momento.put("utc", mo.utc().toString());
        momento.put("diaJuliano", mo.diaJuliano());
        momento.put("horaConhecida", mo.horaConhecida());
        momento.put("aviso", mo.aviso());
        r.put("momento", momento);

        List<Map<String, Object>> corpos = new ArrayList<>();
        for (Mapa.Posicao x : m.posicoes()) {
            Map<String, Object> c = corpo(x);
            if (comTextos) {
                c.put("titulo", leitura.titulo(x));
                c.put("interpretacaoHtml", leitura.texto(x));
            }
            corpos.add(c);
        }
        r.put("corpos", corpos);

        if (m.casas() != null) {
            Map<String, Object> casas = new LinkedHashMap<>();
            casas.put("sistema", m.casas().sistema().name().toLowerCase());
            casas.put("sistemaPedido", m.casas().pedido().name().toLowerCase());
            List<Map<String, Object>> cs = new ArrayList<>();
            for (int i = 1; i <= 12; i++) {
                cs.add(Map.of("casa", i, "longitude", m.casas().cuspides()[i - 1], "signo", signo(m.casas().signoDaCasa(i)),
                        "grauTexto", m.casas().grauDaCasa(i)));
            }
            casas.put("cuspides", cs);
            casas.put("ascendente", m.casas().ascendente());
            casas.put("meioDoCeu", m.casas().meioDoCeu());
            r.put("casas", casas);
        } else {
            r.put("casas", null);
        }

        List<Map<String, Object>> aspectos = new ArrayList<>();
        for (Mapa.Aspecto a : m.aspectos()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("a", a.a().chave);
            x.put("b", a.b().chave);
            x.put("nomeA", a.a().nome);
            x.put("nomeB", a.b().nome);
            x.put("tipo", a.tipo().chave);
            x.put("tipoNome", a.tipo().nome);
            x.put("glifo", Character.toString(a.tipo().glifo));
            x.put("natureza", a.tipo().natureza.name().toLowerCase());
            x.put("angulo", a.tipo().angulo);
            x.put("orbe", a.orbe());
            x.put("aplicativo", a.aplicativo());
            aspectos.add(x);
        }
        r.put("aspectos", aspectos);

        Map<String, Object> dist = new LinkedHashMap<>();
        Map<String, Integer> el = new LinkedHashMap<>();
        m.distribuicao().elementos().forEach((k, v) -> el.put(k.chave, v));
        Map<String, Integer> mod = new LinkedHashMap<>();
        m.distribuicao().modalidades().forEach((k, v) -> mod.put(k.chave, v));
        dist.put("elementos", el);
        dist.put("modalidades", mod);
        dist.put("elementoDominante", m.distribuicao().elementoDominante().chave);
        dist.put("modalidadeDominante", m.distribuicao().modalidadeDominante().chave);
        r.put("distribuicao", dist);

        r.put("faseDaLua", Map.of("chave", m.faseDaLua().chave(), "nome", m.faseDaLua().nome(), "angulo",
                m.faseDaLua().angulo()));
        r.put("luaDoDia", m.luaDoDia() == null ? null : Map.of("de", m.luaDoDia().de(), "ate", m.luaDoDia().ate()));
        if (comTextos) {
            Map<String, Object> t = new LinkedHashMap<>();
            leitura.pilares(m).forEach(pl -> t.put(pl.corpo().chave + "Signo", pl.html()));
            t.put("faseDaLua", textos.html("fase." + m.faseDaLua().chave()));
            t.put("elementoDominante", textos.html("elemento." + m.distribuicao().elementoDominante().chave));
            r.put("textos", t);
        }
        r.put("efemerides", "Swiss Ephemeris " + m.versaoDasEfemerides());
        r.put("utcTexto", "UTC" + Calculador.utc(m.momento().deslocamento()));
        return r;
    }

    /** Um corpo, sem leitura. */
    static Map<String, Object> corpo(Mapa.Posicao x) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("chave", x.corpo().chave);
        c.put("nome", x.corpo().nome);
        c.put("glifo", glifo(x.corpo()));
        c.put("longitude", x.longitude());
        c.put("latitude", x.latitude());
        c.put("velocidade", x.velocidade());
        c.put("signo", signo(x.signo()));
        c.put("grau", x.grauNoSigno());
        c.put("grauTexto", x.grau());
        c.put("casa", x.casa());
        c.put("retrogrado", x.retrogrado());
        return c;
    }

    static String glifo(org.lumiere.astrale.mapa.Corpo c) {
        return c.sigla().isEmpty() ? Character.toString(c.glifo) : c.sigla();
    }

    static Map<String, Object> signo(Signo s) {
        return Map.of("chave", s.chave, "nome", s.nome, "glifo", Character.toString(s.glifo));
    }
}
