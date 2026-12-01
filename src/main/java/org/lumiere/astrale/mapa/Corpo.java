package org.lumiere.astrale.mapa;

import org.lumiere.astrale.efemerides.SwissEphemeris;

/**
 * O que entra no mapa: os planetas e os pontos. {@code swe} e' o numero do corpo na Swiss
 * Ephemeris; os que a biblioteca nao calcula direto (o Nodo Sul, o Ascendente e o Meio do Ceu)
 * saem de outros.
 */
public enum Corpo {
    SOL("sol", "Sol", 0x2609, SwissEphemeris.SOL, Tipo.LUMINAR),
    LUA("lua", "Lua", 0x263D, SwissEphemeris.LUA, Tipo.LUMINAR),
    MERCURIO("mercurio", "Mercúrio", 0x263F, SwissEphemeris.MERCURIO, Tipo.PLANETA),
    VENUS("venus", "Vênus", 0x2640, SwissEphemeris.VENUS, Tipo.PLANETA),
    MARTE("marte", "Marte", 0x2642, SwissEphemeris.MARTE, Tipo.PLANETA),
    JUPITER("jupiter", "Júpiter", 0x2643, SwissEphemeris.JUPITER, Tipo.PLANETA),
    SATURNO("saturno", "Saturno", 0x2644, SwissEphemeris.SATURNO, Tipo.PLANETA),
    URANO("urano", "Urano", 0x2645, SwissEphemeris.URANO, Tipo.PLANETA),
    NETUNO("netuno", "Netuno", 0x2646, SwissEphemeris.NETUNO, Tipo.PLANETA),
    PLUTAO("plutao", "Plutão", 0x2647, SwissEphemeris.PLUTAO, Tipo.PLANETA),
    NODO_NORTE("nodo-norte", "Nodo Norte", 0x260A, SwissEphemeris.NODO_VERDADEIRO, Tipo.PONTO),
    NODO_SUL("nodo-sul", "Nodo Sul", 0x260B, -1, Tipo.PONTO),
    LILITH("lilith", "Lilith", 0x26B8, SwissEphemeris.LILITH_MEDIA, Tipo.PONTO),
    QUIRON("quiron", "Quíron", 0x26B7, SwissEphemeris.QUIRON, Tipo.PONTO),
    ASCENDENTE("ascendente", "Ascendente", 0, -1, Tipo.ANGULO),
    MEIO_DO_CEU("meio-do-ceu", "Meio do Céu", 0, -1, Tipo.ANGULO);

    public enum Tipo {
        LUMINAR, PLANETA, PONTO, ANGULO
    }

    public final String chave, nome;
    public final int glifo, swe;
    public final Tipo tipo;

    Corpo(String chave, String nome, int glifo, int swe, Tipo tipo) {
        this.chave = chave;
        this.nome = nome;
        this.glifo = glifo;
        this.swe = swe;
        this.tipo = tipo;
    }

    /** O identificador do simbolo no SVG (veja Glifos). */
    public String glifoId() {
        return "g" + Integer.toHexString(glifo);
    }

    /** A sigla que aparece na roda no lugar do glifo (os angulos). */
    public String sigla() {
        return switch (this) {
            case ASCENDENTE -> "ASC";
            case MEIO_DO_CEU -> "MC";
            default -> "";
        };
    }

    /** Os dez planetas classicos e modernos, que contam para elementos e modalidades. */
    public boolean contaNaDistribuicao() {
        return tipo == Tipo.LUMINAR || tipo == Tipo.PLANETA;
    }
}
