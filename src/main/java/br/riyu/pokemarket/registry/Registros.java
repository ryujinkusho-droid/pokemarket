package br.riyu.pokemarket.registry;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.shops.Comerciante;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import br.riyu.pokemarket.shops.PlacaBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Registros {
    private static final DeferredRegister.Blocks BLOCOS = DeferredRegister.createBlocks(PokeMarket.ID);
    private static final DeferredRegister.Items ITENS = DeferredRegister.createItems(PokeMarket.ID);
    private static final DeferredRegister<CreativeModeTab> ABAS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PokeMarket.ID);
    private static final DeferredRegister<EntityType<?>> ENTIDADES =
            DeferredRegister.create(Registries.ENTITY_TYPE, PokeMarket.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCOS_ENTIDADE =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PokeMarket.ID);

    public static final DeferredBlock<BlocoMercado> BALCAO = bloco("balcao", Funcao.BALCAO, 0);
    public static final DeferredBlock<BlocoMercado> CAIXA_ENTREGAS = bloco("caixa_entregas", Funcao.CAIXA_ENTREGAS, 0);
    public static final DeferredBlock<BlocoVitrine> VITRINE = BLOCOS.registerBlock("vitrine", BlocoVitrine::new,
            propriedades(11).strength(2.5F, 1200.0F).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<BlocoQuadro> QUADRO_LEILOES = BLOCOS.registerBlock("quadro_leiloes",
            BlocoQuadro::new, propriedades(9).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<PlacaGuilda> PLACA = BLOCOS.registerBlock("placa_guilda", PlacaGuilda::new,
            propriedades(0).strength(1.5F, 1200.0F).noCollission());

    /** Contrata o comerciante: clique com ele em um Balcao. */
    public static final DeferredItem<Item> CONTRATO = ITENS.registerSimpleItem("contrato_comerciante");

    public static final DeferredHolder<EntityType<?>, EntityType<Comerciante>> COMERCIANTE =
            ENTIDADES.register("comerciante", () -> EntityType.Builder.<Comerciante>of(Comerciante::new, MobCategory.MISC)
                    .sized(0.6F, 1.9F).clientTrackingRange(8).build("comerciante"));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MostruarioBlockEntity>> MOSTRUARIO =
            BLOCOS_ENTIDADE.register("mostruario", () -> BlockEntityType.Builder
                    .of(MostruarioBlockEntity::new, VITRINE.get(), QUADRO_LEILOES.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlacaBlockEntity>> PLACA_BE =
            BLOCOS_ENTIDADE.register("placa_guilda", () -> BlockEntityType.Builder
                    .of(PlacaBlockEntity::new, PLACA.get()).build(null));

    static {
        ITENS.registerSimpleBlockItem(VITRINE);
        ITENS.registerSimpleBlockItem(QUADRO_LEILOES);
        ITENS.registerSimpleBlockItem(PLACA);
        // Blocos da 1.0.0 que viraram parte do balcao: em mundos antigos, eles aparecem como balcao.
        for (String antigo : new String[] {"livro_caixa", "estoque"}) {
            BLOCOS.addAlias(PokeMarket.id(antigo), PokeMarket.id("balcao"));
            ITENS.addAlias(PokeMarket.id(antigo), PokeMarket.id("balcao"));
        }
        ABAS.register("geral", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.pokemarket"))
                .icon(() -> BALCAO.asItem().getDefaultInstance())
                .displayItems((params, out) -> {
                    out.accept(BALCAO.get());
                    out.accept(CONTRATO.get());
                    out.accept(VITRINE.get());
                    out.accept(QUADRO_LEILOES.get());
                    out.accept(CAIXA_ENTREGAS.get());
                    out.accept(PLACA.get());
                }).build());
    }

    private Registros() {}

    private static BlockBehaviour.Properties propriedades(int luz) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.5F, 6.0F)
                .sound(SoundType.WOOD).noOcclusion().lightLevel(s -> luz);
    }

    private static DeferredBlock<BlocoMercado> bloco(String nome, Funcao funcao, int luz) {
        DeferredBlock<BlocoMercado> b = BLOCOS.registerBlock(nome, p -> new BlocoMercado(p, funcao), propriedades(luz));
        ITENS.registerSimpleBlockItem(b);
        return b;
    }

    public static void registrar(IEventBus modBus) {
        BLOCOS.register(modBus);
        ITENS.register(modBus);
        ABAS.register(modBus);
        ENTIDADES.register(modBus);
        BLOCOS_ENTIDADE.register(modBus);
        modBus.addListener(Registros::atributos);
    }

    private static void atributos(EntityAttributeCreationEvent evento) {
        evento.put(COMERCIANTE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1).build());
    }
}
