package com.catastrophic.world;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A wild plant that stands on the soil it likes. There is no item to plant it again, only what it gives. */
final class GroundPlant extends BushBlock {
    private final VoxelShape shape;
    private final Supplier<Item> gives;
    private final TagKey<Block>[] soils;

    @SafeVarargs
    GroundPlant(Properties properties, int high, Supplier<Item> gives, TagKey<Block>... soils) {
        super(properties);
        shape = box(3, 0, 3, 13, high, 13);
        this.gives = gives;
        this.soils = soils;
    }

    @Override
    protected boolean mayPlaceOn(BlockState soil, BlockGetter level, BlockPos pos) {
        for (TagKey<Block> each : soils) if (soil.is(each)) return true;
        return false;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 aside = state.getOffset(level, pos); // Like flowers, none stands quite in the middle.
        return shape.move(aside.x, aside.y, aside.z);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(gives.get());
    }
}
