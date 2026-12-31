package br.riyu.pokemarket.registry;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** So decoracao: vai na parede e troca de emblema ao clicar. */
public class PlacaGuilda extends HorizontalDirectionalBlock {
    public static final EnumProperty<Emblema> EMBLEMA = EnumProperty.create("emblema", Emblema.class);
    private static final Map<Direction, VoxelShape> FORMAS = Map.of(
            Direction.NORTH, Block.box(2, 1, 14, 14, 16, 16), Direction.SOUTH, Block.box(2, 1, 0, 14, 16, 2),
            Direction.WEST, Block.box(14, 1, 2, 16, 16, 14), Direction.EAST, Block.box(0, 1, 2, 2, 16, 14));

    public PlacaGuilda(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(EMBLEMA, Emblema.GUILDA));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(PlacaGuilda::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, EMBLEMA);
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
    protected InteractionResult useWithoutItem(BlockState estado, Level mundo, BlockPos pos, Player jogador,
                                               BlockHitResult hit) {
        if (!jogador.mayBuild()) return InteractionResult.PASS;
        if (!mundo.isClientSide) {
            BlockState novo = estado.cycle(EMBLEMA);
            mundo.setBlock(pos, novo, Block.UPDATE_ALL);
            jogador.displayClientMessage(Component.translatable(
                    "pokemarket.emblema." + novo.getValue(EMBLEMA).getSerializedName()), true);
        }
        return InteractionResult.sidedSuccess(mundo.isClientSide);
    }
}
