package org.lumiere.astrale;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Lumiere Astrale: o mapa astral pelo site e por API.
 *
 * Copyright (C) 2026 Lumiere de la Liberte. Programa livre, sob a GNU Affero
 * General Public License, versao 3 (arquivo LICENSE). O codigo-fonte de quem
 * roda este servico fica em /codigo-fonte, como a licenca pede.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class AstraleApp {

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        SpringApplication.run(AstraleApp.class, args);
    }
}
