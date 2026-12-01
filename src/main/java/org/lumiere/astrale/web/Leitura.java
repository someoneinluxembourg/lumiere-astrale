package org.lumiere.astrale.web;

import java.util.ArrayList;
import java.util.List;
import org.lumiere.astrale.mapa.Corpo;
import org.lumiere.astrale.mapa.Mapa;
import org.lumiere.astrale.mapa.Signo;
import org.lumiere.astrale.textos.Formatar;
import org.lumiere.astrale.textos.Textos;
import org.springframework.stereotype.Component;

/**
 * A interpretacao montada com os textos editaveis. Quando a casa escreveu o texto da combinacao
 * (Sol em Leao, Sol na casa 5), vale ele; senao, a frase sai do texto do planeta, da expressao do
 * signo e do tema da casa, pelos moldes.
 */
@Component
public class Leitura {

    public record Item(Mapa.Posicao posicao, String titulo, String html) {
    }

    public record Pilar(Corpo corpo, Signo signo, String grau, String html) {
    }

    private final Textos textos;

    public Leitura(Textos textos) {
        this.textos = textos;
    }

    public List<Pilar> pilares(Mapa m) {
        List<Pilar> r = new ArrayList<>();
        for (Corpo c : new Corpo[] {Corpo.SOL, Corpo.LUA, Corpo.ASCENDENTE}) {
            m.posicao(c).ifPresent(p -> r.add(new Pilar(c, p.signo(), p.grau(), textos.html("signo." + p.signo().chave))));
        }
        return r;
    }

    public List<Item> itens(Mapa m) {
        List<Item> r = new ArrayList<>();
        for (Mapa.Posicao p : m.posicoes()) {
            r.add(new Item(p, titulo(p), texto(p)));
        }
        return r;
    }

    String titulo(Mapa.Posicao p) {
        String t = p.corpo().nome + " em " + p.signo().nome;
        if (p.casa() != null && p.corpo().tipo != Corpo.Tipo.ANGULO) {
            t += ", casa " + p.casa();
        }
        return t;
    }

    String texto(Mapa.Posicao p) {
        String c = p.corpo().chave, s = p.signo().chave;
        List<String> paragrafos = new ArrayList<>();
        String combinacao = textos.texto("combinacao." + c + ".signo." + s);
        if (!combinacao.isBlank()) {
            paragrafos.add(combinacao);
        } else {
            String frase = textos.texto("planeta." + c);
            String molde = textos.texto("molde.signo");
            String expressao = textos.texto("signo." + s + ".expressao");
            if (!molde.isBlank() && !expressao.isBlank()) {
                frase += " " + molde.replace("{signo}", p.signo().nome).replace("{expressao}", expressao);
            }
            paragrafos.add(frase.strip());
        }
        if (p.casa() != null && p.corpo().tipo != Corpo.Tipo.ANGULO) {
            String daCasa = textos.texto("combinacao." + c + ".casa." + p.casa());
            if (daCasa.isBlank()) {
                String molde = textos.texto("molde.casa");
                String tema = textos.texto("casa." + p.casa() + ".tema");
                daCasa = molde.isBlank() || tema.isBlank() ? ""
                        : molde.replace("{casa}", String.valueOf(p.casa())).replace("{tema}", tema);
            }
            if (!daCasa.isBlank()) {
                paragrafos.add(daCasa);
            }
        }
        if (p.retrogrado() && textos.tem("molde.retrogrado")) {
            paragrafos.add(textos.texto("molde.retrogrado"));
        }
        return Formatar.paraHtml(String.join("\n\n", paragrafos));
    }
}
