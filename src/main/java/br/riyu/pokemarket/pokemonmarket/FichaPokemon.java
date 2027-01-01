package br.riyu.pokemarket.pokemonmarket;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * O que os filtros precisam saber de um Pokemon, copiado do Cobblemon na hora do anuncio.
 *
 * @param rotulos categorias da especie no Cobblemon, como "legendary" e "paradox"
 * @param numeros 6 IVs, 6 EVs e 6 atributos finais, na ordem PV, Atq, Def, AtE, DeE, Vel
 * @param captura taxa de captura da especie: quanto menor, mais dificil (3 a 255)
 */
public record FichaPokemon(int nivel, boolean shiny, String tipo1, String tipo2, List<String> rotulos, int captura,
                           List<Integer> numeros) {
    public FichaPokemon(int nivel, boolean shiny, String tipo1, String tipo2, List<String> rotulos, int captura) {
        this(nivel, shiny, tipo1, tipo2, rotulos, captura, List.of());
    }

    /** Fichas de antes da 1.6 nao tinham os numeros. */
    public boolean completa() {
        return !numeros.isEmpty();
    }

    /** Para dados que o Cobblemon nao conseguiu ler: sem grafico e fora dos filtros especiais. */
    public static final FichaPokemon DESCONHECIDA = new FichaPokemon(0, false, "", "", List.of(), 255, List.of(0));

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
        t.putIntArray("Numeros", numeros);
        return t;
    }

    public static FichaPokemon carregar(CompoundTag t) {
        List<String> rotulos = new ArrayList<>();
        ListTag lista = t.getList("Rotulos", Tag.TAG_STRING);
        for (int i = 0; i < lista.size(); i++) rotulos.add(lista.getString(i));
        return new FichaPokemon(t.getInt("Nivel"), t.getBoolean("Shiny"), t.getString("Tipo1"), t.getString("Tipo2"),
                List.copyOf(rotulos), t.getInt("Captura"),
                Arrays.stream(t.getIntArray("Numeros")).boxed().toList());
    }
}
