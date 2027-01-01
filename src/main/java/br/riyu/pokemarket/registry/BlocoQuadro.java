package br.riyu.pokemarket.registry;

import br.riyu.pokemarket.network.Sessoes;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Quadro de Leiloes de 2x2 blocos. A base, com os dados e o item solto, e a parte de baixo a esquerda de quem olha.
 * Clicar em qualquer parte da no mesmo, e tirar uma tira todas.
 */
public class BlocoQuadro extends BlocoMercado {
    public static final EnumProperty<DoubleBlockHalf> METADE = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Parte a direita de quem olha de frente. */
    public static final BooleanProperty DIREITA = BooleanProperty.create("direita");

    private static final VoxelShape NORTE_SUL = Block.box(0, 0, 5, 16, 16, 12);
    private static final VoxelShape LESTE_OESTE = Block.box(5, 0, 0, 12, 16, 16);

    public BlocoQuadro(Properties props) {
        super(props, Funcao.QUADRO_LEILOES);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(METADE, DoubleBlockHalf.LOWER).setValue(DIREITA, false));
    }

    /** Para que lado fica a parte direita. */
    private static Direction lado(BlockState estado) {
        return estado.getValue(FACING).getCounterClockWise();
    }

    private static boolean ehBase(BlockState estado) {
        return estado.getValue(METADE) == DoubleBlockHalf.LOWER && !estado.getValue(DIREITA);
    }

    public static BlockPos base(BlockState estado, BlockPos pos) {
        BlockPos p = estado.getValue(METADE) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        return estado.getValue(DIREITA) ? p.relative(lado(estado).getOpposite()) : p;
    }

    /** As 4 partes, com a base primeiro. */
    private static BlockState parte(BlockState estado, int i) {
        return estado.setValue(DIREITA, i % 2 == 1).setValue(METADE, i < 2 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
    }

    private static BlockPos lugar(BlockState estado, BlockPos base, int i) {
        BlockPos p = i % 2 == 1 ? base.relative(lado(estado)) : base;
        return i < 2 ? p : p.above();
    }

    private static void colocarResto(Level mundo, BlockPos base, BlockState estado) {
        for (int i = 0; i < 4; i++) {
            BlockPos p = lugar(estado, base, i);
            if (!mundo.getBlockState(p).is(estado.getBlock())) mundo.setBlock(p, parte(estado, i), Block.UPDATE_ALL);
        }
    }

    /** Quadro de antes da 1.5, que tinha 1 bloco: cresce se houver lugar; senao, cai como item. */
    public static void crescer(Level mundo, BlockPos base, BlockState estado) {
        boolean completo = true;
        boolean cabe = !mundo.isOutsideBuildHeight(base.above());
        for (int i = 1; i < 4; i++) {
            BlockPos p = lugar(estado, base, i);
            if (!mundo.isLoaded(p)) return;
            BlockState la = mundo.getBlockState(p);
            if (la.equals(parte(estado, i))) continue;
            completo = false;
            cabe &= la.canBeReplaced();
        }
        if (completo) return;
        if (cabe) colocarResto(mundo, base, estado);
        else mundo.destroyBlock(base, true);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(BlocoQuadro::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(METADE, DIREITA);
    }

    @Override
    protected VoxelShape getShape(BlockState estado, BlockGetter mundo, BlockPos pos, CollisionContext ctx) {
        return estado.getValue(FACING).getAxis() == Direction.Axis.Z ? NORTE_SUL : LESTE_OESTE;
    }

    /** O bloco clicado vira a parte esquerda; se nao couber a direita dele, vira a direita. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState estado = super.getStateForPlacement(ctx);
        BlockPos pos = ctx.getClickedPos();
        if (cabe(ctx, estado, pos)) return estado;
        BlockState direita = estado.setValue(DIREITA, true);
        return cabe(ctx, estado, base(direita, pos)) ? direita : null;
    }

    private static boolean cabe(BlockPlaceContext ctx, BlockState estado, BlockPos base) {
        if (ctx.getLevel().isOutsideBuildHeight(base.above())) return false;
        for (int i = 0; i < 4; i++) {
            if (!ctx.getLevel().getBlockState(lugar(estado, base, i)).canBeReplaced(ctx)) return false;
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level mundo, BlockPos pos, BlockState estado, LivingEntity quem, ItemStack item) {
        colocarResto(mundo, base(estado, pos), estado);
    }

    /** Se uma parte vizinha sumiu, por qualquer motivo, esta tambem some. */
    @Override
    protected BlockState updateShape(BlockState estado, Direction direcao, BlockState vizinho, LevelAccessor mundo,
                                     BlockPos pos, BlockPos posVizinho) {
        boolean baixo = estado.getValue(METADE) == DoubleBlockHalf.LOWER;
        Direction outroLado = estado.getValue(DIREITA) ? lado(estado).getOpposite() : lado(estado);
        BlockState esperado = null;
        if (direcao == (baixo ? Direction.UP : Direction.DOWN)) {
            esperado = estado.setValue(METADE, baixo ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
        } else if (direcao == outroLado) {
            esperado = estado.setValue(DIREITA, !estado.getValue(DIREITA));
        }
        if (esperado != null && !vizinho.equals(esperado)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(estado, direcao, vizinho, mundo, pos, posVizinho);
    }

    /** No criativo, quebrar outra parte nao pode soltar o item da base. */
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
        return ehBase(estado) ? new MostruarioBlockEntity(pos, estado) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level mundo, BlockPos pos, Player jogador,
                                               BlockHitResult hit) {
        if (jogador instanceof ServerPlayer sp) Sessoes.usarBloco(sp, base(estado, pos), this);
        return InteractionResult.sidedSuccess(mundo.isClientSide);
    }
}
