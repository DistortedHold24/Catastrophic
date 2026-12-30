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

/** Hangs a plant on trunks nearby, a few at a time, in reach or a little above. */
final class TrunkFeature extends Feature<BlockStateConfiguration> {
    /** Blocks to each side, down and up. Never further than the chunks next door. */
    private static final int WIDE = 7, DOWN = 3, UP = 9;
    private static final int MOST = 4;

    TrunkFeature(Codec<BlockStateConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<BlockStateConfiguration> context) {
        WorldGenLevel level = context.level();
        int hung = 0;
        for (BlockPos pos : BlockPos.randomBetweenClosed(context.random(), 1500, context.origin().getX() - WIDE, context.origin().getY() - DOWN, context.origin().getZ() - WIDE,
                context.origin().getX() + WIDE, context.origin().getY() + UP, context.origin().getZ() + WIDE)) {
            if (!level.isEmptyBlock(pos)) continue;
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockState state = context.config().state.setValue(HorizontalDirectionalBlock.FACING, way);
                if (!state.canSurvive(level, pos)) continue;
                level.setBlock(pos, state, 2);
                if (++hung == MOST) return true;
                break;
            }
        }
        return hung > 0;
    }
}
