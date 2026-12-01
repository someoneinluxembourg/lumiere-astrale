package org.lumiere.astrale.mapa;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.lumiere.astrale.efemerides.SwissEphemeris;
import org.lumiere.astrale.mapa.Mapa.Aspecto;
import org.lumiere.astrale.mapa.Mapa.Casas;
import org.lumiere.astrale.mapa.Mapa.Distribuicao;
import org.lumiere.astrale.mapa.Mapa.FaseDaLua;
import org.lumiere.astrale.mapa.Mapa.LuaDoDia;
import org.lumiere.astrale.mapa.Mapa.Momento;
import org.lumiere.astrale.mapa.Mapa.Posicao;
import org.springframework.stereotype.Component;

/** Monta o mapa: o instante em tempo universal, os corpos, as casas e os aspectos. */
@Component
public class Calculador {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final SwissEphemeris swe;

    public Calculador(SwissEphemeris swe) {
        this.swe = swe;
    }

    public Mapa calcular(Pedido p) {
        int ano = p.data().getYear();
        if (ano < Pedido.PRIMEIRO_ANO || ano > Pedido.ULTIMO_ANO) {
            throw new PedidoInvalido("data", "Os mapas vão de " + Pedido.PRIMEIRO_ANO + " a " + Pedido.ULTIMO_ANO + ".");
        }
        boolean sideral = p.zodiaco() == Pedido.Zodiaco.SIDERAL;
        Momento m = momento(p, p.hora() != null ? p.hora() : LocalTime.NOON);

        List<Posicao> posicoes = new ArrayList<>();
        for (Corpo c : Corpo.values()) {
            if (c.swe < 0) {
                continue;
            }
            SwissEphemeris.Posicao s;
            try {
                s = swe.corpo(m.diaJuliano(), c.swe, sideral);
            } catch (SwissEphemeris.ErroDeCalculo e) {
                if (c == Corpo.QUIRON) {
                    continue; // fora do arquivo de asteroides: o mapa sai sem ele
                }
                throw e;
            }
            posicoes.add(posicao(c, s.longitude(), s.latitude(), s.velocidade()));
            if (c == Corpo.NODO_NORTE) {
                posicoes.add(posicao(Corpo.NODO_SUL, s.longitude() + 180, -s.latitude(), s.velocidade()));
            }
        }

        Casas casas = null;
        if (p.horaConhecida()) {
            SwissEphemeris.Casas sc = swe.casas(m.diaJuliano(), p.local().latitude(), p.local().longitude(),
                    p.casas().letra, sideral);
            Pedido.SistemaDeCasas usado = sc.deuCerto() ? p.casas() : Pedido.SistemaDeCasas.PORFIRIO;
            casas = new Casas(usado, p.casas(), sc.cuspides(), Angulos.normal(sc.ascendente()),
                    Angulos.normal(sc.meioDoCeu()));
            posicoes.add(posicao(Corpo.ASCENDENTE, casas.ascendente(), 0, null));
            posicoes.add(posicao(Corpo.MEIO_DO_CEU, casas.meioDoCeu(), 0, null));
            final Casas cs = casas;
            posicoes.replaceAll(x -> new Posicao(x.corpo(), x.longitude(), x.latitude(), x.velocidade(), x.signo(),
                    x.grauNoSigno(), casaDe(x.longitude(), cs.cuspides())));
        }

        LuaDoDia luaDoDia = null;
        if (!p.horaConhecida()) {
            double de = swe.corpo(momento(p, LocalTime.MIDNIGHT).diaJuliano(), Corpo.LUA.swe, sideral).longitude();
            double ate = swe.corpo(momento(p, LocalTime.of(23, 59)).diaJuliano(), Corpo.LUA.swe, sideral).longitude();
            luaDoDia = new LuaDoDia(de, ate);
        }

        return new Mapa(p, m, posicoes, casas, aspectos(posicoes), distribuicao(posicoes), fase(posicoes), luaDoDia,
                swe.versao());
    }

    /** A hora local levada ao tempo universal, com o fuso (e o horario de verao) daquele dia. */
    Momento momento(Pedido p, LocalTime hora) {
        LocalDateTime local = LocalDateTime.of(p.data(), hora);
        ZoneOffset deslocamento;
        String aviso = null;
        String fuso;
        if (p.fusoManual() != null) {
            deslocamento = p.fusoManual();
            fuso = "UTC" + utc(deslocamento);
        } else {
            ZoneRules regras = p.local().fuso().getRules();
            List<ZoneOffset> validos = regras.getValidOffsets(local);
            fuso = p.local().fuso().getId();
            if (validos.size() == 1) {
                deslocamento = validos.getFirst();
            } else {
                ZoneOffsetTransition t = regras.getTransition(local);
                deslocamento = t.getOffsetBefore();
                if (p.horaConhecida()) {
                    aviso = validos.isEmpty()
                            ? "Neste dia o relógio foi adiantado às " + HORA.format(t.getDateTimeBefore())
                              + " e a hora informada não existiu. Usamos o fuso de antes da mudança (UTC"
                              + utc(deslocamento) + ")."
                            : "Neste dia o relógio foi atrasado às " + HORA.format(t.getDateTimeBefore())
                              + " e a hora informada aconteceu duas vezes. Usamos a primeira (UTC"
                              + utc(deslocamento) + ").";
                }
            }
        }
        Instant utc = local.toInstant(deslocamento);
        ZonedDateTime u = utc.atZone(ZoneOffset.UTC);
        double horaUt = u.getHour() + u.getMinute() / 60.0 + u.getSecond() / 3600.0;
        double jd = swe.diaJuliano(u.getYear(), u.getMonthValue(), u.getDayOfMonth(), horaUt);
        return new Momento(local, deslocamento, fuso, utc, jd, p.horaConhecida(), aviso);
    }

    public static String utc(ZoneOffset o) {
        String id = o.getId();
        return "Z".equals(id) ? "+00:00" : id.replace('-', '−');
    }

    private static Posicao posicao(Corpo c, double longitude, double latitude, Double velocidade) {
        double l = Angulos.normal(longitude);
        return new Posicao(c, l, latitude, velocidade, Signo.de(l), l % 30.0, null);
    }

    static int casaDe(double longitude, double[] cuspides) {
        for (int i = 0; i < 12; i++) {
            double inicio = cuspides[i];
            double fim = cuspides[(i + 1) % 12];
            if (Angulos.arco(inicio, longitude) < Angulos.arco(inicio, fim)) {
                return i + 1;
            }
        }
        return 1;
    }

    static List<Aspecto> aspectos(List<Posicao> posicoes) {
        List<Posicao> entram = posicoes.stream().filter(x -> x.corpo() != Corpo.NODO_SUL).toList();
        List<Aspecto> r = new ArrayList<>();
        for (int i = 0; i < entram.size(); i++) {
            for (int j = i + 1; j < entram.size(); j++) {
                Posicao a = entram.get(i), b = entram.get(j);
                if (a.corpo().tipo == Corpo.Tipo.ANGULO && b.corpo().tipo == Corpo.Tipo.ANGULO) {
                    continue;
                }
                double d = Angulos.distancia(a.longitude(), b.longitude());
                for (TipoDeAspecto t : TipoDeAspecto.values()) {
                    double orbe = Math.abs(d - t.angulo);
                    if (orbe <= t.orbePara(a.corpo(), b.corpo())) {
                        r.add(new Aspecto(a.corpo(), b.corpo(), t, orbe, aplicativo(a, b, t, orbe)));
                        break;
                    }
                }
            }
        }
        r.sort(Comparator.comparingDouble(Aspecto::orbe));
        return r;
    }

    private static Boolean aplicativo(Posicao a, Posicao b, TipoDeAspecto t, double orbe) {
        if (a.velocidade() == null || b.velocidade() == null) {
            return null;
        }
        double dt = 0.01;
        double d = Angulos.distancia(a.longitude() + a.velocidade() * dt, b.longitude() + b.velocidade() * dt);
        return Math.abs(d - t.angulo) < orbe;
    }

    static Distribuicao distribuicao(List<Posicao> posicoes) {
        Map<Signo.Elemento, Integer> el = new EnumMap<>(Signo.Elemento.class);
        Map<Signo.Modalidade, Integer> mo = new EnumMap<>(Signo.Modalidade.class);
        for (Signo.Elemento e : Signo.Elemento.values()) {
            el.put(e, 0);
        }
        for (Signo.Modalidade x : Signo.Modalidade.values()) {
            mo.put(x, 0);
        }
        for (Posicao x : posicoes) {
            if (x.corpo().contaNaDistribuicao() || x.corpo() == Corpo.ASCENDENTE) {
                el.merge(x.signo().elemento, 1, Integer::sum);
                mo.merge(x.signo().modalidade, 1, Integer::sum);
            }
        }
        Signo.Elemento de = el.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
        Signo.Modalidade dm = mo.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
        return new Distribuicao(el, mo, de, dm);
    }

    static FaseDaLua fase(List<Posicao> posicoes) {
        double sol = posicoes.stream().filter(x -> x.corpo() == Corpo.SOL).findFirst().orElseThrow().longitude();
        double lua = posicoes.stream().filter(x -> x.corpo() == Corpo.LUA).findFirst().orElseThrow().longitude();
        double a = Angulos.arco(sol, lua);
        String[][] fases = {
                {"nova", "Lua Nova"}, {"crescente", "Lua Crescente"}, {"quarto-crescente", "Quarto Crescente"},
                {"gibosa-crescente", "Gibosa Crescente"}, {"cheia", "Lua Cheia"},
                {"gibosa-minguante", "Gibosa Minguante"}, {"quarto-minguante", "Quarto Minguante"},
                {"balsamica", "Lua Balsâmica"}};
        String[] f = fases[(int) Math.floor(a / 45.0) % 8];
        return new FaseDaLua(f[0], f[1], a);
    }

    /** O pedido nao fecha; {@code campo} diz onde. */
    public static final class PedidoInvalido extends RuntimeException {
        public final String campo;

        public PedidoInvalido(String campo, String mensagem) {
            super(mensagem);
            this.campo = campo;
        }
    }
}
