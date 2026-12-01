package org.lumiere.astrale.mapa;

/** Os doze signos, na ordem do zodiaco, cada um com 30 graus a partir de 0 de Aries. */
public enum Signo {
    ARIES("aries", "Áries", 0x2648, Elemento.FOGO, Modalidade.CARDINAL),
    TOURO("touro", "Touro", 0x2649, Elemento.TERRA, Modalidade.FIXO),
    GEMEOS("gemeos", "Gêmeos", 0x264A, Elemento.AR, Modalidade.MUTAVEL),
    CANCER("cancer", "Câncer", 0x264B, Elemento.AGUA, Modalidade.CARDINAL),
    LEAO("leao", "Leão", 0x264C, Elemento.FOGO, Modalidade.FIXO),
    VIRGEM("virgem", "Virgem", 0x264D, Elemento.TERRA, Modalidade.MUTAVEL),
    LIBRA("libra", "Libra", 0x264E, Elemento.AR, Modalidade.CARDINAL),
    ESCORPIAO("escorpiao", "Escorpião", 0x264F, Elemento.AGUA, Modalidade.FIXO),
    SAGITARIO("sagitario", "Sagitário", 0x2650, Elemento.FOGO, Modalidade.MUTAVEL),
    CAPRICORNIO("capricornio", "Capricórnio", 0x2651, Elemento.TERRA, Modalidade.CARDINAL),
    AQUARIO("aquario", "Aquário", 0x2652, Elemento.AR, Modalidade.FIXO),
    PEIXES("peixes", "Peixes", 0x2653, Elemento.AGUA, Modalidade.MUTAVEL);

    public enum Elemento {
        FOGO("fogo", "Fogo"), TERRA("terra", "Terra"), AR("ar", "Ar"), AGUA("agua", "Água");

        public final String chave, nome;

        Elemento(String chave, String nome) {
            this.chave = chave;
            this.nome = nome;
        }
    }

    public enum Modalidade {
        CARDINAL("cardinal", "Cardinal"), FIXO("fixo", "Fixo"), MUTAVEL("mutavel", "Mutável");

        public final String chave, nome;

        Modalidade(String chave, String nome) {
            this.chave = chave;
            this.nome = nome;
        }
    }

    public final String chave, nome;
    public final int glifo;
    public final Elemento elemento;
    public final Modalidade modalidade;

    Signo(String chave, String nome, int glifo, Elemento elemento, Modalidade modalidade) {
        this.chave = chave;
        this.nome = nome;
        this.glifo = glifo;
        this.elemento = elemento;
        this.modalidade = modalidade;
    }

    /** O identificador do simbolo no SVG (veja Glifos). */
    public String glifoId() {
        return "g" + Integer.toHexString(glifo);
    }

    public static Signo de(double longitude) {
        return values()[(int) Math.floor(Angulos.normal(longitude) / 30.0) % 12];
    }
}
