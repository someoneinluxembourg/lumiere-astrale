package org.lumiere.astrale.mapa;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.lumiere.astrale.efemerides.SwissEphemeris;
import org.springframework.stereotype.Component;

/**
 * A revolucao solar: o mapa do instante em que o Sol volta ao grau exato do nascimento, num ano dado e
 * num lugar dado (o do nascimento, se nao vier outro).
 */
@Component
public class Revolucao {

    public record Resultado(Mapa natal, int ano, Instant instante, Mapa mapa) {
    }

    private final SwissEphemeris swe;
    private final Calculador calculador;

    public Revolucao(SwissEphemeris swe, Calculador calculador) {
        this.swe = swe;
        this.calculador = calculador;
    }

    /** {@code local}: onde a pessoa passa o aniversario; nulo, o do nascimento. */
    public Resultado calcular(Mapa natal, int ano, Pedido.Local local) {
        if (!natal.momento().horaConhecida()) {
            throw new Calculador.PedidoInvalido("hora", "A revolução solar precisa da hora de nascimento.");
        }
        if (ano < Pedido.PRIMEIRO_ANO || ano > Pedido.ULTIMO_ANO) {
            throw new Calculador.PedidoInvalido("ano", "Os mapas vão de " + Pedido.PRIMEIRO_ANO + " a " + Pedido.ULTIMO_ANO + ".");
        }
        boolean sideral = natal.pedido().zodiaco() == Pedido.Zodiaco.SIDERAL;
        double sol = natal.posicao(Corpo.SOL).orElseThrow().longitude();
        ZonedDateTime nasc = natal.momento().utc().atZone(ZoneOffset.UTC);
        int dia = Math.min(nasc.getDayOfMonth(), nasc.toLocalDate().withYear(ano).lengthOfMonth());
        double jd = swe.diaJuliano(ano, nasc.getMonthValue(), dia, nasc.getHour() + nasc.getMinute() / 60.0);
        // Newton: o Sol anda perto de 1 grau por dia
        for (int i = 0; i < 30; i++) {
            SwissEphemeris.Posicao s = swe.corpo(jd, Corpo.SOL.swe, sideral);
            double falta = Angulos.assinado(sol - s.longitude());
            if (Math.abs(falta) < 1e-7) {
                break;
            }
            jd += falta / s.velocidade();
        }
        Instant instante = instanteDe(jd);
        Pedido.Local onde = local != null ? local : natal.pedido().local();
        LocalDateTime hora = LocalDateTime.ofInstant(instante, onde.fuso());
        Pedido p = new Pedido(natal.pedido().nome(), hora.toLocalDate(), hora.toLocalTime(), onde, natal.pedido().casas(),
                natal.pedido().zodiaco(), null);
        return new Resultado(natal, ano, instante, calculador.calcular(p));
    }

    /** O dia juliano (tempo universal) de volta ao instante. */
    static Instant instanteDe(double jd) {
        double segundos = (jd - 2440587.5) * 86400.0;
        return Instant.ofEpochMilli(Math.round(segundos * 1000));
    }
}
