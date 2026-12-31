package br.riyu.pokemarket.registry;

import br.riyu.pokemarket.PokeMarket;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Registros {
    private static final DeferredRegister.Blocks BLOCOS = DeferredRegister.createBlocks(PokeMarket.ID);
    private static final DeferredRegister.Items ITENS = DeferredRegister.createItems(PokeMarket.ID);
    private static final DeferredRegister<CreativeModeTab> ABAS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PokeMarket.ID);

    public static final DeferredBlock<BlocoMercado> BALCAO = bloco("balcao", Funcao.BALCAO);
    public static final DeferredBlock<BlocoMercado> ESTOQUE = bloco("estoque", Funcao.ESTOQUE);
    public static final DeferredBlock<BlocoMercado> CAIXA_ENTREGAS = bloco("caixa_entregas", Funcao.CAIXA_ENTREGAS);
    public static final DeferredBlock<BlocoMercado> LIVRO_CAIXA = bloco("livro_caixa", Funcao.LIVRO_CAIXA);
    /** Entram em uso nas versoes 1.1 e 1.3. Por enquanto so avisam isso ao jogador. */
    public static final DeferredBlock<BlocoMercado> VITRINE = bloco("vitrine", Funcao.VITRINE);
    public static final DeferredBlock<BlocoMercado> QUADRO_LEILOES = bloco("quadro_leiloes", Funcao.QUADRO_LEILOES);

    static {
        ABAS.register("geral", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.pokemarket"))
                .icon(() -> BALCAO.asItem().getDefaultInstance())
                .displayItems((params, out) -> {
                    out.accept(BALCAO.get());
                    out.accept(ESTOQUE.get());
                    out.accept(CAIXA_ENTREGAS.get());
                    out.accept(LIVRO_CAIXA.get());
                    out.accept(VITRINE.get());
                    out.accept(QUADRO_LEILOES.get());
                }).build());
    }

    private Registros() {}

    private static DeferredBlock<BlocoMercado> bloco(String nome, Funcao funcao) {
        DeferredBlock<BlocoMercado> b = BLOCOS.registerBlock(nome, p -> new BlocoMercado(p, funcao),
                BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.5F, 6.0F)
                        .sound(SoundType.WOOD).noOcclusion());
        ITENS.registerSimpleBlockItem(b);
        return b;
    }

    public static void registrar(IEventBus modBus) {
        BLOCOS.register(modBus);
        ITENS.register(modBus);
        ABAS.register(modBus);
    }
}
