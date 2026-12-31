package br.riyu.pokemarket.registry;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.shops.Brasoes;
import br.riyu.pokemarket.shops.PlacaBlockEntity;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Vai na parede e mostra o brasao da loja mais proxima de quem a colocou. */
public class PlacaGuilda extends HorizontalDirectionalBlock implements EntityBlock {
    private static final Map<Direction, VoxelShape> FORMAS = Map.of(
            Direction.NORTH, Block.box(1, 0, 14, 15, 16, 16), Direction.SOUTH, Block.box(1, 0, 0, 15, 16, 2),
            Direction.WEST, Block.box(14, 0, 1, 16, 16, 15), Direction.EAST, Block.box(0, 0, 1, 2, 16, 15));

    public PlacaGuilda(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(PlacaGuilda::new);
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
    protected VoxelShape getShape(BlockState estado, BlockGetter mundo, BlockPos pos, CollisionContext ctx) {
        return FORMAS.get(estado.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new PlacaBlockEntity(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level mundo, BlockState estado,
                                                                  BlockEntityType<T> tipo) {
        if (mundo.isClientSide) return null;
        return (m, p, e, be) -> {
            if (be instanceof PlacaBlockEntity placa) placa.tick();
        };
    }

    @Override
    public void setPlacedBy(Level mundo, BlockPos pos, BlockState estado, LivingEntity quem, ItemStack item) {
        super.setPlacedBy(mundo, pos, estado, quem, item);
        if (mundo instanceof ServerLevel sl && quem instanceof Player jogador
                && sl.getBlockEntity(pos) instanceof PlacaBlockEntity placa) {
            placa.ligar(jogador.getUUID(), MercadoData.de(sl.getServer()).lojaPerto(jogador.getUUID(),
                    sl.dimension().location().toString(), pos));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level mundo, BlockPos pos, Player jogador,
                                               BlockHitResult hit) {
        if (jogador instanceof ServerPlayer sp && mundo.getBlockEntity(pos) instanceof PlacaBlockEntity placa) {
            Brasoes.abrir(sp, placa.loja(sp.serverLevel()), pos);
        }
        return InteractionResult.sidedSuccess(mundo.isClientSide);
    }
}
