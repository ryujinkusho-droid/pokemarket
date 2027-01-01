package br.riyu.pokemarket.pokemonmarket;

import java.util.Locale;

/** Os mesmos nomes que o Cobblemon usa, em maiusculas. */
public enum TipoPokemon {
    NORMAL, FIRE, WATER, GRASS, ELECTRIC, ICE, FIGHTING, POISON, GROUND, FLYING, PSYCHIC, BUG, ROCK, GHOST, DRAGON, DARK,
    STEEL, FAIRY;

    public int bit() {
        return 1 << ordinal();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
