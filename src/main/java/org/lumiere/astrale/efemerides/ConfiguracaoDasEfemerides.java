package org.lumiere.astrale.efemerides;

import java.nio.file.Path;
import org.lumiere.astrale.Configuracao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoDasEfemerides {

    private static final Logger log = LoggerFactory.getLogger(ConfiguracaoDasEfemerides.class);

    @Bean
    SwissEphemeris swissEphemeris(Configuracao c) {
        SwissEphemeris s = new SwissEphemeris(Path.of(c.biblioteca()), Path.of(c.efemerides()));
        log.info("Swiss Ephemeris {} com as efemerides de {}", s.versao(), c.efemerides());
        return s;
    }
}
