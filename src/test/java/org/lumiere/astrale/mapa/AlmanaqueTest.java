package org.lumiere.astrale.mapa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.lumiere.astrale.efemerides.SwissEphemeris;

/** O almanaque de Luxemburgo, 3 de dezembro de 2026 (uma quinta-feira). */
class AlmanaqueTest {

    static final ZoneId LUX = ZoneId.of("Europe/Luxembourg");
    static Almanaque almanaque;
    static Almanaque.Resultado r;

    @BeforeAll
    static void preparar() {
        Path lib = Path.of(System.getProperty("astrale.swisseph.biblioteca", "/opt/lumiere-astrale/.local/swisseph/libswe.so"));
        Path ephe = Path.of(System.getProperty("astrale.swisseph.efemerides", "/opt/lumiere-astrale/.local/swisseph/ephe"));
        assumeTrue(Files.exists(lib), "sem a libswe.so em " + lib);
        almanaque = new Almanaque(new SwissEphemeris(lib, ephe));
        r = almanaque.calcular(LocalDate.of(2026, 12, 3), new Pedido.Local("Luxembourg", 49.61167, 6.13, LUX), false);
    }

    @Test
    void oSolNasceEsePoe() {
        LocalTime nascer = r.nascer().atZone(LUX).toLocalTime(), por = r.por().atZone(LUX).toLocalTime();
        assertTrue(nascer.isAfter(LocalTime.of(7, 55)) && nascer.isBefore(LocalTime.of(8, 30)), "nascer " + nascer);
        assertTrue(por.isAfter(LocalTime.of(16, 20)) && por.isBefore(LocalTime.of(16, 50)), "por " + por);
    }

    @Test
    void asHorasPlanetarias() {
        assertEquals(Corpo.JUPITER, r.regenteDoDia(), "quinta-feira e' de Jupiter");
        assertEquals(24, r.horas().size());
        assertEquals(Corpo.JUPITER, r.horas().get(0).regente(), "a primeira hora do dia e' a do regente");
        assertEquals(Corpo.MARTE, r.horas().get(1).regente(), "depois, na ordem caldeia");
        assertEquals(r.nascer(), r.horas().get(0).inicio());
        assertEquals(r.por(), r.horas().get(12).inicio());
        // no inverno, as horas do dia sao curtas e as da noite, longas
        assertTrue(Duration.between(r.horas().get(0).inicio(), r.horas().get(0).fim()).toMinutes() < 45);
        assertTrue(Duration.between(r.horas().get(12).inicio(), r.horas().get(12).fim()).toMinutes() > 75);
    }

    @Test
    void asFasesDoMes() {
        Almanaque.Fase cheia = r.fasesDoMes().stream().filter(f -> f.chave().equals("cheia")).findFirst().orElseThrow();
        int dia = cheia.quando().atZone(LUX).getDayOfMonth();
        assertTrue(dia >= 23 && dia <= 25, "a Lua Cheia de dezembro de 2026, perto do dia 24: " + cheia.quando());
        assertTrue(r.fasesDoMes().size() >= 4);
    }

    @Test
    void aLuaForaDeCurso() {
        assertNotNull(r.luaNoComeco());
        // cada periodo fora de curso termina numa mudanca de signo, e comeca antes dela
        for (Almanaque.ForaDeCurso f : r.foraDeCurso()) {
            assertTrue(f.inicio().isBefore(f.fim()));
            assertTrue(Duration.between(f.inicio(), f.fim()).toHours() < 60);
        }
        assertFalse(r.planetas().isEmpty());
    }
}
