package com.catastrophic.world;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A wild plant of trees. It hangs from leaves, or grows beside the bark of one kind of trunk and looks away from it. */
final class TreePlant extends HorizontalDirectionalBlock {
    static final BooleanProperty HANGING = BlockStateProperties.HANGING;
    private static final VoxelShape BELOW_LEAVES = box(2, 2, 2, 14, 16, 14);

    private final Supplier<Item> gives;
    private final TagKey<Block> host;

    TreePlant(Properties properties, Supplier<Item> gives, TagKey<Block> host) {
        super(properties);
        this.gives = gives;
        this.host = host;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HANGING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HANGING);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HANGING)) return level.getBlockState(pos.above()).is(BlockTags.LEAVES);
        return level.getBlockState(pos.relative(state.getValue(FACING).getOpposite())).is(host);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(HANGING)) return BELOW_LEAVES;
        return switch (state.getValue(FACING)) {
            case SOUTH -> box(1, 0, 0, 15, 16, 6);
            case EAST -> box(0, 0, 1, 6, 16, 15);
            case WEST -> box(10, 0, 1, 16, 16, 15);
            default -> box(1, 0, 10, 15, 16, 16);
        };
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(gives.get());
    }
}
