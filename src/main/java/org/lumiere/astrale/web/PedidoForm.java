package org.lumiere.astrale.web;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.lumiere.astrale.cidades.Cidades;
import org.lumiere.astrale.mapa.Calculador.PedidoInvalido;
import org.lumiere.astrale.mapa.Pedido;

/**
 * O pedido como chega do formulario do site ou do JSON da API, ainda em texto. {@link #paraPedido}
 * confere e monta o {@link Pedido}.
 */
public class PedidoForm {

    private String nome;
    private String data;
    private String hora;
    private boolean semHora;
    private Long cidadeId;
    private String cidade;
    private Double latitude;
    private Double longitude;
    private String fuso;
    private String casas;
    private String zodiaco;
    private boolean textos;

    public Pedido paraPedido(Cidades cidades) {
        LocalDate d;
        try {
            d = LocalDate.parse(obrigatorio(data, "data", "Informe a data de nascimento.").strip());
        } catch (DateTimeParseException e) {
            throw new PedidoInvalido("data", "Data inválida (use aaaa-mm-dd).");
        }
        LocalTime h = null;
        if (!semHora && hora != null && !hora.isBlank()) {
            try {
                h = LocalTime.parse(hora.strip());
            } catch (DateTimeParseException e) {
                throw new PedidoInvalido("hora", "Hora inválida (use hh:mm).");
            }
        } else if (!semHora) {
            throw new PedidoInvalido("hora", "Informe a hora ou marque que não sabe.");
        }

        Pedido.Local local;
        ZoneOffset manual = null;
        if (cidadeId != null) {
            Cidades.Cidade c = cidades.porId(cidadeId)
                    .orElseThrow(() -> new PedidoInvalido("cidade", "Cidade não encontrada."));
            local = new Pedido.Local(c.descricao(), c.latitude(), c.longitude(), c.zona());
            if (fuso != null && !fuso.isBlank()) {
                manual = deslocamento(fuso);
            }
        } else if (latitude != null && longitude != null) {
            if (Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
                throw new PedidoInvalido("latitude", "Coordenadas fora do globo.");
            }
            String f = obrigatorio(fuso, "fuso", "Informe o fuso (America/Sao_Paulo ou +03:00).").strip();
            ZoneId zona;
            if (f.matches("[+\\-−]\\d{1,2}(:\\d{2})?")) {
                manual = deslocamento(f);
                zona = manual;
            } else {
                try {
                    zona = ZoneId.of(f);
                } catch (DateTimeException e) {
                    throw new PedidoInvalido("fuso", "Fuso desconhecido: " + f);
                }
            }
            String nomeDoLocal = cidade != null && !cidade.isBlank() ? cidade.strip()
                    : String.format(Locale.ROOT, "%.4f, %.4f", latitude, longitude);
            local = new Pedido.Local(nomeDoLocal, latitude, longitude, zona);
        } else {
            throw new PedidoInvalido("cidade", "Escolha a cidade de nascimento na lista.");
        }
        return new Pedido(nome == null || nome.isBlank() ? null : nome.strip(), d, h, local, sistema(casas),
                "sideral".equalsIgnoreCase(zodiaco) ? Pedido.Zodiaco.SIDERAL : Pedido.Zodiaco.TROPICAL, manual);
    }

    private static ZoneOffset deslocamento(String f) {
        String s = f.strip().replace('−', '-');
        if (s.matches("[+-]\\d(:\\d{2})?")) {
            s = s.charAt(0) + "0" + s.substring(1);
        }
        try {
            return ZoneOffset.of(s);
        } catch (DateTimeException e) {
            throw new PedidoInvalido("fuso", "Fuso inválido: " + f);
        }
    }

    private static Pedido.SistemaDeCasas sistema(String s) {
        if (s == null || s.isBlank()) {
            return Pedido.SistemaDeCasas.PLACIDUS;
        }
        if (s.strip().length() == 1) {
            return Pedido.SistemaDeCasas.daLetra(s.strip().charAt(0));
        }
        for (Pedido.SistemaDeCasas x : Pedido.SistemaDeCasas.values()) {
            if (x.name().equalsIgnoreCase(s.strip().replace(' ', '_').replace('-', '_'))) {
                return x;
            }
        }
        throw new PedidoInvalido("casas", "Sistema de casas desconhecido: " + s);
    }

    private static String obrigatorio(String v, String campo, String msg) {
        if (v == null || v.isBlank()) {
            throw new PedidoInvalido(campo, msg);
        }
        return v;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getData() {
        return data;
    }

    public void setData(String data) {
        this.data = data;
    }

    public String getHora() {
        return hora;
    }

    public void setHora(String hora) {
        this.hora = hora;
    }

    public boolean isSemHora() {
        return semHora;
    }

    public void setSemHora(boolean semHora) {
        this.semHora = semHora;
    }

    public Long getCidadeId() {
        return cidadeId;
    }

    public void setCidadeId(Long cidadeId) {
        this.cidadeId = cidadeId;
    }

    public String getCidade() {
        return cidade;
    }

    public void setCidade(String cidade) {
        this.cidade = cidade;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public String getFuso() {
        return fuso;
    }

    public void setFuso(String fuso) {
        this.fuso = fuso;
    }

    public String getCasas() {
        return casas;
    }

    public void setCasas(String casas) {
        this.casas = casas;
    }

    public String getZodiaco() {
        return zodiaco;
    }

    public void setZodiaco(String zodiaco) {
        this.zodiaco = zodiaco;
    }

    public boolean isTextos() {
        return textos;
    }

    public void setTextos(boolean textos) {
        this.textos = textos;
    }
}
