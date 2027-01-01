package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.pokemonmarket.FichaPokemon;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.item.PokemonItem;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.trade.TradeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Unico arquivo que conhece o Cobblemon. So e chamado quando PokeMarket.COBBLEMON for true. */
public final class CobblemonPonte {
    private static final Stats[] ATRIBUTOS = {Stats.HP, Stats.ATTACK, Stats.DEFENCE, Stats.SPECIAL_ATTACK,
            Stats.SPECIAL_DEFENCE, Stats.SPEED};

    public record Membro(int posicao, UUID id, ItemStack imagem) {}

    /** erro null quer dizer que deu certo. */
    public record Retirada(CompoundTag dados, ItemStack imagem, String especie, FichaPokemon ficha, String erro) {
        static Retirada recusada(String erro) {
            return new Retirada(null, ItemStack.EMPTY, "", null, erro);
        }
    }

    private CobblemonPonte() {}

    private static PlayerPartyStore time(ServerPlayer jogador) {
        return Cobblemon.INSTANCE.getStorage().getParty(jogador);
    }

    public static List<Membro> verTime(ServerPlayer jogador) {
        List<Membro> lista = new ArrayList<>();
        PlayerPartyStore time = time(jogador);
        for (int i = 0; i < 6; i++) {
            Pokemon p = time.get(i);
            if (p != null) lista.add(new Membro(i, p.getUuid(), imagem(p)));
        }
        return lista;
    }

    /** Tira do time e transforma em dados. Se algo falhar, devolve ao time. */
    public static Retirada retirar(ServerPlayer jogador, int posicao, UUID esperado) {
        PlayerPartyStore time = time(jogador);
        Pokemon p = posicao < 0 || posicao > 5 ? null : time.get(posicao);
        if (p == null || !p.getUuid().equals(esperado)) return Retirada.recusada("time_mudou");
        if (BattleRegistry.INSTANCE.getBattleByParticipatingPlayer(jogador) != null) {
            return Retirada.recusada("em_batalha");
        }
        if (TradeManager.INSTANCE.getActiveTrade(jogador.getUUID()) != null) return Retirada.recusada("em_troca");
        if (!p.getTradeable()) return Retirada.recusada("intransferivel");
        if (time.occupied() <= 1) return Retirada.recusada("ultimo_pokemon");
        if (!time.remove(p)) return Retirada.recusada("time_mudou");
        try {
            CompoundTag dados = p.saveToNBT(jogador.registryAccess(), new CompoundTag());
            // Confere que da para ler de volta antes de abrir mao do original.
            Pokemon copia = Pokemon.Companion.loadFromNBT(jogador.registryAccess(), dados);
            if (!copia.getUuid().equals(esperado)) throw new IllegalStateException("Pokemon diferente ao reler");
            return new Retirada(dados, imagem(p), p.getSpecies().getName(), ficha(p), null);
        } catch (RuntimeException e) {
            PokeMarket.LOG.error("[pokemarket] falha ao guardar Pokemon de {}", jogador.getGameProfile().getName(), e);
            time.add(p);
            return Retirada.recusada("pokemon_falhou");
        }
    }

    /** Entrega no time ou, se estiver cheio, no PC. False = nada foi entregue. */
    public static boolean entregar(ServerPlayer jogador, CompoundTag dados) {
        Pokemon p;
        try {
            p = Pokemon.Companion.loadFromNBT(jogador.registryAccess(), dados.copy());
        } catch (RuntimeException e) {
            PokeMarket.LOG.error("[pokemarket] Pokemon ilegivel, continua guardado: {}", dados, e);
            return false;
        }
        try {
            return time(jogador).add(p);
        } catch (RuntimeException e) {
            // Outro mod pode falhar ao reagir a entrega; o que vale e se ele ja foi guardado ou nao.
            PokeMarket.LOG.error("[pokemarket] erro durante a entrega de Pokemon", e);
            return p.getStoreCoordinates().get() != null;
        }
    }

    private static FichaPokemon ficha(Pokemon p) {
        ElementalType segundo = p.getSecondaryType();
        List<Integer> numeros = new ArrayList<>();
        for (Stats s : ATRIBUTOS) numeros.add(p.getIvs().getOrDefault(s));
        for (Stats s : ATRIBUTOS) numeros.add(p.getEvs().getOrDefault(s));
        for (Stats s : ATRIBUTOS) numeros.add(p.getStat(s));
        return new FichaPokemon(p.getLevel(), p.getShiny(), p.getPrimaryType().getName().toLowerCase(Locale.ROOT),
                segundo == null ? "" : segundo.getName().toLowerCase(Locale.ROOT), List.copyOf(p.getSpecies().getLabels()),
                p.getSpecies().getCatchRate(), List.copyOf(numeros));
    }

    /** Para anuncios de versoes que nao guardavam a ficha inteira. */
    public static FichaPokemon ficha(ServerPlayer jogador, CompoundTag dados) {
        try {
            return ficha(Pokemon.Companion.loadFromNBT(jogador.registryAccess(), dados.copy()));
        } catch (RuntimeException e) {
            PokeMarket.LOG.warn("[pokemarket] nao deu para ler um Pokemon anunciado", e);
            return FichaPokemon.DESCONHECIDA;
        }
    }

    private static ItemStack imagem(Pokemon p) {
        ItemStack s = PokemonItem.from(p);
        List<Component> l = new ArrayList<>();
        if (p.getNickname() != null) l.add(linha("apelido", p.getNickname().getString()));
        l.add(linha("nivel", p.getLevel()));
        if (p.getShiny()) l.add(Component.translatable("pokemarket.pokemon.shiny").withStyle(ChatFormatting.YELLOW));
        l.add(linha("natureza", Component.translatable(p.getNature().getDisplayName())));
        l.add(linha("habilidade", Component.translatable(p.getAbility().getDisplayName())));
        int[] iv = new int[6];
        int[] ev = new int[6];
        int soma = 0;
        for (int i = 0; i < 6; i++) {
            iv[i] = p.getIvs().getOrDefault(ATRIBUTOS[i]);
            ev[i] = p.getEvs().getOrDefault(ATRIBUTOS[i]);
            soma += iv[i];
        }
        l.add(linha("ivs", iv[0], iv[1], iv[2], iv[3], iv[4], iv[5], soma));
        l.add(linha("evs", ev[0], ev[1], ev[2], ev[3], ev[4], ev[5]));
        ItemStack segurando = p.heldItem();
        if (!segurando.isEmpty()) l.add(linha("segura", segurando.getHoverName()));
        s.set(DataComponents.LORE, new ItemLore(l));
        return s;
    }

    private static MutableComponent linha(String chave, Object... args) {
        return Component.translatable("pokemarket.pokemon." + chave, args).withStyle(ChatFormatting.GRAY);
    }
}
