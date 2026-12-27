package dev.wintertale;

import net.minecraft.world.level.block.state.BlockState;

/** A decoration that adds to the mood of a nearby tree star. */
interface Festive {
    int mood(BlockState state);

    /** The most one kind of decoration can give around a star, so variety matters. */
    default int moodLimit() {
        return 12;
    }
}
