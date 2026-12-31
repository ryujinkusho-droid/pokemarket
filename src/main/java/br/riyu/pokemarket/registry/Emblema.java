package br.riyu.pokemarket.registry;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** Desenho da Placa da Guilda, para diferenciar as lojas. */
public enum Emblema implements StringRepresentable {
    GUILDA, MOEDAS, MARTELO, CRIATURA;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
