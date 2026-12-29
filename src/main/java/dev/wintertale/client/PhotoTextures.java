package dev.wintertale.client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.logging.LogUtils;
import dev.wintertale.Photos;
import dev.wintertale.WinterTale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Photos already received from the server, as textures. */
final class PhotoTextures {
    record Photo(float ratio, List<Identifier> sizes) {
        /** Smaller copies for a distance, or the picture would shimmer. */
        Identifier at(double distance) {
            int level = (int) Math.floor(Math.log(Math.max(1, distance / 2.5)) / Math.log(2));
            return sizes.get(Math.min(level, sizes.size() - 1));
        }
    }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long ASK_AGAIN = 5000;

    private static final Map<String, Photo> READY = new HashMap<>();
    private static final Map<String, Long> ASKED = new HashMap<>();
    private static final Map<String, ByteArrayOutputStream> COMING = new HashMap<>();

    private PhotoTextures() {}

    static @Nullable Photo get(String hash) {
        Photo photo = READY.get(hash);
        if (photo == null && !hash.isEmpty()) {
            long now = Util.getMillis();
            if (now - ASKED.getOrDefault(hash, -ASK_AGAIN) >= ASK_AGAIN) {
                ASKED.put(hash, now);
                ClientPacketDistributor.sendToServer(new Photos.Request(hash));
            }
        }
        return photo;
    }

    static void receive(Photos.Piece piece) {
        if (READY.containsKey(piece.hash()) || piece.total() * (long) Photos.PIECE > Photos.MAX_BYTES) {
            return;
        }
        if (piece.index() == 0) {
            COMING.put(piece.hash(), new ByteArrayOutputStream());
        }
        ByteArrayOutputStream bytes = COMING.get(piece.hash());
        if (bytes == null || bytes.size() != piece.index() * Photos.PIECE) {
            return;
        }
        bytes.writeBytes(piece.data());
        // A long photo on a slow line must not be asked for twice.
        ASKED.put(piece.hash(), Util.getMillis());
        if (piece.index() + 1 == piece.total()) {
            COMING.remove(piece.hash());
            byte[] jpeg = bytes.toByteArray();
            CompletableFuture.supplyAsync(() -> decode(jpeg), Util.backgroundExecutor()).whenCompleteAsync((decoded, error) -> {
                if (error == null) {
                    READY.put(piece.hash(), upload(piece.hash(), decoded));
                } else {
                    LOGGER.warn("Could not show photo {}", piece.hash(), error);
                    ASKED.put(piece.hash(), Long.MAX_VALUE / 2);
                }
            }, Minecraft.getInstance());
        }
    }

    private record Decoded(float ratio, List<NativeImage> images) {}

    private static Decoded decode(byte[] jpeg) {
        try {
            PhotoFile.Levels levels = PhotoFile.levels(jpeg);
            List<NativeImage> images = new ArrayList<>();
            for (byte[] png : levels.pngs()) {
                images.add(NativeImage.read(new ByteArrayInputStream(png)));
            }
            return new Decoded(levels.ratio(), images);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
    }

    private static Photo upload(String hash, Decoded decoded) {
        List<Identifier> sizes = new ArrayList<>();
        for (int i = 0; i < decoded.images().size(); i++) {
            Identifier id = Identifier.fromNamespaceAndPath(WinterTale.MODID, "photo/" + hash + "/" + i);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, decoded.images().get(i)) {
                @Override
                public void upload() {
                    sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                    super.upload();
                }
            });
            sizes.add(id);
        }
        return new Photo(decoded.ratio(), sizes);
    }

    static void clear() {
        READY.values().forEach(photo -> photo.sizes().forEach(Minecraft.getInstance().getTextureManager()::release));
        READY.clear();
        ASKED.clear();
        COMING.clear();
    }
}
