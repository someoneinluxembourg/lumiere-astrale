package org.lumiere.astrale.web;

import java.util.Locale;
import org.lumiere.astrale.mapa.Corpo;
import org.lumiere.astrale.mapa.Sinastria;
import org.lumiere.astrale.mapa.Transitos;
import org.lumiere.astrale.textos.Formatar;
import org.lumiere.astrale.textos.Textos;
import org.springframework.stereotype.Component;

/** As leituras dos transitos e da sinastria, montadas com os textos editaveis. */
@Component
public class LeituraDosCiclos {

    private final Textos textos;

    public LeituraDosCiclos(Textos textos) {
        this.textos = textos;
    }

    public String titulo(Transitos.Transito t) {
        return t.transito().corpo().nome + " em " + t.tipo().nome.toLowerCase(Locale.ROOT) + " com " + doPonto(t.natal());
    }

    public String transito(Transitos.Transito t) {
        String frase = (textos.texto("transito." + t.transito().corpo().chave) + " "
                + textos.texto("transito.aspecto." + t.tipo().chave) + " " + textos.texto("ponto." + t.natal().chave + ".tema"))
                .strip();
        return Formatar.paraHtml("**" + titulo(t) + ".** " + frase + (frase.endsWith(".") ? "" : "."));
    }

    public String titulo(Sinastria.Cruzado c, String pessoaA, String pessoaB) {
        return textos.texto("sinastria.molde").replace("{a}", c.a().nome).replace("{pessoaA}", pessoaA)
                .replace("{aspecto}", c.tipo().nome.toLowerCase(Locale.ROOT)).replace("{b}", c.b().nome)
                .replace("{pessoaB}", pessoaB).strip();
    }

    public String sinastria(Sinastria.Cruzado c, String pessoaA, String pessoaB) {
        String aspecto = textos.texto("aspecto." + c.tipo().chave);
        String temas = "Toca " + textos.texto("ponto." + c.a().chave + ".tema") + ", de um lado, e "
                + textos.texto("ponto." + c.b().chave + ".tema") + ", do outro.";
        return Formatar.paraHtml("**" + titulo(c, pessoaA, pessoaB) + ".** " + aspecto + " " + temas);
    }

    public String naCasa(Sinastria.NaCasa n, String pessoa, String outra) {
        return Formatar.paraHtml(textos.texto("sinastria.casa").replace("{corpo}", n.corpo().nome).replace("{pessoa}", pessoa)
                .replace("{casa}", String.valueOf(n.casa())).replace("{outra}", outra)
                .replace("{tema}", textos.texto("casa." + n.casa() + ".tema")));
    }

    public String introducao(String chave) {
        return textos.html(chave);
    }

    /** "o Sol", "a Lua", "o Ascendente"... */
    static String doPonto(Corpo c) {
        return switch (c) {
            case LUA, LILITH -> "a " + c.nome;
            case VENUS, MERCURIO, MARTE, JUPITER, SATURNO, URANO, NETUNO, PLUTAO, QUIRON -> c.nome;
            default -> "o " + c.nome;
        };
    }
}
