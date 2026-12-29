package dev.wintertale;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** A painting for a photo of the player's own. A click opens the menu where the photo is chosen. */
public final class PhotoBlock extends WallDecorBlock implements EntityBlock {
    /** With a photo the painting is drawn by a renderer, without one by an ordinary model. */
    static final BooleanProperty FILLED = BooleanProperty.create("filled");

    /** Opens the menu; set by the client. The flag tells the calendar from a painting. */
    public static BiConsumer<BlockPos, Boolean> menu = (pos, calendar) -> {};

    /** Remembers only the hash; the picture itself is kept by {@link Photos}. */
    public static final class Picture extends BlockEntity {
        private String photo = "";

        Picture(BlockPos pos, BlockState state) {
            super(WinterTale.PHOTO_ENTITY.get(), pos, state);
        }

        public String photo() {
            return photo;
        }

        public Direction facing() {
            return getBlockState().getValue(FACING);
        }

        void setPhoto(String hash) {
            photo = hash;
            setChanged();
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putString("photo", photo);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            photo = input.getStringOr("photo", "");
        }

        @Override
        protected void applyImplicitComponents(DataComponentGetter components) {
            super.applyImplicitComponents(components);
            photo = components.getOrDefault(WinterTale.PHOTO.get(), "");
        }

        @Override
        protected void collectImplicitComponents(DataComponentMap.Builder builder) {
            super.collectImplicitComponents(builder);
            if (!photo.isEmpty()) {
                builder.set(WinterTale.PHOTO.get(), photo);
            }
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveCustomOnly(registries);
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }

    PhotoBlock(Properties properties) {
        super(properties, 0, 0, 16, 16);
        registerDefaultState(defaultBlockState().setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FILLED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(FILLED, context.getItemInHand().has(WinterTale.PHOTO.get()));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Picture(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            menu.accept(pos, false);
        }
        return InteractionResult.SUCCESS;
    }
}
