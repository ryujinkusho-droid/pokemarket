package br.riyu.pokemarket.registry;

/** O que cada bloco faz quando clicado. Estoque e financas ficam todos dentro do BALCAO. */
public enum Funcao {
    BALCAO, CAIXA_ENTREGAS, VITRINE, QUADRO_LEILOES;

    /** Blocos que expoem anuncios no mundo e por isso tem BlockEntity. */
    public boolean mostruario() {
        return this == VITRINE || this == QUADRO_LEILOES;
    }

    /** Blocos da tela do mercado. O quadro so abre leiloes, e eles so abrem nele. */
    public boolean abreMercado() {
        return this == BALCAO || this == VITRINE;
    }
}
