package br.riyu.pokemarket.network;

import br.riyu.pokemarket.shops.Permissao;

/** Abas da tela. Visitantes so veem o mercado, as proprias lojas e a carteira; o resto depende da permissao na loja. */
public enum Aba {
    MERCADO, VENDER, ANUNCIOS, VITRINES, LOJA, LIVRO, LOJAS, CARTEIRA;

    public boolean visivel(int permissoes) {
        return switch (this) {
            case MERCADO, LOJAS, CARTEIRA -> true;
            case VENDER -> Permissao.ANUNCIOS.em(permissoes) || Permissao.ESTOQUE.em(permissoes);
            case ANUNCIOS -> Permissao.ANUNCIOS.em(permissoes) || Permissao.PRECOS.em(permissoes);
            case VITRINES -> Permissao.VITRINES.em(permissoes);
            case LOJA -> Permissao.FUNCIONARIOS.em(permissoes);
            case LIVRO -> Permissao.RELATORIOS.em(permissoes);
        };
    }
}
