package dev.wintertale;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What is inside a gift, who wrapped it and the note. The contents are never sent to clients, so no peeking. */
final class GiftBlockEntity extends BlockEntity {
    private ItemStack content = ItemStack.EMPTY;
    private String giver = "";
    private String giverName = "";
    private String note = "";

    GiftBlockEntity(BlockPos pos, BlockState state) {
        super(WinterTale.GIFT_ENTITY.get(), pos, state);
    }

    boolean isEmpty() {
        return content.isEmpty();
    }

    boolean isGiver(Player player) {
        return giver.equals(player.getUUID().toString());
    }

    String giverName() {
        return giverName;
    }

    String note() {
        return note;
    }

    void wrap(ItemStack stack, Player player) {
        wrap(stack, player.getUUID().toString(), player.getName().getString());
    }

    void wrap(ItemStack stack, String giverId, String name) {
        content = stack;
        giver = giverId;
        giverName = name;
        setChanged();
    }

    void setNote(String text) {
        note = text;
        setChanged();
    }

    ItemStack take() {
        ItemStack taken = content;
        content = ItemStack.EMPTY;
        setChanged();
        return taken;
    }

    /** Breaking the box must not destroy what is inside. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !content.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), take());
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!content.isEmpty()) {
            output.store("content", ItemStack.CODEC, content);
        }
        output.putString("giver", giver);
        output.putString("giver_name", giverName);
        output.putString("note", note);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        content = input.read("content", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        giver = input.getStringOr("giver", "");
        giverName = input.getStringOr("giver_name", "");
        note = input.getStringOr("note", "");
    }
}
