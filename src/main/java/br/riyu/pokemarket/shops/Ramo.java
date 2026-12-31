package br.riyu.pokemarket.shops;

/** Categoria comercial da loja. So informa os clientes; nao limita o que ela vende. */
public enum Ramo {
    GERAL, MATERIAIS, EQUIPAMENTOS, COMIDA, POKEMON, MAQUINAS, DECORACAO, SERVICOS;

    /** Numero vindo da rede. */
    public static Ramo de(int i) {
        return i < 0 || i >= values().length ? GERAL : values()[i];
    }
}
