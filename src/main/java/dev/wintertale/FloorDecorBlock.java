package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A decoration that stands on its own, inset from the block edges. */
class FloorDecorBlock extends Block implements Festive {
    private final VoxelShape shape;

    FloorDecorBlock(Properties properties, int inset, int height) {
        super(properties);
        shape = Block.box(inset, 0, inset, 16 - inset, height, 16 - inset);
    }

    @Override
    public int mood(BlockState state) {
        return 3;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }
}
