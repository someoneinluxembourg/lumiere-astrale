package org.lumiere.astrale.mapa;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.lumiere.astrale.efemerides.SwissEphemeris;
import org.lumiere.astrale.mapa.Mapa.Posicao;
import org.springframework.stereotype.Component;

/**
 * Os transitos: o ceu de um momento sobre o mapa natal. Os aspectos dos corpos do momento aos pontos do
 * mapa, com orbe curta, e as datas exatas dos transitos dos planetas lentos num periodo.
 */
@Component
public class Transitos {

    /** Os aspectos que contam nos transitos (os maiores). */
    public static final List<TipoDeAspecto> ASPECTOS = List.of(TipoDeAspecto.CONJUNCAO, TipoDeAspecto.SEXTIL,
            TipoDeAspecto.QUADRATURA, TipoDeAspecto.TRIGONO, TipoDeAspecto.OPOSICAO);

    /** Os corpos que transitam. */
    static final List<Corpo> TRANSITAM = List.of(Corpo.SOL, Corpo.LUA, Corpo.MERCURIO, Corpo.VENUS, Corpo.MARTE,
            Corpo.JUPITER, Corpo.SATURNO, Corpo.URANO, Corpo.NETUNO, Corpo.PLUTAO, Corpo.NODO_NORTE, Corpo.QUIRON);

    /** Os lentos, que marcam o periodo. */
    static final List<Corpo> LENTOS = List.of(Corpo.JUPITER, Corpo.SATURNO, Corpo.URANO, Corpo.NETUNO, Corpo.PLUTAO);

    /** Orbe do transito: 1 grau para a Lua (anda rapido), 2 para os outros. */
    static double orbe(Corpo transito) {
        return transito == Corpo.LUA ? 1 : 2;
    }

    /** {@code a}: o corpo do momento; {@code b}: o ponto do mapa natal. */
    public record Transito(Posicao transito, Corpo natal, TipoDeAspecto tipo, double orbe, boolean aplicativo) {

        public String orbeTexto() {
            return Angulos.grausEMinutos(orbe);
        }
    }

    /** A data em que o transito fica exato. {@code retrogrado}: o planeta lento estava retrogrado. */
    public record Evento(LocalDate data, Corpo transito, TipoDeAspecto tipo, Corpo natal, boolean retrogrado) {
    }

    public record Resultado(Mapa natal, Instant momento, List<Posicao> posicoes, List<Transito> aspectos, LocalDate de,
                            LocalDate ate, List<Evento> periodo) {
    }

    private final SwissEphemeris swe;

    public Transitos(SwissEphemeris swe) {
        this.swe = swe;
    }

    public Resultado calcular(Mapa natal, Instant momento, LocalDate de, LocalDate ate) {
        if (ate.isBefore(de)) {
            throw new Calculador.PedidoInvalido("ate", "O fim do período vem antes do começo.");
        }
        if (de.plusMonths(24).isBefore(ate)) {
            throw new Calculador.PedidoInvalido("ate", "O período vai até 24 meses.");
        }
        boolean sideral = natal.pedido().zodiaco() == Pedido.Zodiaco.SIDERAL;
        double jd = diaJuliano(momento);
        List<Posicao> posicoes = new ArrayList<>();
        for (Corpo c : TRANSITAM) {
            SwissEphemeris.Posicao s;
            try {
                s = swe.corpo(jd, c.swe, sideral);
            } catch (SwissEphemeris.ErroDeCalculo e) {
                if (c == Corpo.QUIRON) {
                    continue;
                }
                throw e;
            }
            double l = Angulos.normal(s.longitude());
            Integer casa = natal.casas() == null ? null : Calculador.casaDe(l, natal.casas().cuspides());
            posicoes.add(new Posicao(c, l, s.latitude(), s.velocidade(), Signo.de(l), l % 30.0, casa));
        }
        List<Posicao> alvos = alvos(natal);
        List<Transito> aspectos = new ArrayList<>();
        for (Posicao t : posicoes) {
            for (Posicao n : alvos) {
                double d = Angulos.distancia(t.longitude(), n.longitude());
                for (TipoDeAspecto tipo : ASPECTOS) {
                    double orbe = Math.abs(d - tipo.angulo);
                    if (orbe <= orbe(t.corpo())) {
                        double depois = Angulos.distancia(t.longitude() + t.velocidade() * 0.01, n.longitude());
                        aspectos.add(new Transito(t, n.corpo(), tipo, orbe, Math.abs(depois - tipo.angulo) < orbe));
                        break;
                    }
                }
            }
        }
        aspectos.sort(Comparator.comparingDouble(Transito::orbe));
        return new Resultado(natal, momento, posicoes, aspectos, de, ate, periodo(alvos, de, ate, sideral));
    }

    /** Os pontos do mapa natal que recebem transito (sem o Nodo Sul, que e' o Norte do outro lado). */
    static List<Posicao> alvos(Mapa natal) {
        return natal.posicoes().stream().filter(x -> x.corpo() != Corpo.NODO_SUL).toList();
    }

    /**
     * As datas exatas dos lentos aos pontos natais: um passo por dia, e a passagem pelo exato se acha onde
     * a diferenca troca de sinal (o retorno do retrogrado da' mais de uma).
     */
    List<Evento> periodo(List<Posicao> alvos, LocalDate de, LocalDate ate, boolean sideral) {
        int dias = (int) (ate.toEpochDay() - de.toEpochDay()) + 1;
        double jd0 = swe.diaJuliano(de.getYear(), de.getMonthValue(), de.getDayOfMonth(), 12);
        List<Evento> r = new ArrayList<>();
        for (Corpo c : LENTOS) {
            double[] lon = new double[dias + 1];
            double[] vel = new double[dias + 1];
            for (int i = 0; i <= dias; i++) {
                SwissEphemeris.Posicao s = swe.corpo(jd0 + i, c.swe, sideral);
                lon[i] = s.longitude();
                vel[i] = s.velocidade();
            }
            for (Posicao n : alvos) {
                for (TipoDeAspecto tipo : ASPECTOS) {
                    double[] angulos = tipo.angulo == 0 || tipo.angulo == 180 ? new double[] {tipo.angulo}
                            : new double[] {tipo.angulo, -tipo.angulo};
                    for (double alvo : angulos) {
                        for (int i = 0; i < dias; i++) {
                            double f0 = Angulos.assinado(lon[i] - n.longitude() - alvo);
                            double f1 = Angulos.assinado(lon[i + 1] - n.longitude() - alvo);
                            if (Math.abs(f0) < 5 && Math.abs(f1) < 5 && (f0 == 0 || f0 * f1 < 0)) {
                                double frac = f0 == 0 ? 0 : f0 / (f0 - f1);
                                int dia = (int) Math.round(i + frac);
                                LocalDate data = de.plusDays(Math.min(dia, dias - 1));
                                r.add(new Evento(data, c, tipo, n.corpo(), vel[i] < 0));
                            }
                        }
                    }
                }
            }
        }
        r.sort(Comparator.comparing(Evento::data).thenComparing(e -> e.transito().ordinal()));
        return r;
    }

    double diaJuliano(Instant momento) {
        ZonedDateTime u = momento.atZone(ZoneOffset.UTC);
        double hora = u.getHour() + u.getMinute() / 60.0 + u.getSecond() / 3600.0;
        return swe.diaJuliano(u.getYear(), u.getMonthValue(), u.getDayOfMonth(), hora);
    }
}
