package dev.wintertale;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Never placed: every state is one moving part that the entity renderers borrow. */
public final class PartBlock extends Block {
    public static final int BODY = 0;
    public static final int HEAD = 1;
    public static final int ARM = 2;
    public static final int BALL = 12;
    public static final int DRIFT = 13;
    /** Pieces of the snowman that players build themselves. */
    public static final int LOWER = 14;
    public static final int MIDDLE = 15;
    public static final int BARE_HEAD = 16;
    public static final int FACE = 17;
    public static final int BUTTONS = 18;
    public static final int NOSE = 19;
    public static final int HAT = 20;
    /** One scarf for each of the sixteen dyes. */
    public static final int SCARVES = 21;
    static final IntegerProperty PART = IntegerProperty.create("part", 0, SCARVES + 15);

    PartBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    public static BlockState of(SnowmanKind kind, int piece) {
        return of(kind.ordinal() * 3 + piece);
    }

    public static BlockState of(int part) {
        return WinterTale.PARTS.get().defaultBlockState().setValue(PART, part);
    }
}
