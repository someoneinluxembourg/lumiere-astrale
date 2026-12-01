package org.lumiere.astrale.mapa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.lumiere.astrale.efemerides.SwissEphemeris;

/**
 * Os valores de referencia sao os do swetest (o programa de teste da propria Swiss Ephemeris),
 * para 1/1/2000 12:00 UT em Sao Paulo (-23.55, -46.63), Placidus:
 * {@code swetest -b1.1.2000 -ut12:00 -p0123456789mAtD -house-46.63,-23.55,P}.
 */
class CalculadorTest {

    static Calculador calc;

    @BeforeAll
    static void preparar() {
        Path lib = Path.of(System.getProperty("astrale.swisseph.biblioteca", "/opt/lumiere-astrale/.local/swisseph/libswe.so"));
        Path ephe = Path.of(System.getProperty("astrale.swisseph.efemerides", "/opt/lumiere-astrale/.local/swisseph/ephe"));
        assumeTrue(Files.exists(lib), "sem a libswe.so em " + lib);
        calc = new Calculador(new SwissEphemeris(lib, ephe));
    }

    static Pedido j2000(LocalTime hora) {
        return new Pedido(null, LocalDate.of(2000, 1, 1), hora,
                new Pedido.Local("São Paulo", -23.55, -46.63, ZoneId.of("UTC")), Pedido.SistemaDeCasas.PLACIDUS,
                Pedido.Zodiaco.TROPICAL, ZoneOffset.UTC);
    }

    static double lon(Mapa m, Corpo c) {
        return m.posicao(c).orElseThrow(() -> new AssertionError("sem " + c)).longitude();
    }

    @Test
    void osCorposBatemComOSwetest() {
        Mapa m = calc.calcular(j2000(LocalTime.NOON));
        assertEquals(280.3689185, lon(m, Corpo.SOL), 1e-6);
        assertEquals(223.3237514, lon(m, Corpo.LUA), 1e-6);
        assertEquals(271.8892769, lon(m, Corpo.MERCURIO), 1e-6);
        assertEquals(327.9633025, lon(m, Corpo.MARTE), 1e-6);
        assertEquals(251.4547793, lon(m, Corpo.PLUTAO), 1e-6);
        assertEquals(123.9540228, lon(m, Corpo.NODO_NORTE), 1e-6);
        assertEquals(303.9540228, lon(m, Corpo.NODO_SUL), 1e-6);
        assertEquals(263.4643327, lon(m, Corpo.LILITH), 1e-6);
        assertEquals(251.6176270, lon(m, Corpo.QUIRON), 1e-6);
    }

    @Test
    void asCasasBatemComOSwetest() {
        Mapa m = calc.calcular(j2000(LocalTime.NOON));
        assertEquals(327.1471630, m.casas().ascendente(), 1e-6);
        assertEquals(236.1447873, m.casas().meioDoCeu(), 1e-6);
        assertEquals(354.0270923, m.casas().cuspides()[1], 1e-6);
        assertEquals(87.6637671, m.casas().cuspides()[4], 1e-6);
        assertEquals(Signo.AQUARIO, m.posicao(Corpo.ASCENDENTE).orElseThrow().signo());
        assertEquals(11, m.posicao(Corpo.SOL).orElseThrow().casa());
    }

    /** A biblioteca guarda o caminho das efemerides por thread; numa thread nova, o Quiron sumia. */
    @Test
    void calculaIgualEmOutraThread() throws Exception {
        AtomicReference<Mapa> r = new AtomicReference<>();
        Thread t = new Thread(() -> r.set(calc.calcular(j2000(LocalTime.NOON))));
        t.start();
        t.join();
        assertEquals(251.6176270, lon(r.get(), Corpo.QUIRON), 1e-6);
        assertEquals(223.3237514, lon(r.get(), Corpo.LUA), 1e-6);
    }

    @Test
    void oHorarioDeVeraoDaqueleDia() {
        // Sao Paulo, janeiro de 2000: horario de verao (UTC-2)
        Pedido p = new Pedido(null, LocalDate.of(2000, 1, 1), LocalTime.of(10, 0),
                new Pedido.Local("São Paulo", -23.55, -46.63, ZoneId.of("America/Sao_Paulo")), null, null, null);
        Mapa m = calc.calcular(p);
        assertEquals(ZoneOffset.ofHours(-2), m.momento().deslocamento());
        assertEquals("2000-01-01T12:00:00Z", m.momento().utc().toString());
        assertEquals(280.3689185, lon(m, Corpo.SOL), 1e-6);
        assertNull(m.momento().aviso());
    }

    @Test
    void aHoraQueNaoExistiuNoRelogio() {
        // 3/10/1999: o relogio de Sao Paulo pulou de 00:00 para 01:00
        Pedido p = new Pedido(null, LocalDate.of(1999, 10, 3), LocalTime.of(0, 30),
                new Pedido.Local("São Paulo", -23.55, -46.63, ZoneId.of("America/Sao_Paulo")), null, null, null);
        Mapa m = calc.calcular(p);
        assertNotNull(m.momento().aviso());
        assertEquals(ZoneOffset.ofHours(-3), m.momento().deslocamento());
    }

    @Test
    void semAHoraNaoHaCasas() {
        Mapa m = calc.calcular(j2000(null));
        assertNull(m.casas());
        assertTrue(m.posicao(Corpo.ASCENDENTE).isEmpty());
        assertNotNull(m.luaDoDia());
        assertTrue(m.posicoes().stream().allMatch(p -> p.casa() == null));
    }

    @Test
    void placidusAlemDoCirculoPolarViraPorfirio() {
        Pedido p = new Pedido(null, LocalDate.of(2000, 1, 1), LocalTime.NOON,
                new Pedido.Local("Longyearbyen", 78.22, 15.65, ZoneId.of("UTC")), Pedido.SistemaDeCasas.PLACIDUS, null,
                ZoneOffset.UTC);
        Mapa m = calc.calcular(p);
        assertTrue(m.casas().trocou());
        assertEquals(Pedido.SistemaDeCasas.PORFIRIO, m.casas().sistema());
    }

    @Test
    void oZodiacoSideralFicaCercaDe24GrausAtras() {
        Pedido p = new Pedido(null, LocalDate.of(2000, 1, 1), LocalTime.NOON,
                new Pedido.Local("São Paulo", -23.55, -46.63, ZoneId.of("UTC")), null, Pedido.Zodiaco.SIDERAL,
                ZoneOffset.UTC);
        double dif = Angulos.arco(lon(calc.calcular(p), Corpo.SOL), 280.3689185);
        assertEquals(23.86, dif, 0.05);
    }

    @Test
    void foraDosAnosDosArquivosRecusa() {
        Pedido p = new Pedido(null, LocalDate.of(1700, 1, 1), LocalTime.NOON,
                new Pedido.Local("x", 0, 0, ZoneId.of("UTC")), null, null, ZoneOffset.UTC);
        Calculador.PedidoInvalido e = org.junit.jupiter.api.Assertions.assertThrows(Calculador.PedidoInvalido.class,
                () -> calc.calcular(p));
        assertEquals("data", e.campo);
    }

    @Test
    void aCasaDeUmPontoQuandoACuspideCruzaOZero() {
        double[] c = {350, 20, 50, 80, 110, 140, 170, 200, 230, 260, 290, 320};
        assertEquals(1, Calculador.casaDe(355, c));
        assertEquals(1, Calculador.casaDe(5, c));
        assertEquals(12, Calculador.casaDe(349, c));
        assertEquals(2, Calculador.casaDe(20, c));
    }

    @Test
    void osAspectosSaemPelaOrbe() {
        Mapa m = calc.calcular(j2000(LocalTime.NOON));
        // Sol (280.37) e Mercurio (271.89): conjuncao com 8°29', dentro da orbe de 10 (8 + 2 do Sol)
        assertTrue(m.aspectos().stream().anyMatch(a -> a.a() == Corpo.SOL && a.b() == Corpo.MERCURIO
                                                       && a.tipo() == TipoDeAspecto.CONJUNCAO));
        assertFalse(m.aspectos().stream().anyMatch(a -> a.a() == Corpo.ASCENDENTE && a.b() == Corpo.MEIO_DO_CEU));
    }
}
