package br.riyu.pokemarket.pokemonmarket;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * O que os filtros precisam saber de um Pokemon, copiado do Cobblemon na hora do anuncio.
 *
 * @param rotulos categorias da especie no Cobblemon, como "legendary" e "paradox"
 * @param captura taxa de captura da especie: quanto menor, mais dificil (3 a 255)
 */
public record FichaPokemon(int nivel, boolean shiny, String tipo1, String tipo2, List<String> rotulos, int captura) {
    /** Para dados que o Cobblemon nao conseguiu ler: nao entra em nenhum filtro especial. */
    public static final FichaPokemon DESCONHECIDA = new FichaPokemon(0, false, "", "", List.of(), 255);

    public CompoundTag salvar() {
        CompoundTag t = new CompoundTag();
        t.putInt("Nivel", nivel);
        t.putBoolean("Shiny", shiny);
        t.putString("Tipo1", tipo1);
        t.putString("Tipo2", tipo2);
        t.putInt("Captura", captura);
        ListTag lista = new ListTag();
        for (String r : rotulos) lista.add(StringTag.valueOf(r));
        t.put("Rotulos", lista);
        return t;
    }

    public static FichaPokemon carregar(CompoundTag t) {
        List<String> rotulos = new ArrayList<>();
        ListTag lista = t.getList("Rotulos", Tag.TAG_STRING);
        for (int i = 0; i < lista.size(); i++) rotulos.add(lista.getString(i));
        return new FichaPokemon(t.getInt("Nivel"), t.getBoolean("Shiny"), t.getString("Tipo1"), t.getString("Tipo2"),
                List.copyOf(rotulos), t.getInt("Captura"));
    }
}
