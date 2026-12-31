package br.riyu.pokemarket.shops;

import java.util.Locale;

/** Biblioteca de brasoes. A ordem e a posicao no arquivo textures/brasao/biblioteca.png (8 por linha). */
public enum ImagemPronta {
    GUILDA(Categoria.COMERCIO), MOEDAS(Categoria.COMERCIO), BAU(Categoria.COMERCIO), BALANCA(Categoria.COMERCIO),
    BOLSA(Categoria.COMERCIO), MARTELO(Categoria.COMERCIO),
    BIGORNA(Categoria.OFICIOS), PICARETA(Categoria.OFICIOS), MACHADO(Categoria.OFICIOS), TRIGO(Categoria.OFICIOS),
    PAO(Categoria.OFICIOS), LIVRO(Categoria.OFICIOS),
    ESPADA(Categoria.AVENTURA), ESCUDO(Categoria.AVENTURA), ESPADA_ESCUDO(Categoria.AVENTURA),
    ARCO(Categoria.AVENTURA), POCAO(Categoria.AVENTURA), COROA(Categoria.AVENTURA),
    PATA(Categoria.CRIATURAS), DRAGAO(Categoria.CRIATURAS), ESQUILO(Categoria.CRIATURAS), CORUJA(Categoria.CRIATURAS),
    FOLHA(Categoria.CRIATURAS), CHAMA(Categoria.CRIATURAS);

    public enum Categoria { COMERCIO, OFICIOS, AVENTURA, CRIATURAS }

    public static final int COLUNAS = 8;
    public static final int LINHAS = 3;

    public final Categoria categoria;

    ImagemPronta(Categoria categoria) {
        this.categoria = categoria;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ImagemPronta porId(String id) {
        for (ImagemPronta i : values()) if (i.id().equals(id)) return i;
        return null;
    }
}
