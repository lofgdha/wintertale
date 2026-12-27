package dev.wintertale;

import java.util.function.Supplier;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Festive food that also gives an effect. */
final class TreatItem extends Item {
    private final Supplier<MobEffectInstance> effect;

    TreatItem(Properties properties, Supplier<MobEffectInstance> effect) {
        super(properties);
        this.effect = effect;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            entity.addEffect(effect.get());
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
