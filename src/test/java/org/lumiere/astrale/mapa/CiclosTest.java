package org.lumiere.astrale.mapa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.lumiere.astrale.efemerides.SwissEphemeris;

/** Os transitos, a revolucao solar e a sinastria. */
class CiclosTest {

    static SwissEphemeris swe;
    static Calculador calc;
    static Mapa recife;

    @BeforeAll
    static void preparar() {
        Path lib = Path.of(System.getProperty("astrale.swisseph.biblioteca", "/opt/lumiere-astrale/.local/swisseph/libswe.so"));
        Path ephe = Path.of(System.getProperty("astrale.swisseph.efemerides", "/opt/lumiere-astrale/.local/swisseph/ephe"));
        assumeTrue(Files.exists(lib), "sem a libswe.so em " + lib);
        swe = new SwissEphemeris(lib, ephe);
        calc = new Calculador(swe);
        recife = calc.calcular(new Pedido("Ana", LocalDate.of(1987, 3, 14), LocalTime.of(14, 30),
                new Pedido.Local("Recife", -8.05389, -34.88111, ZoneId.of("America/Recife")), Pedido.SistemaDeCasas.REGIOMONTANUS,
                Pedido.Zodiaco.TROPICAL, null));
    }

    @Test
    void aRevolucaoTemOSolNoGrauDoNascimento() {
        Revolucao.Resultado r = new Revolucao(swe, calc).calcular(recife, 2026, null);
        double natal = recife.posicao(Corpo.SOL).orElseThrow().longitude();
        double ano = r.mapa().posicao(Corpo.SOL).orElseThrow().longitude();
        assertEquals(0, Angulos.distancia(natal, ano), 2e-4, "o Sol volta ao mesmo grau (ao segundo de arco)");
        assertEquals(2026, r.mapa().pedido().data().getYear());
        assertTrue(Math.abs(r.mapa().pedido().data().getDayOfYear() - LocalDate.of(2026, 3, 14).getDayOfYear()) <= 1,
                "perto do aniversario");
        assertTrue(r.mapa().casas() != null, "com casas, no lugar do nascimento");
    }

    @Test
    void aRevolucaoMudaDeCasasComOLugar() {
        Revolucao rev = new Revolucao(swe, calc);
        Revolucao.Resultado aqui = rev.calcular(recife, 2026, null);
        Revolucao.Resultado la = rev.calcular(recife, 2026, new Pedido.Local("Bruxelas", 50.85, 4.35, ZoneId.of("Europe/Brussels")));
        assertEquals(aqui.instante(), la.instante(), "o instante e' o mesmo");
        assertTrue(Angulos.distancia(aqui.mapa().casas().ascendente(), la.mapa().casas().ascendente()) > 10, "o Ascendente muda");
    }

    @Test
    void semHoraNaoHaRevolucao() {
        Mapa sem = calc.calcular(new Pedido(null, LocalDate.of(1987, 3, 14), null,
                new Pedido.Local("Recife", -8.05389, -34.88111, ZoneId.of("America/Recife")), null, null, null));
        assertThrows(Calculador.PedidoInvalido.class, () -> new Revolucao(swe, calc).calcular(sem, 2026, null));
    }

    @Test
    void oRetornoDeSaturnoApareceNoPeriodo() {
        Transitos t = new Transitos(swe);
        Transitos.Resultado r = t.calcular(recife, Instant.parse("2016-06-01T12:00:00Z"), LocalDate.of(2016, 1, 1),
                LocalDate.of(2017, 12, 31));
        List<Transitos.Evento> retorno = r.periodo().stream()
                .filter(e -> e.transito() == Corpo.SATURNO && e.natal() == Corpo.SATURNO && e.tipo() == TipoDeAspecto.CONJUNCAO)
                .toList();
        assertFalse(retorno.isEmpty(), "Saturno volta a Saturno entre 2016 e 2017");
        for (Transitos.Evento e : retorno) {
            double jd = swe.diaJuliano(e.data().getYear(), e.data().getMonthValue(), e.data().getDayOfMonth(), 12);
            double sat = swe.corpo(jd, Corpo.SATURNO.swe, false).longitude();
            assertTrue(Angulos.distancia(sat, recife.posicao(Corpo.SATURNO).orElseThrow().longitude()) < 0.2,
                    "na data, Saturno esta' no grau natal");
        }
    }

    @Test
    void osTransitosDoMomentoTemOrbeCurta() {
        Transitos.Resultado r = new Transitos(swe).calcular(recife, Instant.parse("2026-12-02T12:00:00Z"), LocalDate.of(2026, 12, 2),
                LocalDate.of(2027, 12, 1));
        assertTrue(r.posicoes().size() >= 11);
        assertTrue(r.aspectos().stream().allMatch(a -> a.orbe() <= (a.transito().corpo() == Corpo.LUA ? 1 : 2)));
        assertTrue(r.posicoes().stream().allMatch(p -> p.casa() != null), "cada corpo na casa natal");
        assertThrows(Calculador.PedidoInvalido.class,
                () -> new Transitos(swe).calcular(recife, Instant.now(), LocalDate.of(2026, 1, 1), LocalDate.of(2028, 6, 1)));
    }

    @Test
    void aSinastriaCruzaOsDoisMapas() {
        Mapa outro = calc.calcular(new Pedido("Bia", LocalDate.of(1990, 5, 1), LocalTime.of(8, 0),
                new Pedido.Local("Recife", -8.05389, -34.88111, ZoneId.of("America/Recife")), Pedido.SistemaDeCasas.REGIOMONTANUS,
                Pedido.Zodiaco.TROPICAL, null));
        Sinastria.Resultado s = Sinastria.de(recife, outro);
        assertFalse(s.aspectos().isEmpty());
        assertEquals(13, s.deANasCasasDeB().size(), "os corpos (sem os angulos e sem o Nodo Sul) nas casas do outro");
        Sinastria.Resultado inverso = Sinastria.de(outro, recife);
        assertEquals(s.aspectos().size(), inverso.aspectos().size(), "a mesma quantidade de aspectos dos dois lados");
    }
}
