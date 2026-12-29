package dev.wintertale.client;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import com.mojang.logging.LogUtils;
import dev.wintertale.Photos;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.slf4j.Logger;

/** Chooses a photo for a painting: with the system file dialog or by dropping a file on the window. */
final class PhotoScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int WIDTH = 220;
    private static final int GAP = 24;
    /** Lets the automatic test skip the dialog. */
    private static final @Nullable String TEST_FILE = System.getProperty("wintertale.photo");

    private final BlockPos pos;
    private final boolean calendar;
    private Component status;
    private boolean busy;

    PhotoScreen(BlockPos pos, boolean calendar) {
        super(Component.literal(calendar ? "Фото для последнего окошка" : "Фото на картине"));
        this.pos = pos;
        this.calendar = calendar;
        this.status = Component.literal(calendar ? "Картина с этим фото выпадет из 12-го окошка. До тех пор его никто не увидит."
                : "Выберите JPG или PNG либо перетащите файл прямо в окно игры. Фото увидят все на сервере.");
    }

    @Override
    protected void init() {
        int left = (width - WIDTH) / 2;
        int top = height / 2 - 62;
        text(title.copy().withStyle(ChatFormatting.BOLD), top);
        text(status, top + 16);
        Button choose = Button.builder(Component.literal("Выбрать файл..."), button -> choose()).bounds(left, top + 60, WIDTH, 20).build();
        Button remove = Button.builder(Component.literal("Убрать фото"), button -> {
            ClientPacketDistributor.sendToServer(new Photos.Upload(pos, 0, 0, new byte[0]));
            onClose();
        }).bounds(left, top + 60 + GAP, WIDTH, 20).build();
        choose.active = !busy;
        remove.active = !busy;
        addRenderableWidget(choose);
        addRenderableWidget(remove);
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose()).bounds(left, top + 60 + GAP * 2, WIDTH, 20).build());
    }

    private void text(Component message, int y) {
        MultiLineTextWidget widget = new MultiLineTextWidget(message, font).setMaxWidth(WIDTH + 60).setCentered(true);
        widget.setPosition((width - widget.getWidth()) / 2, y);
        addRenderableOnly(widget);
    }

    private void show(String text, ChatFormatting color, boolean working) {
        status = Component.literal(text).withStyle(color);
        busy = working;
        rebuildWidgets();
    }

    private void choose() {
        if (TEST_FILE != null) {
            load(Path.of(TEST_FILE));
            return;
        }
        show("Окно выбора файла открыто. Если его не видно, нажмите F11 или Alt+Tab.", ChatFormatting.YELLOW, true);
        if (Util.getPlatform() == Util.OS.OSX) {
            // macOS allows dialogs only on the main thread.
            chosen(ask());
        } else {
            // Elsewhere the game keeps running, or a server would drop the player.
            Thread thread = new Thread(() -> {
                String path = ask();
                minecraft.execute(() -> chosen(path));
            }, "Winter Tale file dialog");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private static @Nullable String ask() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(3);
            filters.put(stack.UTF8("*.jpg")).put(stack.UTF8("*.jpeg")).put(stack.UTF8("*.png")).flip();
            return TinyFileDialogs.tinyfd_openFileDialog("Фото для картины", "", filters, "JPG, PNG", false);
        } catch (Throwable e) {
            LOGGER.warn("No file dialog", e);
            return null;
        }
    }

    private void chosen(@Nullable String path) {
        if (path == null) {
            show("Файл не выбран. Можно ещё перетащить фото прямо в окно игры.", ChatFormatting.YELLOW, false);
        } else {
            load(Path.of(path));
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (!busy && !files.isEmpty()) {
            load(files.getFirst());
        }
    }

    private void load(Path file) {
        show("Готовлю фото...", ChatFormatting.YELLOW, true);
        CompletableFuture.supplyAsync(() -> {
            try {
                return PhotoFile.prepare(file, Photos.MAX_BYTES);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor()).whenCompleteAsync((photo, error) -> {
            if (error != null) {
                LOGGER.warn("Could not load {}", file, error);
                String reason = error.getCause() == null ? null : error.getCause().getMessage();
                boolean heic = file.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".heic");
                show(heic ? "Формат HEIC не подходит, сохраните фото как JPG" : reason == null ? "Не получилось открыть картинку" : reason,
                        ChatFormatting.RED, false);
            } else if (minecraft.getConnection() != null) {
                int total = Photos.pieces(photo);
                for (int i = 0; i < total; i++) {
                    ClientPacketDistributor.sendToServer(new Photos.Upload(pos, i, total, Photos.piece(photo, i)));
                }
                if (minecraft.gui.screen() == this) {
                    onClose();
                }
            }
        }, minecraft);
    }

    /** A paused single-player world would not receive the photo. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
