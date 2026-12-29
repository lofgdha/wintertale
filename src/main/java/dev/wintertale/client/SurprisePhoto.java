package dev.wintertale.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Stream;

import com.mojang.logging.LogUtils;
import dev.wintertale.Photos;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The photo for the calendar's last window lies as a file in the config folder of whoever prepares the surprise and is
 * handed to the server on joining a world. Nothing in the game mentions it, so nobody else learns of it.
 */
final class SurprisePhoto {
    /** Windows hides extensions, so whatever follows the name is accepted. */
    private static final String NAME = "wintertale-photo";
    private static final Logger LOGGER = LogUtils.getLogger();

    private SurprisePhoto() {}

    static void offer() {
        CompletableFuture.supplyAsync(() -> {
            try {
                Path file = find();
                return file == null ? null : PhotoFile.prepare(file, Photos.MAX_BYTES);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor()).whenCompleteAsync((photo, error) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (error != null) {
                LOGGER.warn("Could not read {}", NAME, error);
                if (minecraft.player != null) {
                    minecraft.player.sendSystemMessage(Component.literal("Зимняя сказка: файл не подошёл, нужен JPG или PNG"));
                }
            } else if (photo != null && minecraft.getConnection() != null) {
                send(photo, true, BlockPos.ZERO);
            }
        }, Minecraft.getInstance());
    }

    static void send(byte[] photo, boolean surprise, BlockPos pos) {
        int total = Photos.pieces(photo);
        for (int i = 0; i < total; i++) {
            ClientPacketDistributor.sendToServer(new Photos.Upload(surprise, pos, i, total, Photos.piece(photo, i)));
        }
    }

    private static @Nullable Path find() throws IOException {
        try (Stream<Path> files = Files.list(FMLPaths.CONFIGDIR.get())) {
            return files.filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().toLowerCase(Locale.ROOT).startsWith(NAME)).sorted().findFirst().orElse(null);
        }
    }
}
