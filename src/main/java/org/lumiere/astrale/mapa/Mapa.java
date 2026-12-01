package org.lumiere.astrale.mapa;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** O mapa calculado. */
public record Mapa(Pedido pedido, Momento momento, List<Posicao> posicoes, Casas casas, List<Aspecto> aspectos,
                   Distribuicao distribuicao, FaseDaLua faseDaLua, LuaDoDia luaDoDia, String versaoDasEfemerides) {

    /**
     * O instante do nascimento.
     *
     * @param deslocamento o fuso que valia naquele dia e hora (com o horario de verao, se havia)
     * @param aviso        quando a hora caiu numa mudanca de relogio
     */
    public record Momento(LocalDateTime local, ZoneOffset deslocamento, String fuso, Instant utc, double diaJuliano,
                          boolean horaConhecida, String aviso) {
    }

    /** Um corpo no mapa. {@code casa} e' nula sem a hora; {@code velocidade}, nula nos angulos. */
    public record Posicao(Corpo corpo, double longitude, double latitude, Double velocidade, Signo signo,
                          double grauNoSigno, Integer casa) {

        public boolean retrogrado() {
            return velocidade != null && velocidade < 0 && corpo != Corpo.NODO_NORTE && corpo != Corpo.NODO_SUL;
        }

        /** "15°07'" */
        public String grau() {
            return Angulos.grausEMinutos(grauNoSigno);
        }
    }

    /**
     * As casas. {@code sistema} e' o usado; difere de {@code pedido} quando o pedido nao existe
     * naquela latitude.
     */
    public record Casas(Pedido.SistemaDeCasas sistema, Pedido.SistemaDeCasas pedido, double[] cuspides,
                        double ascendente, double meioDoCeu) {

        public boolean trocou() {
            return sistema != pedido;
        }

        public Signo signoDaCasa(int casa) {
            return Signo.de(cuspides[casa - 1]);
        }

        public String grauDaCasa(int casa) {
            return Angulos.grausEMinutos(cuspides[casa - 1] % 30.0);
        }
    }

    /** {@code aplicativo}: o aspecto esta' se formando (nulo quando envolve um angulo). */
    public record Aspecto(Corpo a, Corpo b, TipoDeAspecto tipo, double orbe, Boolean aplicativo) {

        public String orbeTexto() {
            return Angulos.grausEMinutos(orbe);
        }
    }

    public record Distribuicao(Map<Signo.Elemento, Integer> elementos, Map<Signo.Modalidade, Integer> modalidades,
                               Signo.Elemento elementoDominante, Signo.Modalidade modalidadeDominante) {

        public int total() {
            return elementos.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    public record FaseDaLua(String chave, String nome, double angulo) {
    }

    /** Sem a hora, onde a Lua estava do comeco ao fim do dia. */
    public record LuaDoDia(double de, double ate) {

        public Signo signoDoComeco() {
            return Signo.de(de);
        }

        public Signo signoDoFim() {
            return Signo.de(ate);
        }

        public boolean mudouDeSigno() {
            return signoDoComeco() != signoDoFim();
        }
    }

    public Optional<Posicao> posicao(Corpo c) {
        return posicoes.stream().filter(p -> p.corpo() == c).findFirst();
    }
}
