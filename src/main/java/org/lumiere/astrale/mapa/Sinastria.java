package org.lumiere.astrale.mapa;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.lumiere.astrale.mapa.Mapa.Posicao;

/**
 * A sinastria: dois mapas lado a lado. Os aspectos entre os corpos de um e os do outro e onde os corpos
 * de cada um caem nas casas do outro.
 */
public final class Sinastria {

    /** {@code a} e' do primeiro mapa; {@code b}, do segundo. */
    public record Cruzado(Corpo a, Corpo b, TipoDeAspecto tipo, double orbe) {

        public String orbeTexto() {
            return Angulos.grausEMinutos(orbe);
        }
    }

    /** Um corpo de um mapa na casa do outro. */
    public record NaCasa(Corpo corpo, int casa) {
    }

    public record Resultado(Mapa a, Mapa b, List<Cruzado> aspectos, List<NaCasa> deANasCasasDeB, List<NaCasa> deBNasCasasDeA) {
    }

    private Sinastria() {
    }

    public static Resultado de(Mapa a, Mapa b) {
        List<Posicao> pa = Transitos.alvos(a), pb = Transitos.alvos(b);
        List<Cruzado> r = new ArrayList<>();
        for (Posicao x : pa) {
            for (Posicao y : pb) {
                if (x.corpo().tipo == Corpo.Tipo.ANGULO && y.corpo().tipo == Corpo.Tipo.ANGULO) {
                    continue;
                }
                double d = Angulos.distancia(x.longitude(), y.longitude());
                for (TipoDeAspecto t : TipoDeAspecto.values()) {
                    double orbe = Math.abs(d - t.angulo);
                    // orbes um pouco menores que as do mapa natal: entre dois mapas, so' o que e' forte
                    if (orbe <= t.orbePara(x.corpo(), y.corpo()) * 0.6) {
                        r.add(new Cruzado(x.corpo(), y.corpo(), t, orbe));
                        break;
                    }
                }
            }
        }
        r.sort(Comparator.comparingDouble(Cruzado::orbe));
        return new Resultado(a, b, r, nasCasas(pa, b), nasCasas(pb, a));
    }

    private static List<NaCasa> nasCasas(List<Posicao> corpos, Mapa outro) {
        if (outro.casas() == null) {
            return List.of();
        }
        return corpos.stream().filter(x -> x.corpo().tipo != Corpo.Tipo.ANGULO)
                .map(x -> new NaCasa(x.corpo(), Calculador.casaDe(x.longitude(), outro.casas().cuspides()))).toList();
    }
}
