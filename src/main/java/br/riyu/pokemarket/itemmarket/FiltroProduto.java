package br.riyu.pokemarket.itemmarket;

import br.riyu.pokemarket.pokemonmarket.FichaPokemon;
import br.riyu.pokemarket.pokemonmarket.TipoPokemon;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * Filtros que valem no mercado e nos leiloes, todos ao mesmo tempo. Zero quer dizer "sem limite".
 *
 * @param tipos bits de TipoPokemon; com mais de um, basta o Pokemon ter um deles, como principal ou secundario
 */
public record FiltroProduto(Mostrar mostrar, int nivelMin, int nivelMax, int tipos, long precoMin, long precoMax,
                            Especial especial) {
    public enum Mostrar { TUDO, ITENS, POKEMON }

    public enum Especial {
        TODOS(""), COMUM(""), RARO(""), SHINY(""), LENDARIO("legendary"), MITICO("mythical"),
        ULTRACRIATURA("ultra_beast"), PARADOXO("paradox");

        /** Rotulo do Cobblemon, quando a categoria vem dele. */
        private final String rotulo;

        Especial(String rotulo) {
            this.rotulo = rotulo;
        }
    }

    /** O que conta como raro neste servidor: um destes rotulos, ou taxa de captura ate este numero. */
    public record Raridade(List<String> rotulos, int captura) {
        public static final Raridade PADRAO =
                new Raridade(List.of("legendary", "mythical", "ultra_beast", "paradox"), 30);

        public boolean raro(FichaPokemon f) {
            return f.captura() <= captura || f.rotulos().stream().anyMatch(rotulos::contains);
        }
    }

    public static final FiltroProduto NENHUM = new FiltroProduto(Mostrar.TUDO, 0, 0, 0, 0, 0, Especial.TODOS);

    /** Nivel, tipo e raridade so existem em Pokemon, entao qualquer um deles esconde os itens. */
    public boolean sobrePokemon() {
        return nivelMin > 0 || nivelMax > 0 || tipos != 0 || especial != Especial.TODOS;
    }

    public boolean aceita(AnuncioItem a, long preco, Raridade criterio) {
        if (precoMin > 0 && preco < precoMin || precoMax > 0 && preco > precoMax) return false;
        if (mostrar == Mostrar.ITENS && a.ehPokemon() || mostrar == Mostrar.POKEMON && !a.ehPokemon()) return false;
        if (!sobrePokemon()) return true;
        FichaPokemon f = a.ficha();
        if (!a.ehPokemon() || f == null) return false;
        if (nivelMin > 0 && f.nivel() < nivelMin || nivelMax > 0 && f.nivel() > nivelMax) return false;
        if (tipos != 0 && !temTipo(f)) return false;
        return switch (especial) {
            case TODOS -> true;
            case SHINY -> f.shiny();
            case RARO -> criterio.raro(f);
            case COMUM -> f != FichaPokemon.DESCONHECIDA && !f.tipo1().isEmpty() && !criterio.raro(f);
            default -> f.rotulos().contains(especial.rotulo);
        };
    }

    private boolean temTipo(FichaPokemon f) {
        for (TipoPokemon t : TipoPokemon.values()) {
            if ((tipos & t.bit()) != 0 && (t.id().equals(f.tipo1()) || t.id().equals(f.tipo2()))) return true;
        }
        return false;
    }

    public void escrever(RegistryFriendlyByteBuf b) {
        b.writeEnum(mostrar);
        b.writeVarInt(nivelMin);
        b.writeVarInt(nivelMax);
        b.writeVarInt(tipos);
        b.writeLong(precoMin);
        b.writeLong(precoMax);
        b.writeEnum(especial);
    }

    public static FiltroProduto ler(RegistryFriendlyByteBuf b) {
        return new FiltroProduto(b.readEnum(Mostrar.class), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readLong(),
                b.readLong(), b.readEnum(Especial.class));
    }
}
