package org.lumiere.astrale.web;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.lumiere.astrale.mapa.Almanaque;
import org.lumiere.astrale.mapa.Angulos;

/** O almanaque no JSON da API: as horas na hora local do lugar ("2026-12-03T08:12"), com o fuso. */
final class AlmanaqueJson {

    private AlmanaqueJson() {
    }

    static Map<String, Object> de(Almanaque.Resultado r) {
        ZoneId z = r.local().fuso();
        Map<String, Object> j = new LinkedHashMap<>();
        j.put("dia", r.dia().toString());
        j.put("local", Map.of("nome", r.local().nome(), "latitude", r.local().latitude(), "longitude", r.local().longitude(), "fuso", z.getId()));
        Map<String, Object> sol = new LinkedHashMap<>();
        sol.put("nascer", hora(r.nascer(), z));
        sol.put("por", hora(r.por(), z));
        sol.put("proximoNascer", hora(r.proximoNascer(), z));
        j.put("sol", sol);
        j.put("regenteDoDia", corpo(r.regenteDoDia()));
        List<Map<String, Object>> horas = new ArrayList<>();
        int i = 0;
        for (Almanaque.Hora h : r.horas()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("numero", ++i);
            x.put("diurna", h.diurna());
            x.put("regente", corpo(h.regente()));
            x.put("inicio", hora(h.inicio(), z));
            x.put("fim", hora(h.fim(), z));
            horas.add(x);
        }
        j.put("horas", horas);
        Map<String, Object> lua = new LinkedHashMap<>();
        lua.put("fase", Map.of("chave", r.faseDaLua().chave(), "nome", r.faseDaLua().nome(), "angulo", r.faseDaLua().angulo()));
        lua.put("iluminacao", Math.round(r.iluminacao() * 1000) / 10.0);
        lua.put("signoNoComeco", MapaJson.signo(r.luaNoComeco()));
        List<Map<String, Object>> mud = new ArrayList<>();
        for (Almanaque.Mudanca m : r.mudancas()) {
            mud.add(Map.of("quando", hora(m.quando(), z), "de", MapaJson.signo(m.de()), "para", MapaJson.signo(m.para())));
        }
        lua.put("mudancas", mud);
        List<Map<String, Object>> voc = new ArrayList<>();
        for (Almanaque.ForaDeCurso f : r.foraDeCurso()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("inicio", hora(f.inicio(), z));
            x.put("fim", hora(f.fim(), z));
            x.put("ultimoAspecto", f.ultimoAspecto());
            voc.add(x);
        }
        lua.put("foraDeCurso", voc);
        j.put("lua", lua);
        List<Map<String, Object>> fases = new ArrayList<>();
        for (Almanaque.Fase f : r.fasesDoMes()) {
            fases.add(Map.of("chave", f.chave(), "nome", f.nome(), "quando", hora(f.quando(), z)));
        }
        j.put("fasesDoMes", fases);
        List<Map<String, Object>> planetas = new ArrayList<>();
        for (Almanaque.Planeta p : r.planetas()) {
            Map<String, Object> x = corpo(p.corpo());
            x.put("signo", MapaJson.signo(p.signo()));
            x.put("grauTexto", Angulos.grausEMinutos(p.grau()));
            x.put("retrogrado", p.retrogrado());
            planetas.add(x);
        }
        j.put("planetas", planetas);
        return j;
    }

    private static String hora(Instant i, ZoneId z) {
        return i == null ? null : i.atZone(z).toLocalDateTime().withNano(0).toString();
    }

    private static Map<String, Object> corpo(org.lumiere.astrale.mapa.Corpo c) {
        Map<String, Object> x = new LinkedHashMap<>();
        x.put("chave", c.chave);
        x.put("nome", c.nome);
        x.put("glifo", MapaJson.glifo(c));
        return x;
    }
}
