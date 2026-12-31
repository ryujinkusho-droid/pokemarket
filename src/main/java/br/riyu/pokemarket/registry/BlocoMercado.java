package br.riyu.pokemarket.registry;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.network.Sessoes;
import br.riyu.pokemarket.shops.Contratacao;
import br.riyu.pokemarket.shops.Loja;
import br.riyu.pokemarket.shops.Lojas;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Todos os blocos do mercado: viram para o jogador e abrem algo no servidor quando clicados. */
public class BlocoMercado extends HorizontalDirectionalBlock implements EntityBlock {
    public final Funcao funcao;

    public BlocoMercado(Properties props, Funcao funcao) {
        super(props);
        this.funcao = funcao;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new BlocoMercado(p, funcao));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return funcao.mostruario() ? new MostruarioBlockEntity(pos, estado) : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level mundo, BlockState estado,
                                                                  BlockEntityType<T> tipo) {
        if (mundo.isClientSide || !funcao.mostruario()) return null;
        return (m, p, e, be) -> {
            if (be instanceof MostruarioBlockEntity mostruario) mostruario.tick();
        };
    }

    @Override
    public void setPlacedBy(Level mundo, BlockPos pos, BlockState estado, LivingEntity quem, ItemStack item) {
        super.setPlacedBy(mundo, pos, estado, quem, item);
        if (funcao == Funcao.BALCAO && mundo instanceof ServerLevel sl && quem instanceof Player jogador) {
            Loja loja = Lojas.balcaoColocado(MercadoData.de(sl.getServer()), jogador.getUUID(),
                    sl.dimension().location().toString(), pos);
            jogador.displayClientMessage(loja == null ? Component.translatable("pokemarket.msg.balcao_novo")
                    : Component.translatable("pokemarket.msg.loja_reaberta", loja.nome()), false);
        }
    }

    @Override
    protected void onRemove(BlockState estado, Level mundo, BlockPos pos, BlockState novo, boolean movido) {
        if (funcao == Funcao.BALCAO && !novo.is(this) && mundo instanceof ServerLevel sl) {
            MercadoData.de(sl.getServer()).fecharLoja(sl.dimension().location().toString(), pos);
        }
        super.onRemove(estado, mundo, pos, novo, movido);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack item, BlockState estado, Level mundo, BlockPos pos,
                                              Player jogador, InteractionHand mao, BlockHitResult hit) {
        if (funcao != Funcao.BALCAO || !item.is(Registros.CONTRATO.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (jogador instanceof ServerPlayer sp) Contratacao.usarContrato(sp, pos, estado, item);
        return ItemInteractionResult.sidedSuccess(mundo.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level mundo, BlockPos pos, Player jogador,
                                               BlockHitResult hit) {
        if (jogador instanceof ServerPlayer sp) Sessoes.usarBloco(sp, pos, this);
        return InteractionResult.sidedSuccess(mundo.isClientSide);
    }
}
