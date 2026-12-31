package br.riyu.pokemarket.registry;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.network.Sessoes;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import br.riyu.pokemarket.shops.Vitrines;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Vitrine de 2 blocos de altura. Os dados ficam so na metade de baixo; clicar em qualquer metade da no mesmo, e
 * tirar uma tira a outra.
 */
public class BlocoVitrine extends BlocoMercado {
    public static final EnumProperty<DoubleBlockHalf> METADE = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public BlocoVitrine(Properties props) {
        super(props, Funcao.VITRINE);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(METADE, DoubleBlockHalf.LOWER));
    }

    public static BlockPos base(BlockState estado, BlockPos pos) {
        return estado.getValue(METADE) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(BlocoVitrine::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(METADE);
    }

    /** So coloca se houver lugar para as duas metades. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos cima = ctx.getClickedPos().above();
        if (cima.getY() >= ctx.getLevel().getMaxBuildHeight() || !ctx.getLevel().getBlockState(cima).canBeReplaced(ctx)) {
            return null;
        }
        if (ctx.getPlayer() instanceof ServerPlayer sp && !Vitrines.podeColocar(MercadoData.de(sp.server),
                sp.getUUID(), Vitrines.maximo())) {
            Sessoes.limiteAtingido(sp);
            // O cliente ja mostrou o bloco colocado e o item gasto; isto devolve o item na tela.
            sp.containerMenu.sendAllDataToRemote();
            return null;
        }
        return super.getStateForPlacement(ctx);
    }

    @Override
    public void setPlacedBy(Level mundo, BlockPos pos, BlockState estado, LivingEntity quem, ItemStack item) {
        mundo.setBlock(pos.above(), estado.setValue(METADE, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        if (!mundo.isClientSide && quem instanceof Player jogador
                && mundo.getBlockEntity(pos) instanceof MostruarioBlockEntity mostruario) {
            mostruario.definirDono(jogador.getUUID(), jogador.getGameProfile().getName());
            mostruario.registrar();
        }
    }

    /** O registro fica guardado com os produtos e volta quando o dono colocar outra vitrine. */
    @Override
    protected void onRemove(BlockState estado, Level mundo, BlockPos pos, BlockState novo, boolean movido) {
        if (!novo.is(this) && mundo instanceof ServerLevel sl
                && mundo.getBlockEntity(pos) instanceof MostruarioBlockEntity mostruario) {
            Vitrines.guardar(MercadoData.de(sl.getServer()), mostruario.vitrine(),
                    sl.dimension().location().toString(), pos);
        }
        super.onRemove(estado, mundo, pos, novo, movido);
    }

    /** Se a outra metade sumiu, por qualquer motivo, esta tambem some. */
    @Override
    protected BlockState updateShape(BlockState estado, Direction lado, BlockState vizinho, LevelAccessor mundo,
                                     BlockPos pos, BlockPos posVizinho) {
        DoubleBlockHalf metade = estado.getValue(METADE);
        if (lado == (metade == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)
                && !(vizinho.is(this) && vizinho.getValue(METADE) != metade)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(estado, lado, vizinho, mundo, pos, posVizinho);
    }

    /** No criativo, quebrar a parte de cima nao pode soltar o item da parte de baixo. */
    @Override
    public BlockState playerWillDestroy(Level mundo, BlockPos pos, BlockState estado, Player jogador) {
        BlockPos base = base(estado, pos);
        if (!mundo.isClientSide && jogador.isCreative() && !base.equals(pos) && mundo.getBlockState(base).is(this)) {
            mundo.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(mundo, pos, estado, jogador);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return estado.getValue(METADE) == DoubleBlockHalf.LOWER ? new MostruarioBlockEntity(pos, estado) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level mundo, BlockPos pos, Player jogador,
                                               BlockHitResult hit) {
        if (jogador instanceof ServerPlayer sp) Sessoes.usarBloco(sp, base(estado, pos), this);
        return InteractionResult.sidedSuccess(mundo.isClientSide);
    }
}
