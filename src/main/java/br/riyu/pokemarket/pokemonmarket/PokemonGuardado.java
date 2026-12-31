package br.riyu.pokemarket.pokemonmarket;

import net.minecraft.nbt.CompoundTag;

/** Pokemon comprado ou recolhido que ainda nao chegou ao dono. */
public record PokemonGuardado(CompoundTag dados, String especie) {}
