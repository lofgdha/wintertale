package dev.wintertale;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Whose hand a skater holds, by entity id, and until which game time the two of them spin. Known to every client. */
public record Duet(int partner, long spinUntil) {
    public static final Duet ALONE = new Duet(-1, 0);
    static final StreamCodec<ByteBuf, Duet> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Duet::partner, ByteBufCodecs.VAR_LONG, Duet::spinUntil, Duet::new);

    public boolean isAlone() {
        return partner < 0;
    }
}
