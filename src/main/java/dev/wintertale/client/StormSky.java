package dev.wintertale.client;

import dev.wintertale.SnowmanEntity;
import dev.wintertale.SnowmanKind;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Heavy clouds while the Snow King is around. Only the picture changes, the weather of the world does not. */
final class StormSky {
    private static final float STEP = 1 / 60F;
    private static final float SKY_RED = 0.33F;
    private static final float SKY_GREEN = 0.38F;
    private static final float SKY_BLUE = 0.45F;
    /** Clouds are a little lighter than the sky, or they would vanish in it. */
    private static final float CLOUD = 1.25F;

    private static float gloom;
    private static float gloomBefore;

    private StormSky() {}

    static void register(IEventBus gameBus) {
        gameBus.addListener((ClientTickEvent.Post event) -> tick());
        gameBus.addListener(StormSky::onExtract);
        gameBus.addListener(StormSky::onFogColor);
    }

    private static void tick() {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            gloom = 0;
            gloomBefore = 0;
            return;
        }
        boolean king = false;
        for (Entity entity : level.entitiesForRendering()) {
            king |= entity instanceof SnowmanEntity snowman && snowman.kind() == SnowmanKind.KING && snowman.act() != SnowmanEntity.Act.MELT;
        }
        gloomBefore = gloom;
        gloom = Mth.clamp(gloom + (king ? STEP : -STEP), 0, 1);
    }

    private static float gloom(float partialTick) {
        return Mth.lerp(partialTick, gloomBefore, gloom);
    }

    private static void onExtract(ExtractLevelRenderStateEvent event) {
        float amount = gloom(event.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (amount > 0) {
            var state = event.getRenderState();
            state.cloudColor = blend(state.cloudColor, amount, CLOUD);
            state.skyRenderState.skyColor = blend(state.skyRenderState.skyColor, amount, 1);
            // The sun, the moon and the stars hide behind the clouds.
            state.skyRenderState.rainBrightness *= 1 - amount;
            state.skyRenderState.starBrightness *= 1 - amount;
        }
    }

    private static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float amount = gloom((float) event.getPartialTick());
        if (amount > 0) {
            float light = Math.max(event.getRed(), Math.max(event.getGreen(), event.getBlue()));
            event.setRed(Mth.lerp(amount, event.getRed(), SKY_RED * light));
            event.setGreen(Mth.lerp(amount, event.getGreen(), SKY_GREEN * light));
            event.setBlue(Mth.lerp(amount, event.getBlue(), SKY_BLUE * light));
        }
    }

    /** Towards storm grey, as bright as the original colour allows, so nights stay dark. */
    private static int blend(int color, float amount, float strength) {
        float red = (color >> 16 & 255) / 255F;
        float green = (color >> 8 & 255) / 255F;
        float blue = (color & 255) / 255F;
        float light = Math.max(red, Math.max(green, blue)) * strength;
        return color & 0xFF000000 | channel(red, SKY_RED * light, amount) << 16
                | channel(green, SKY_GREEN * light, amount) << 8 | channel(blue, SKY_BLUE * light, amount);
    }

    private static int channel(float from, float to, float amount) {
        return Mth.clamp(Math.round(Mth.lerp(amount, from, to) * 255), 0, 255);
    }
}
