package org.lumiere.astrale.web;

import org.lumiere.astrale.Configuracao;
import org.lumiere.astrale.textos.Textos;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Os textos editaveis em toda tela, como {@code txt.texto('chave')} e {@code txt.html('chave')}, e o
 * link do codigo-fonte do rodape.
 */
@ControllerAdvice
class TextosNasTelas {

    private final Textos textos;
    private final Configuracao config;

    TextosNasTelas(Textos textos, Configuracao config) {
        this.textos = textos;
        this.config = config;
    }

    /** O repositorio publico, quando configurado; senao, o pacote desta versao em /codigo-fonte. */
    @ModelAttribute("codigoFonte")
    String codigoFonte() {
        String r = config.repositorio();
        return r == null || r.isBlank() ? "/codigo-fonte" : r;
    }

    @ModelAttribute("txt")
    Textos txt() {
        return textos;
    }
}
