package org.lumiere.astrale.mapa;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * O que se pede para um mapa. Nada disto fica guardado: entra, o mapa sai, e o pedido some.
 *
 * @param nome       so' para o titulo (opcional)
 * @param hora       nula quando nao se sabe: o mapa sai sem casas e sem Ascendente
 * @param fusoManual quando informado, vale no lugar do fuso da cidade
 */
public record Pedido(String nome, LocalDate data, LocalTime hora, Local local, SistemaDeCasas casas, Zodiaco zodiaco,
                     ZoneOffset fusoManual) {

    public static final int PRIMEIRO_ANO = 1800, ULTIMO_ANO = 2399;

    /** O lugar do nascimento. */
    public record Local(String nome, double latitude, double longitude, ZoneId fuso) {
    }

    public enum Zodiaco {
        TROPICAL("Tropical"), SIDERAL("Sideral (Lahiri)");

        public final String nome;

        Zodiaco(String nome) {
            this.nome = nome;
        }
    }

    public enum SistemaDeCasas {
        PLACIDUS('P', "Placidus"), KOCH('K', "Koch"), REGIOMONTANUS('R', "Regiomontanus"), CAMPANUS('C', "Campanus"),
        PORFIRIO('O', "Porfírio"), IGUAIS('A', "Casas iguais"), SIGNOS_INTEIROS('W', "Signos inteiros");

        public final char letra;
        public final String nome;

        SistemaDeCasas(char letra, String nome) {
            this.letra = letra;
            this.nome = nome;
        }

        public static SistemaDeCasas daLetra(char letra) {
            for (SistemaDeCasas s : values()) {
                if (s.letra == Character.toUpperCase(letra)) {
                    return s;
                }
            }
            return PORFIRIO;
        }
    }

    public Pedido {
        if (casas == null) {
            casas = SistemaDeCasas.PLACIDUS;
        }
        if (zodiaco == null) {
            zodiaco = Zodiaco.TROPICAL;
        }
    }

    public boolean horaConhecida() {
        return hora != null;
    }
}
