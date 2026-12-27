package dev.wintertale.client;

import dev.wintertale.WinterTale;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only entry point; never loaded on a dedicated server. */
@Mod(value = WinterTale.MODID, dist = Dist.CLIENT)
public class WinterTaleClient {
    public WinterTaleClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(WinterTale.SLED.get(), SledRenderer::new));
    }
}
