package org.lumiere.astrale.mapa;

/**
 * Os aspectos e as orbes. A orbe cresce 2 graus quando o Sol ou a Lua estao no aspecto, e cai
 * pela metade para os pontos (nodos, Lilith, Quiron) e os angulos.
 */
public enum TipoDeAspecto {
    CONJUNCAO("conjuncao", "Conjunção", 0, 8, 0x260C, Natureza.NEUTRO),
    SEXTIL("sextil", "Sextil", 60, 5, 0x26B9, Natureza.HARMONICO),
    QUADRATURA("quadratura", "Quadratura", 90, 7, 0x25A1, Natureza.TENSO),
    TRIGONO("trigono", "Trígono", 120, 7, 0x25B3, Natureza.HARMONICO),
    QUINCUNCE("quincunce", "Quincunce", 150, 2.5, 0x26BB, Natureza.AJUSTE),
    OPOSICAO("oposicao", "Oposição", 180, 8, 0x260D, Natureza.TENSO);

    public enum Natureza {
        NEUTRO, HARMONICO, TENSO, AJUSTE
    }

    public final String chave, nome;
    public final double angulo, orbe;
    public final int glifo;
    public final Natureza natureza;

    TipoDeAspecto(String chave, String nome, double angulo, double orbe, int glifo, Natureza natureza) {
        this.chave = chave;
        this.nome = nome;
        this.angulo = angulo;
        this.orbe = orbe;
        this.glifo = glifo;
        this.natureza = natureza;
    }

    /** O identificador do simbolo no SVG (veja Glifos). */
    public String glifoId() {
        return "g" + Integer.toHexString(glifo);
    }

    public double orbePara(Corpo a, Corpo b) {
        double o = orbe;
        if (a.tipo == Corpo.Tipo.LUMINAR || b.tipo == Corpo.Tipo.LUMINAR) {
            o += 2;
        }
        if (a.tipo == Corpo.Tipo.PONTO || b.tipo == Corpo.Tipo.PONTO || a.tipo == Corpo.Tipo.ANGULO
                || b.tipo == Corpo.Tipo.ANGULO) {
            o /= 2;
        }
        return o;
    }
}
