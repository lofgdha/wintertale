package dev.wintertale;

/** The four opponents of the snowball fight. Lengths are in model pixels before scaling. */
public enum SnowmanKind {
    PLAIN(2, 1.0F, 0.23, 20, 0.85F, 0.9F, 1.9F, 6.0F, 16.0F, 18.0F),
    QUICK(1, 0.72F, 0.34, 15, 0.95F, 0.75F, 1.4F, 5.0F, 13.0F, 15.0F),
    BIG(5, 1.35F, 0.17, 26, 0.75F, 1.5F, 2.7F, 8.5F, 17.0F, 20.0F),
    KING(60, 2.1F, 0.18, 24, 0.85F, 2.0F, 4.0F, 8.0F, 17.0F, 20.0F);

    /** Snowballs needed to knock it down. */
    final int hits;
    public final float scale;
    final double speed;
    /** How long it swings before a throw: the time players have to notice it. */
    public final int windUp;
    /** Blocks per tick. A player's own snowball flies at 1.5. */
    final float ballSpeed;
    final float width;
    final float height;
    public final float shoulderX;
    public final float shoulderY;
    public final float neckY;

    SnowmanKind(int hits, float scale, double speed, int windUp, float ballSpeed, float width, float height,
            float shoulderX, float shoulderY, float neckY) {
        this.hits = hits;
        this.scale = scale;
        this.speed = speed;
        this.windUp = windUp;
        this.ballSpeed = ballSpeed;
        this.width = width;
        this.height = height;
        this.shoulderX = shoulderX;
        this.shoulderY = shoulderY;
        this.neckY = neckY;
    }
}
