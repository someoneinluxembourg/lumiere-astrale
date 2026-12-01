package org.lumiere.astrale.web;

import org.lumiere.astrale.textos.Textos;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Os textos editaveis em toda tela, como {@code txt.texto('chave')} e {@code txt.html('chave')}. */
@ControllerAdvice
class TextosNasTelas {

    private final Textos textos;

    TextosNasTelas(Textos textos) {
        this.textos = textos;
    }

    @ModelAttribute("txt")
    Textos txt() {
        return textos;
    }
}
