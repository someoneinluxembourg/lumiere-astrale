package org.lumiere.astrale.web;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.lumiere.astrale.mapa.Calculador;
import org.lumiere.astrale.mapa.Mapa;

/** O cabecalho do mapa em portugues: "14 de março de 1987, 14:30, Recife...". */
public record Apresentacao(String titulo, String data, String hora, String local, String conversao, String aviso) {

    private static final Locale PT = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PT);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    public static Apresentacao de(Mapa m) {
        Mapa.Momento mo = m.momento();
        String titulo = m.pedido().nome() != null ? m.pedido().nome() : "O seu mapa";
        String hora = mo.horaConhecida() ? HORA.format(mo.local()) : null;
        String conversao = null;
        if (mo.horaConhecida()) {
            conversao = hora + " em " + mo.fuso() + " (UTC" + Calculador.utc(mo.deslocamento()) + ") = "
                        + HORA.format(mo.utc().atOffset(java.time.ZoneOffset.UTC)) + " UTC";
        }
        return new Apresentacao(titulo, DATA.format(mo.local()), hora, m.pedido().local().nome(), conversao, mo.aviso());
    }
}
