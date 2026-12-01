package org.lumiere.astrale;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * O que muda de uma instalacao para outra.
 *
 * @param biblioteca  caminho da libswe.so
 * @param efemerides  pasta dos arquivos .se1
 * @param geonames    pasta com cities1000.txt e admin1CodesASCII.txt (importados na primeira subida)
 * @param codigoFonte arquivo .tar.gz com o codigo deste servico, servido em /codigo-fonte
 * @param endereco    endereco publico do site, para os links canonicos (sem barra no fim)
 * @param repositorio onde o codigo-fonte e' publicado (o link do rodape); vazio, o rodape aponta para /codigo-fonte
 * @param copias      pasta da copia diaria dos textos editados e das chaves (vazia: sem copia)
 * @param admin       quem edita os textos
 */
@ConfigurationProperties("astrale")
public record Configuracao(String biblioteca, String efemerides, String geonames, String codigoFonte, String endereco,
                           String repositorio, String copias, Admin admin) {

    public record Admin(String usuario, String senha) {
    }
}
