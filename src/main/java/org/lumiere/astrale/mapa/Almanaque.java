package org.lumiere.astrale.mapa;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import org.lumiere.astrale.efemerides.SwissEphemeris;
import org.springframework.stereotype.Component;

/**
 * O ceu de um dia num lugar: o nascer e o por do Sol, as horas planetarias, a Lua (fase, signo, mudancas
 * de signo e Lua fora de curso), as fases da Lua no mes e onde estao os planetas.
 */
@Component
public class Almanaque {

    /** A ordem caldeia, de onde saem as horas planetarias. */
    static final List<Corpo> CALDEIA = List.of(Corpo.SATURNO, Corpo.JUPITER, Corpo.MARTE, Corpo.SOL, Corpo.VENUS, Corpo.MERCURIO, Corpo.LUA);

    /** Os aspectos da Lua que contam para a Lua fora de curso, aos planetas tradicionais e aos modernos. */
    static final List<Corpo> ASPECTADOS = List.of(Corpo.SOL, Corpo.MERCURIO, Corpo.VENUS, Corpo.MARTE, Corpo.JUPITER, Corpo.SATURNO,
            Corpo.URANO, Corpo.NETUNO, Corpo.PLUTAO);

    public record Hora(Corpo regente, Instant inicio, Instant fim, boolean diurna) {
    }

    public record Mudanca(Instant quando, Signo de, Signo para) {
    }

    /** {@code ultimoAspecto}: o aspecto exato que abre o periodo (nulo quando a Lua entra no signo ja' sem aspecto). */
    public record ForaDeCurso(Instant inicio, Instant fim, String ultimoAspecto) {
    }

    public record Fase(String chave, String nome, Instant quando) {
    }

    public record Planeta(Corpo corpo, Signo signo, double grau, boolean retrogrado) {
    }

    public record Resultado(LocalDate dia, Pedido.Local local, Instant nascer, Instant por, Instant proximoNascer, Corpo regenteDoDia,
                            List<Hora> horas, Mapa.FaseDaLua faseDaLua, double iluminacao, Signo luaNoComeco, List<Mudanca> mudancas,
                            List<ForaDeCurso> foraDeCurso, List<Fase> fasesDoMes, List<Planeta> planetas) {
    }

    private final SwissEphemeris swe;

    public Almanaque(SwissEphemeris swe) {
        this.swe = swe;
    }

    public Resultado calcular(LocalDate dia, Pedido.Local local, boolean sideral) {
        ZoneId fuso = local.fuso();
        double jd0 = jd(dia.atStartOfDay(fuso).toInstant()), jd1 = jd(dia.plusDays(1).atStartOfDay(fuso).toInstant());

        Double nascer = swe.nascerOuPor(jd0, SwissEphemeris.SOL, local.latitude(), local.longitude(), true);
        Double por = nascer == null ? null : swe.nascerOuPor(nascer, SwissEphemeris.SOL, local.latitude(), local.longitude(), false);
        Double proximo = por == null ? null : swe.nascerOuPor(por, SwissEphemeris.SOL, local.latitude(), local.longitude(), true);
        Corpo regente = regenteDoDia(dia.getDayOfWeek());
        List<Hora> horas = new ArrayList<>();
        if (nascer != null && por != null && proximo != null) {
            int k = CALDEIA.indexOf(regente);
            double hd = (por - nascer) / 12, hn = (proximo - por) / 12;
            for (int i = 0; i < 24; i++) {
                double ini = i < 12 ? nascer + i * hd : por + (i - 12) * hn;
                double fim = i < 12 ? ini + hd : ini + hn;
                horas.add(new Hora(CALDEIA.get((k + i) % 7), instante(ini), instante(fim), i < 12));
            }
        }

        double meioDia = jd(dia.atTime(12, 0).atZone(fuso).toInstant());
        double sol = lon(Corpo.SOL, meioDia, sideral), lua = lon(Corpo.LUA, meioDia, sideral);
        double elong = Angulos.arco(sol, lua);
        Mapa.FaseDaLua fase = Calculador.fase(List.of(posicao(Corpo.SOL, sol), posicao(Corpo.LUA, lua)));
        double iluminacao = (1 - Math.cos(Math.toRadians(elong))) / 2;

        Signo noComeco = Signo.de(lon(Corpo.LUA, jd0, sideral));
        List<Mudanca> mudancas = new ArrayList<>();
        for (double t : ingressos(jd0, jd1, sideral)) {
            double l = lon(Corpo.LUA, t + 1e-4, sideral);
            mudancas.add(new Mudanca(instante(t), Signo.de(Angulos.normal(l - 1)), Signo.de(l)));
        }

        // a Lua fora de curso que toca o dia: a de cada mudanca de signo entre o comeco do dia e dois dias depois
        List<ForaDeCurso> voc = new ArrayList<>();
        for (double t : ingressos(jd0, jd1 + 2.5, sideral)) {
            ForaDeCurso f = foraDeCurso(t, sideral);
            if (jd(f.inicio()) < jd1 && t > jd0) {
                voc.add(f);
            }
        }

        List<Fase> fases = fasesDoMes(dia, fuso, sideral);

        List<Planeta> planetas = new ArrayList<>();
        for (Corpo c : List.of(Corpo.SOL, Corpo.LUA, Corpo.MERCURIO, Corpo.VENUS, Corpo.MARTE, Corpo.JUPITER, Corpo.SATURNO, Corpo.URANO,
                Corpo.NETUNO, Corpo.PLUTAO, Corpo.NODO_NORTE)) {
            SwissEphemeris.Posicao p = swe.corpo(meioDia, c.swe, sideral);
            double l = Angulos.normal(p.longitude());
            planetas.add(new Planeta(c, Signo.de(l), l % 30, p.velocidade() < 0 && c != Corpo.NODO_NORTE));
        }

        return new Resultado(dia, local, nascer == null ? null : instante(nascer), por == null ? null : instante(por),
                proximo == null ? null : instante(proximo), regente, horas, fase, iluminacao, noComeco, mudancas, voc, fases, planetas);
    }

    static Corpo regenteDoDia(DayOfWeek d) {
        return switch (d) {
            case SUNDAY -> Corpo.SOL;
            case MONDAY -> Corpo.LUA;
            case TUESDAY -> Corpo.MARTE;
            case WEDNESDAY -> Corpo.MERCURIO;
            case THURSDAY -> Corpo.JUPITER;
            case FRIDAY -> Corpo.VENUS;
            case SATURDAY -> Corpo.SATURNO;
        };
    }

    /** Os instantes (dia juliano) em que a Lua muda de signo entre {@code de} e {@code ate}. */
    List<Double> ingressos(double de, double ate, boolean sideral) {
        List<Double> r = new ArrayList<>();
        double passo = 1 / 24.0;
        double t = de;
        int signo = (int) (lon(Corpo.LUA, t, sideral) / 30);
        while (t < ate) {
            double u = Math.min(t + passo, ate);
            int s = (int) (lon(Corpo.LUA, u, sideral) / 30);
            if (s != signo) {
                double fronteira = s * 30.0;
                r.add(bissecao(t, u, x -> Angulos.assinado(lon(Corpo.LUA, x, sideral) - fronteira)));
                signo = s;
            }
            t = u;
        }
        return r;
    }

    /** O periodo antes de uma mudanca de signo em que a Lua nao faz mais aspecto maior a nenhum planeta. */
    ForaDeCurso foraDeCurso(double ingresso, boolean sideral) {
        double inicioDoSigno = ingresso - 3.2; // a Lua leva uns 2,5 dias por signo
        int signo = (int) (lon(Corpo.LUA, ingresso - 1e-4, sideral) / 30);
        int n = (int) Math.ceil((ingresso - inicioDoSigno) * 24);
        double passo = (ingresso - inicioDoSigno) / n;
        // as posicoes de hora em hora, uma vez so'
        double[] lua = new double[n + 1];
        double[][] pl = new double[ASPECTADOS.size()][n + 1];
        for (int i = 0; i <= n; i++) {
            double t = inicioDoSigno + i * passo;
            lua[i] = lon(Corpo.LUA, t, sideral);
            for (int k = 0; k < ASPECTADOS.size(); k++) {
                pl[k][i] = lon(ASPECTADOS.get(k), t, sideral);
            }
        }
        double ultimo = -1;
        String qual = null;
        for (int k = 0; k < ASPECTADOS.size(); k++) {
            Corpo c = ASPECTADOS.get(k);
            for (TipoDeAspecto tipo : Transitos.ASPECTOS) {
                double[] alvos = tipo.angulo == 0 || tipo.angulo == 180 ? new double[] {tipo.angulo} : new double[] {tipo.angulo, -tipo.angulo};
                for (double alvo : alvos) {
                    for (int i = 0; i < n; i++) {
                        double f0 = Angulos.assinado(lua[i] - pl[k][i] - alvo), f1 = Angulos.assinado(lua[i + 1] - pl[k][i + 1] - alvo);
                        if (Math.abs(f0) < 20 && Math.abs(f1) < 20 && f0 * f1 <= 0 && f0 != f1) {
                            double x = inicioDoSigno + (i + f0 / (f0 - f1)) * passo;
                            if ((int) (lon(Corpo.LUA, x, sideral) / 30) == signo && x > ultimo) {
                                // refina o exato so' do candidato a ultimo
                                double a = inicioDoSigno + i * passo;
                                ultimo = bissecao(a, a + passo, y -> Angulos.assinado(lon(Corpo.LUA, y, sideral) - lon(c, y, sideral) - alvo));
                                qual = tipo.nome + " com " + c.nome;
                            }
                        }
                    }
                }
            }
        }
        if (ultimo < 0) {
            // sem aspecto no signo: fora de curso desde a entrada nele
            List<Double> antes = ingressos(inicioDoSigno, ingresso - 1e-3, sideral);
            ultimo = antes.isEmpty() ? inicioDoSigno : antes.getLast();
        }
        return new ForaDeCurso(instante(ultimo), instante(ingresso), qual);
    }

    /** As luas nova, crescente, cheia e minguante do mes do dia. */
    List<Fase> fasesDoMes(LocalDate dia, ZoneId fuso, boolean sideral) {
        double de = jd(dia.withDayOfMonth(1).atStartOfDay(fuso).toInstant());
        double ate = jd(dia.withDayOfMonth(1).plusMonths(1).atStartOfDay(fuso).toInstant());
        String[][] nomes = {{"nova", "Lua Nova"}, {"quarto-crescente", "Quarto Crescente"}, {"cheia", "Lua Cheia"}, {"quarto-minguante", "Quarto Minguante"}};
        List<Fase> r = new ArrayList<>();
        double passo = 0.25;
        double f0 = elongacao(de, sideral);
        for (double t = de; t < ate; t += passo) {
            double f1 = elongacao(t + passo, sideral);
            for (int k = 0; k < 4; k++) {
                double alvo = k * 90.0;
                double a = Angulos.assinado(f0 - alvo), b = Angulos.assinado(f1 - alvo);
                if (a < 0 && b >= 0) {
                    final double tt = t;
                    double x = bissecao(tt, tt + passo, y -> Angulos.assinado(elongacao(y, sideral) - alvo));
                    if (x >= de && x < ate) {
                        r.add(new Fase(nomes[k][0], nomes[k][1], instante(x)));
                    }
                }
            }
            f0 = f1;
        }
        return r;
    }

    private double elongacao(double jd, boolean sideral) {
        return Angulos.arco(lon(Corpo.SOL, jd, sideral), lon(Corpo.LUA, jd, sideral));
    }

    private double lon(Corpo c, double jd, boolean sideral) {
        return Angulos.normal(swe.corpo(jd, c.swe, sideral).longitude());
    }

    private static double bissecao(double a, double b, java.util.function.DoubleUnaryOperator f) {
        double fa = f.applyAsDouble(a);
        for (int i = 0; i < 40; i++) {
            double m = (a + b) / 2, fm = f.applyAsDouble(m);
            if (fa * fm <= 0) {
                b = m;
            } else {
                a = m;
                fa = fm;
            }
        }
        return (a + b) / 2;
    }

    private static Mapa.Posicao posicao(Corpo c, double l) {
        return new Mapa.Posicao(c, l, 0, null, Signo.de(l), l % 30, null);
    }

    double jd(Instant i) {
        ZonedDateTime u = i.atZone(ZoneOffset.UTC);
        return swe.diaJuliano(u.getYear(), u.getMonthValue(), u.getDayOfMonth(), u.getHour() + u.getMinute() / 60.0 + u.getSecond() / 3600.0);
    }

    static Instant instante(double jd) {
        return Revolucao.instanteDe(jd);
    }
}
