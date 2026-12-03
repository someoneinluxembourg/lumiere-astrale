package org.lumiere.astrale.efemerides;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_INT;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A Swiss Ephemeris, a biblioteca em C, chamada direto do Java pela API de
 * funcoes externas (java.lang.foreign). Sem traducao para Java: a biblioteca e'
 * a oficial, compilada na imagem, e as atualizacoes chegam sem depender de
 * ninguem.
 *
 * As chamadas passam uma de cada vez: o modo sideral e o caminho das
 * efemerides sao estado global da biblioteca, e um mapa leva cerca de um
 * milissegundo.
 */
public final class SwissEphemeris {

    public static final int SOL = 0, LUA = 1, MERCURIO = 2, VENUS = 3, MARTE = 4, JUPITER = 5, SATURNO = 6,
            URANO = 7, NETUNO = 8, PLUTAO = 9, NODO_MEDIO = 10, NODO_VERDADEIRO = 11, LILITH_MEDIA = 12, QUIRON = 15;

    static final int SEFLG_SWIEPH = 2, SEFLG_SPEED = 256, SEFLG_SIDEREAL = 64 * 1024;
    static final int SE_SIDM_LAHIRI = 1, SE_GREG_CAL = 1, SE_CALC_RISE = 1, SE_CALC_SET = 2;

    /** O que a biblioteca devolve para um corpo. */
    public record Posicao(double longitude, double latitude, double distancia, double velocidade, int flags) {
    }

    /** As casas: as 12 cuspides (indice 0 = casa 1), o Ascendente e o Meio do Ceu. */
    public record Casas(double[] cuspides, double ascendente, double meioDoCeu, double vertice, boolean deuCerto) {
    }

    private final ReentrantLock vez = new ReentrantLock();
    /**
     * A biblioteca e' compilada com o estado por thread (TLS): o caminho das efemerides vale so'
     * para a thread que o definiu. Sem isto, as threads dos pedidos caiam no calculo aproximado
     * (Moshier) e sem Quiron.
     */
    private final ThreadLocal<Boolean> preparada = ThreadLocal.withInitial(() -> false);
    private final String caminho;
    private volatile boolean avisouMoshier;
    private final MethodHandle setEphePath, julday, calcUt, housesEx, setSidMode, version, riseTrans;
    private final String versao;

    public SwissEphemeris(Path biblioteca, Path efemerides) {
        if (!Files.isReadable(biblioteca)) {
            throw new IllegalStateException("Swiss Ephemeris nao encontrada em " + biblioteca);
        }
        Linker linker = Linker.nativeLinker();
        SymbolLookup lib = SymbolLookup.libraryLookup(biblioteca, Arena.global());
        setEphePath = linker.downcallHandle(lib.findOrThrow("swe_set_ephe_path"), FunctionDescriptor.ofVoid(ADDRESS));
        julday = linker.downcallHandle(lib.findOrThrow("swe_julday"),
                FunctionDescriptor.of(JAVA_DOUBLE, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_DOUBLE, JAVA_INT));
        calcUt = linker.downcallHandle(lib.findOrThrow("swe_calc_ut"),
                FunctionDescriptor.of(JAVA_INT, JAVA_DOUBLE, JAVA_INT, JAVA_INT, ADDRESS, ADDRESS));
        housesEx = linker.downcallHandle(lib.findOrThrow("swe_houses_ex"),
                FunctionDescriptor.of(JAVA_INT, JAVA_DOUBLE, JAVA_INT, JAVA_DOUBLE, JAVA_DOUBLE, JAVA_INT, ADDRESS, ADDRESS));
        setSidMode = linker.downcallHandle(lib.findOrThrow("swe_set_sid_mode"),
                FunctionDescriptor.ofVoid(JAVA_INT, JAVA_DOUBLE, JAVA_DOUBLE));
        version = linker.downcallHandle(lib.findOrThrow("swe_version"), FunctionDescriptor.of(ADDRESS, ADDRESS));
        riseTrans = linker.downcallHandle(lib.findOrThrow("swe_rise_trans"), FunctionDescriptor.of(JAVA_INT, JAVA_DOUBLE, JAVA_INT,
                ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_DOUBLE, JAVA_DOUBLE, ADDRESS, ADDRESS));

        caminho = efemerides.toAbsolutePath().toString();
        try (Arena a = Arena.ofConfined()) {
            setEphePath.invokeExact(a.allocateFrom(caminho));
            preparada.set(true);
            MemorySegment buf = a.allocate(256);
            MemorySegment r = (MemorySegment) version.invokeExact(buf);
            versao = buf.getString(0);
        } catch (Throwable t) {
            throw new IllegalStateException("Nao deu para iniciar a Swiss Ephemeris", t);
        }
    }

    public String versao() {
        return versao;
    }

    /** Dia juliano (tempo universal) do calendario gregoriano. */
    public double diaJuliano(int ano, int mes, int dia, double horaUt) {
        try {
            return (double) julday.invokeExact(ano, mes, dia, horaUt, SE_GREG_CAL);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /**
     * Calcula um corpo. {@code sideral} usa o ayanamsa de Lahiri.
     *
     * @throws ErroDeCalculo quando a biblioteca recusa (data fora dos arquivos, por exemplo)
     */
    public Posicao corpo(double jdUt, int corpo, boolean sideral) {
        vez.lock();
        try (Arena a = Arena.ofConfined()) {
            prepararThread(a);
            prepararModo(sideral);
            MemorySegment xx = a.allocate(JAVA_DOUBLE, 6);
            MemorySegment erro = a.allocate(256);
            int flags = SEFLG_SWIEPH | SEFLG_SPEED | (sideral ? SEFLG_SIDEREAL : 0);
            int r = (int) calcUt.invokeExact(jdUt, corpo, flags, xx, erro);
            if (r < 0) {
                throw new ErroDeCalculo(erro.getString(0));
            }
            if ((r & SEFLG_SWIEPH) == 0 && !avisouMoshier) {
                avisouMoshier = true;
                org.slf4j.LoggerFactory.getLogger(SwissEphemeris.class)
                        .warn("Calculo sem os arquivos de efemerides (Moshier): {}", erro.getString(0));
            }
            return new Posicao(xx.getAtIndex(JAVA_DOUBLE, 0), xx.getAtIndex(JAVA_DOUBLE, 1),
                    xx.getAtIndex(JAVA_DOUBLE, 2), xx.getAtIndex(JAVA_DOUBLE, 3), r);
        } catch (ErroDeCalculo e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        } finally {
            vez.unlock();
        }
    }

    /**
     * As casas no sistema pedido ('P' Placidus, 'K' Koch, 'W' signos inteiros...). Onde o sistema
     * nao existe (Placidus e Koch alem dos circulos polares), a biblioteca cai em Porfirio e
     * {@code deuCerto} volta falso.
     */
    public Casas casas(double jdUt, double latitude, double longitude, char sistema, boolean sideral) {
        vez.lock();
        try (Arena a = Arena.ofConfined()) {
            prepararThread(a);
            prepararModo(sideral);
            MemorySegment cusps = a.allocate(JAVA_DOUBLE, 37);
            MemorySegment ascmc = a.allocate(JAVA_DOUBLE, 10);
            int r = (int) housesEx.invokeExact(jdUt, sideral ? SEFLG_SIDEREAL : 0, latitude, longitude, (int) sistema,
                    cusps, ascmc);
            double[] c = new double[12];
            for (int i = 0; i < 12; i++) {
                c[i] = cusps.getAtIndex(JAVA_DOUBLE, i + 1);
            }
            return new Casas(c, ascmc.getAtIndex(JAVA_DOUBLE, 0), ascmc.getAtIndex(JAVA_DOUBLE, 1),
                    ascmc.getAtIndex(JAVA_DOUBLE, 3), r >= 0);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        } finally {
            vez.unlock();
        }
    }

    /**
     * O proximo nascer ({@code nascer}) ou por de um corpo depois de {@code jdUt}, com a borda de cima e a
     * refracao, como se ve' no horizonte. Nulo quando o corpo nao nasce ou nao se poe (perto dos polos).
     */
    public Double nascerOuPor(double jdUt, int corpo, double latitude, double longitude, boolean nascer) {
        vez.lock();
        try (Arena a = Arena.ofConfined()) {
            prepararThread(a);
            MemorySegment geo = a.allocate(JAVA_DOUBLE, 3);
            geo.setAtIndex(JAVA_DOUBLE, 0, longitude);
            geo.setAtIndex(JAVA_DOUBLE, 1, latitude);
            geo.setAtIndex(JAVA_DOUBLE, 2, 0);
            MemorySegment ret = a.allocate(JAVA_DOUBLE, 10);
            MemorySegment erro = a.allocate(256);
            int r = (int) riseTrans.invokeExact(jdUt, corpo, MemorySegment.NULL, SEFLG_SWIEPH, nascer ? SE_CALC_RISE : SE_CALC_SET, geo,
                    0.0, 0.0, ret, erro);
            if (r == -2) {
                return null;
            }
            if (r < 0) {
                throw new ErroDeCalculo(erro.getString(0));
            }
            return ret.getAtIndex(JAVA_DOUBLE, 0);
        } catch (ErroDeCalculo e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        } finally {
            vez.unlock();
        }
    }

    private void prepararThread(Arena a) throws Throwable {
        if (!preparada.get()) {
            setEphePath.invokeExact(a.allocateFrom(caminho));
            preparada.set(true);
        }
    }

    private void prepararModo(boolean sideral) throws Throwable {
        if (sideral) {
            setSidMode.invokeExact(SE_SIDM_LAHIRI, 0.0, 0.0);
        }
    }

    /** A biblioteca recusou o calculo; a mensagem e' a dela. */
    public static final class ErroDeCalculo extends RuntimeException {
        public ErroDeCalculo(String mensagem) {
            super(mensagem);
        }
    }
}
