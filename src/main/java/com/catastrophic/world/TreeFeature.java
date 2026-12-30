package com.catastrophic.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;

/** Puts a plant on trees nearby, in reach or a little above: some below leaves, some beside the bark. */
final class TreeFeature extends Feature<BlockStateConfiguration> {
    /** Blocks to each side, down and up. Never further than the chunks next door. */
    private static final int WIDE = 7, DOWN = 3, UP = 9;
    /** Of each of the two forms. */
    private static final int MOST = 2;

    TreeFeature(Codec<BlockStateConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<BlockStateConfiguration> context) {
        WorldGenLevel level = context.level();
        int hanging = 0, beside = 0;
        for (BlockPos pos : BlockPos.randomBetweenClosed(context.random(), 1500, context.origin().getX() - WIDE, context.origin().getY() - DOWN, context.origin().getZ() - WIDE,
                context.origin().getX() + WIDE, context.origin().getY() + UP, context.origin().getZ() + WIDE)) {
            if (!level.isEmptyBlock(pos)) continue;
            BlockState plant = context.config().state, below = plant.setValue(TreePlant.HANGING, true);
            if (hanging < MOST && below.canSurvive(level, pos)) {
                level.setBlock(pos, below, 2);
                hanging++;
                continue;
            }
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockState state = plant.setValue(HorizontalDirectionalBlock.FACING, way);
                if (beside == MOST || !state.canSurvive(level, pos)) continue;
                level.setBlock(pos, state, 2);
                beside++;
                break;
            }
            if (hanging + beside == 2 * MOST) return true;
        }
        return hanging + beside > 0;
    }
}
