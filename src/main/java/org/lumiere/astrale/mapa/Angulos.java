package org.lumiere.astrale.mapa;

/** Contas com graus. */
public final class Angulos {

    private Angulos() {
    }

    /** O angulo levado para [0, 360). */
    public static double normal(double graus) {
        double g = graus % 360.0;
        return g < 0 ? g + 360.0 : g;
    }

    /** A menor distancia entre dois pontos do circulo, em [0, 180]. */
    public static double distancia(double a, double b) {
        double d = Math.abs(normal(a) - normal(b));
        return d > 180 ? 360 - d : d;
    }

    /** O arco andando de {@code de} ate' {@code ate} no sentido do zodiaco, em [0, 360). */
    public static double arco(double de, double ate) {
        return normal(ate - de);
    }

    /** O angulo levado para (-180, 180]: quanto falta ou passou. */
    public static double assinado(double graus) {
        double g = normal(graus);
        return g > 180 ? g - 360 : g;
    }

    /** "15°07'" a partir dos graus dentro do signo. */
    public static String grausEMinutos(double graus) {
        int totalMin = (int) Math.floor(graus * 60.0 + 1e-9);
        return String.format("%d°%02d'", totalMin / 60, totalMin % 60);
    }
}
