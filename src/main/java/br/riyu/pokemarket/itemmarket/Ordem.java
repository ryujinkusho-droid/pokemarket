package br.riyu.pokemarket.itemmarket;

import java.util.Comparator;

public enum Ordem {
    RECENTES(Comparator.comparingLong(AnuncioItem::criadoEm).reversed()),
    MENOR_PRECO(Comparator.comparingLong(AnuncioItem::precoUnitario)),
    MAIOR_PRECO(Comparator.comparingLong(AnuncioItem::precoUnitario).reversed());

    public final Comparator<AnuncioItem> comparador;

    Ordem(Comparator<AnuncioItem> comparador) {
        this.comparador = comparador;
    }
}
