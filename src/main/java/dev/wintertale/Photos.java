package dev.wintertale;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import com.mojang.logging.LogUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/** Photos of the paintings. The server keeps them in the world folder under the hash of their content and hands them out on request. */
public final class Photos {
    /** A serverbound packet may not exceed 32 KiB. */
    public static final int PIECE = 30000;
    public static final int MAX_BYTES = 16 * PIECE;
    private static final int MAX_PIECES = MAX_BYTES / PIECE;
    private static final double REACH = 12;
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{40}");
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<UUID, ByteArrayOutputStream> UPLOADS = new HashMap<>();

    /**
     * A piece of a new photo for the painting at this position; no pieces at all remove the photo.
     * A surprise goes behind the last window of the calendar instead, and the position means nothing.
     */
    public record Upload(boolean surprise, BlockPos pos, int index, int total, byte[] data) implements CustomPacketPayload {
        static final Type<Upload> TYPE = new Type<>(id("photo_upload"));
        static final StreamCodec<ByteBuf, Upload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Upload::surprise, BlockPos.STREAM_CODEC, Upload::pos,
                ByteBufCodecs.VAR_INT, Upload::index, ByteBufCodecs.VAR_INT, Upload::total, ByteBufCodecs.byteArray(PIECE), Upload::data, Upload::new);

        @Override
        public Type<Upload> type() {
            return TYPE;
        }
    }

    public record Request(String hash) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(id("photo_request"));
        static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(40), Request::hash, Request::new);

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    public record Piece(String hash, int index, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<Piece> TYPE = new Type<>(id("photo_piece"));
        static final StreamCodec<ByteBuf, Piece> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(40), Piece::hash,
                ByteBufCodecs.VAR_INT, Piece::index, ByteBufCodecs.VAR_INT, Piece::total, ByteBufCodecs.byteArray(PIECE), Piece::data, Piece::new);

        @Override
        public Type<Piece> type() {
            return TYPE;
        }
    }

    private Photos() {}

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WinterTale.MODID, path);
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2")
                .playToServer(Upload.TYPE, Upload.CODEC, (payload, context) -> receive((ServerPlayer) context.player(), payload))
                .playToServer(Request.TYPE, Request.CODEC, (payload, context) -> send((ServerPlayer) context.player(), payload.hash()))
                .playToClient(Piece.TYPE, Piece.CODEC);
    }

    static void clear() {
        UPLOADS.clear();
    }

    private static void receive(ServerPlayer player, Upload upload) {
        if (upload.total() == 0) {
            apply(player, upload.pos(), "");
            return;
        }
        if (upload.index() == 0) {
            UPLOADS.put(player.getUUID(), new ByteArrayOutputStream());
        }
        ByteArrayOutputStream bytes = UPLOADS.get(player.getUUID());
        if (bytes == null || upload.total() < 0 || upload.total() > MAX_PIECES || bytes.size() != upload.index() * PIECE) {
            UPLOADS.remove(player.getUUID());
            return;
        }
        bytes.writeBytes(upload.data());
        if (upload.index() + 1 < upload.total()) {
            return;
        }
        UPLOADS.remove(player.getUUID());
        byte[] photo = bytes.toByteArray();
        if (photo.length < 4 || (photo[0] & 255) != 0xFF || (photo[1] & 255) != 0xD8
                || !upload.surprise() && !canChange(player, upload.pos())) {
            return;
        }
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(photo));
            Path file = file(player.level().getServer(), hash);
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.write(file, photo);
            }
            if (upload.surprise()) {
                hide(player, hash);
            } else {
                apply(player, upload.pos(), hash);
            }
        } catch (IOException | NoSuchAlgorithmException e) {
            LOGGER.error("Could not keep a photo", e);
            Messages.overlay(player, Component.literal("Сервер не смог сохранить фото").withStyle(ChatFormatting.RED));
        }
    }

    private static boolean canChange(ServerPlayer player, BlockPos pos) {
        return player.mayBuild() && player.blockPosition().closerThan(pos, REACH) && player.level().isLoaded(pos);
    }

    private static void apply(ServerPlayer player, BlockPos pos, String hash) {
        if (!canChange(player, pos)) {
            return;
        }
        ServerLevel level = player.level();
        BlockState state = level.getBlockState(pos);
        if (level.getBlockEntity(pos) instanceof PhotoBlock.Picture picture) {
            picture.setPhoto(hash);
            level.setBlockAndUpdate(pos, state.setValue(PhotoBlock.FILLED, !hash.isEmpty()));
            level.sendBlockUpdated(pos, state, level.getBlockState(pos), 3);
            Messages.overlay(player, Component.literal(hash.isEmpty() ? "Фото убрано" : "Фото на картине!").withStyle(ChatFormatting.GREEN));
        }
    }

    /** The words say nothing of the calendar: somebody may be looking at the screen. */
    private static void hide(ServerPlayer player, String hash) {
        ServerLevel overworld = player.level().getServer().overworld();
        if (!hash.equals(overworld.getData(WinterTale.PHOTO_READY.get()))) {
            overworld.setData(WinterTale.PHOTO_READY.get(), hash);
            Messages.chat(player, Component.literal("Зимняя сказка: всё готово").withStyle(ChatFormatting.GRAY));
        }
    }

    private static void send(ServerPlayer player, String hash) {
        if (!HASH.matcher(hash).matches()) {
            return;
        }
        Path file = file(player.level().getServer(), hash);
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            byte[] photo = Files.readAllBytes(file);
            int total = pieces(photo);
            for (int i = 0; i < total; i++) {
                PacketDistributor.sendToPlayer(player, new Piece(hash, i, total, piece(photo, i)));
            }
        } catch (IOException e) {
            LOGGER.error("Could not read photo {}", hash, e);
        }
    }

    private static Path file(MinecraftServer server, String hash) {
        return server.getWorldPath(LevelResource.ROOT).resolve("wintertale_photos").resolve(hash + ".jpg");
    }

    public static int pieces(byte[] photo) {
        return (photo.length + PIECE - 1) / PIECE;
    }

    public static byte[] piece(byte[] photo, int index) {
        return Arrays.copyOfRange(photo, index * PIECE, Math.min(photo.length, (index + 1) * PIECE));
    }
}
