package br.riyu.pokemarket.registry;

import br.riyu.pokemarket.network.Sessoes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Todos os blocos do mercado: viram para o jogador e abrem algo no servidor quando clicados. */
public class BlocoMercado extends HorizontalDirectionalBlock {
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
    protected InteractionResult useWithoutItem(BlockState estado, Level mundo, BlockPos pos, Player jogador,
                                               BlockHitResult hit) {
        if (jogador instanceof ServerPlayer sp) Sessoes.usarBloco(sp, pos, this);
        return InteractionResult.sidedSuccess(mundo.isClientSide);
    }
}
