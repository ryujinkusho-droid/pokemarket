package br.riyu.pokemarket.registry;

/** O que cada bloco faz quando clicado. Estoque e financas ficam todos dentro do BALCAO. */
public enum Funcao {
    BALCAO, CAIXA_ENTREGAS, VITRINE, QUADRO_LEILOES;

    /** Blocos que expoem anuncios no mundo e por isso tem BlockEntity. */
    public boolean mostruario() {
        return this == VITRINE || this == QUADRO_LEILOES;
    }

    /** Blocos a partir dos quais da para usar a tela do mercado. */
    public boolean abreMercado() {
        return this != CAIXA_ENTREGAS;
    }
}
