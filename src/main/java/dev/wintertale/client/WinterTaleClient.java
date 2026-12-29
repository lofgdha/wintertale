package dev.wintertale.client;

import dev.wintertale.PartBlock;
import dev.wintertale.PhotoBlock;
import dev.wintertale.Photos;
import dev.wintertale.WinterTale;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only entry point; never loaded on a dedicated server. */
@Mod(value = WinterTale.MODID, dist = Dist.CLIENT)
public class WinterTaleClient {
    public WinterTaleClient(IEventBus modBus) {
        StormSky.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> SkatingClient.tick());
        modBus.addListener((RegisterRenderStateModifiersEvent event) -> event.registerAvatarEntityModifier(new SkatingClient.Pose()));
        PhotoBlock.menu = pos -> Minecraft.getInstance().gui.setScreen(new PhotoScreen(pos));
        modBus.addListener((RegisterClientPayloadHandlersEvent event) ->
                event.register(Photos.Piece.TYPE, (payload, context) -> PhotoTextures.receive(payload)));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> SurprisePhoto.offer());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> PhotoTextures.clear());
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerBlockEntityRenderer(WinterTale.PHOTO_ENTITY.get(), PhotoRenderer::new);
            event.registerEntityRenderer(WinterTale.SNOW_LUMP.get(), SnowLumpRenderer::new);
            event.registerEntityRenderer(WinterTale.SNOW_FRIEND.get(), SnowFriendRenderer::new);
            event.registerEntityRenderer(WinterTale.SLED.get(), SledRenderer::new);
            WinterTale.SNOWMEN.values().forEach(type -> event.registerEntityRenderer(type.get(), SnowmanRenderer::new));
            event.registerEntityRenderer(WinterTale.SNOWMAN_BALL.get(), context -> new PartRenderer<>(context, PartBlock.BALL, 0.4F, true));
            event.registerEntityRenderer(WinterTale.GIANT_BALL.get(), context -> new PartRenderer<>(context, PartBlock.BALL, 1.4F, true));
            event.registerEntityRenderer(WinterTale.SNOWDRIFT.get(), context -> new PartRenderer<>(context, PartBlock.DRIFT, 1.0F, false));
        });
    }
}
