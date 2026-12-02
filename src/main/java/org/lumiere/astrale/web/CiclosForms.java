package org.lumiere.astrale.web;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import org.lumiere.astrale.cidades.Cidades;
import org.lumiere.astrale.mapa.Calculador.PedidoInvalido;
import org.lumiere.astrale.mapa.Pedido;

/** Os pedidos dos transitos, da revolucao solar e da sinastria, como chegam do site ou da API. */
public final class CiclosForms {

    private CiclosForms() {
    }

    /** O nascimento e, opcionalmente, o momento dos transitos e o periodo das datas exatas. */
    public static class TransitosForm extends PedidoForm {
        private String momento;
        private String de;
        private String ate;

        /** {@code momento}: "2026-12-02T10:00:00Z" (UTC) ou "2026-12-02T10:00" (no fuso do nascimento); vazio, agora. */
        public Instant momento(ZoneId fuso) {
            if (momento == null || momento.isBlank()) {
                return Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
            }
            String m = momento.strip();
            try {
                return m.endsWith("Z") || m.matches(".*[+-]\\d{2}:\\d{2}$") ? java.time.OffsetDateTime.parse(m).toInstant()
                        : LocalDateTime.parse(m).atZone(fuso).toInstant();
            } catch (DateTimeParseException e) {
                throw new PedidoInvalido("momento", "Momento inválido (use aaaa-mm-ddThh:mm).");
            }
        }

        public LocalDate de(LocalDate padrao) {
            return data(de, "de", padrao);
        }

        public LocalDate ate(LocalDate padrao) {
            return data(ate, "ate", padrao);
        }

        public String getMomento() {
            return momento;
        }

        public void setMomento(String momento) {
            this.momento = momento;
        }

        public String getDe() {
            return de;
        }

        public void setDe(String de) {
            this.de = de;
        }

        public String getAte() {
            return ate;
        }

        public void setAte(String ate) {
            this.ate = ate;
        }
    }

    /** O nascimento, o ano e, se o aniversario for passado em outro lugar, onde. */
    public static class RevolucaoForm extends PedidoForm {
        private Integer ano;
        private LocalForm onde;

        public Integer getAno() {
            return ano;
        }

        public void setAno(Integer ano) {
            this.ano = ano;
        }

        public LocalForm getOnde() {
            return onde;
        }

        public void setOnde(LocalForm onde) {
            this.onde = onde;
        }
    }

    /** Duas pessoas. */
    public static class SinastriaForm {
        private PedidoForm a = new PedidoForm();
        private PedidoForm b = new PedidoForm();
        private boolean textos;

        public PedidoForm getA() {
            return a;
        }

        public void setA(PedidoForm a) {
            this.a = a;
        }

        public PedidoForm getB() {
            return b;
        }

        public void setB(PedidoForm b) {
            this.b = b;
        }

        public boolean isTextos() {
            return textos;
        }

        public void setTextos(boolean textos) {
            this.textos = textos;
        }
    }

    /** Um lugar: a cidade da lista ou as coordenadas com o fuso. Vazio, nulo. */
    public static class LocalForm {
        private Long cidadeId;
        private String cidade;
        private Double latitude;
        private Double longitude;
        private String fuso;

        public Pedido.Local paraLocal(Cidades cidades) {
            if (cidadeId != null) {
                Cidades.Cidade c = cidades.porId(cidadeId).orElseThrow(() -> new PedidoInvalido("onde", "Cidade não encontrada."));
                return new Pedido.Local(c.descricao(), c.latitude(), c.longitude(), c.zona());
            }
            if (latitude == null || longitude == null) {
                return null;
            }
            if (Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
                throw new PedidoInvalido("onde", "Coordenadas fora do globo.");
            }
            ZoneId zona;
            try {
                zona = ZoneId.of(fuso == null ? "" : fuso.strip());
            } catch (DateTimeException e) {
                throw new PedidoInvalido("onde", "Fuso desconhecido: " + fuso);
            }
            return new Pedido.Local(cidade == null || cidade.isBlank() ? latitude + ", " + longitude : cidade.strip(), latitude,
                    longitude, zona);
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
    }

    static LocalDate data(String v, String campo, LocalDate padrao) {
        if (v == null || v.isBlank()) {
            return padrao;
        }
        try {
            return LocalDate.parse(v.strip());
        } catch (DateTimeParseException e) {
            throw new PedidoInvalido(campo, "Data inválida (use aaaa-mm-dd).");
        }
    }
}
