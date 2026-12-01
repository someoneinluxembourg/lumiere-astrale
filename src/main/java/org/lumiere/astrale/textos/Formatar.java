package org.lumiere.astrale.textos;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

/**
 * O pouco de formatacao que os textos editaveis aceitam: linha em branco separa paragrafos,
 * **negrito**, *italico* e [texto](https://link). Tudo o mais e' escapado: quem edita nao
 * injeta HTML na pagina.
 */
public final class Formatar {

    private static final Pattern NEGRITO = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern ITALICO = Pattern.compile("(?<![*\\w])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![*\\w])");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\(((?:https?://|mailto:|/)[^)\\s]+)\\)");

    private Formatar() {
    }

    public static String paraHtml(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        StringBuilder r = new StringBuilder();
        for (String p : texto.strip().split("\\n\\s*\\n")) {
            r.append("<p>").append(linha(p.strip()).replace("\n", "<br>")).append("</p>");
        }
        return r.toString();
    }

    /** Sem paragrafos: para titulos e frases curtas. */
    public static String linha(String texto) {
        if (texto == null) {
            return "";
        }
        String s = HtmlUtils.htmlEscape(texto, "UTF-8");
        Matcher m = LINK.matcher(s);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String href = m.group(2);
            String externo = href.startsWith("http") ? " rel=\"noopener\"" : "";
            m.appendReplacement(b, Matcher.quoteReplacement("<a href=\"" + href + "\"" + externo + ">" + m.group(1) + "</a>"));
        }
        m.appendTail(b);
        s = NEGRITO.matcher(b.toString()).replaceAll("<strong>$1</strong>");
        return ITALICO.matcher(s).replaceAll("<em>$1</em>");
    }
}
