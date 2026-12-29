package dev.wintertale;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

@Mod(WinterTale.MODID)
public class WinterTale {
    public static final String MODID = "wintertale";

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(MODID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);

    /** Advent calendar progress of a player. */
    static final Supplier<AttachmentType<Integer>> WINDOWS_OPENED = ATTACHMENTS.register("windows_opened",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("value")).copyOnDeath().build());
    /** The game day on which the player opened the latest window. */
    static final Supplier<AttachmentType<Long>> WINDOW_DAY = ATTACHMENTS.register("window_day",
            () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG.fieldOf("value")).copyOnDeath().build());
    /** Whether the calendar has already given its only painting; kept in the overworld. */
    static final Supplier<AttachmentType<Duet>> DUET = ATTACHMENTS.register("duet",
            () -> AttachmentType.builder(() -> Duet.ALONE).sync(Duet.CODEC).build());
    static final Supplier<AttachmentType<String>> PHOTO_READY = ATTACHMENTS.register("photo_ready",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING.fieldOf("value")).build());
    static final Supplier<AttachmentType<Boolean>> PHOTO_GIVEN = ATTACHMENTS.register("photo_given",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("value")).build());
    /** Game time of the last visit of Ded Moroz to a level. */
    static final Supplier<AttachmentType<Long>> LAST_VISIT = ATTACHMENTS.register("last_visit",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("value")).build());

    /** Creative tab order. */
    private static final List<DeferredBlock<? extends Block>> ALL = new ArrayList<>();

    static {
        for (String color : List.of("red", "gold", "blue", "green", "silver", "purple")) {
            block("ornament_" + color, OrnamentBlock::new, 3, SoundType.GLASS);
        }
        block("garland_color", GarlandBlock::new, 11, SoundType.LANTERN);
    }

    static final DeferredBlock<GarlandBlock> GARLAND_WARM = block("garland_warm", GarlandBlock::new, 13, SoundType.LANTERN);

    static {
        block("wreath", props -> new WallDecorBlock(props, 1, 1, 15, 15), 0, SoundType.GRASS);
        block("stocking", props -> new WallDecorBlock(props, 2, 1, 11, 15), 0, SoundType.WOOL);
    }

    static final DeferredBlock<BigTreeBlock> BIG_TREE = add("big_tree", BLOCKS.registerBlock("big_tree", BigTreeBlock::new,
            () -> BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.GRASS).noOcclusion()
                    .lightLevel(BigTreeBlock::light)));

    static final DeferredBlock<FloorDecorBlock> SNOW_GLOBE = block("snow_globe", props -> new FloorDecorBlock(props, 3, 12), 8, SoundType.GLASS);

    static final DeferredBlock<StarBlock> STAR = block("tree_star", StarBlock::new, 14, SoundType.METAL);

    static {
        block("candy_cane", props -> new FloorDecorBlock(props, 4, 16), 0, SoundType.BONE_BLOCK);
        block("mini_tree", props -> new FloorDecorBlock(props, 3, 16), 9, SoundType.GRASS);
        block("mandarins", MandarinBowlBlock::new, 0, SoundType.WOOD);
        block("advent_calendar", AdventCalendarBlock::new, 5, SoundType.WOOD);
        block("snegurochka", FigureBlock::new, 0, SoundType.WOOL);
        block("snow_fight", SnowFightBlock::new, 0, SoundType.SNOW);
    }

    static final DeferredBlock<FigureBlock> DED_MOROZ = block("ded_moroz", FigureBlock::new, 5, SoundType.WOOL);
    static final DeferredBlock<MistletoeBlock> MISTLETOE = block("mistletoe", MistletoeBlock::new, 0, SoundType.GRASS);

    /** Never placed: the sled entity borrows its model. */
    public static final DeferredBlock<Block> SLED_MODEL = BLOCKS.registerBlock("sled", Block::new,
            () -> BlockBehaviour.Properties.of().noOcclusion().noLootTable());
    public static final Supplier<EntityType<SledEntity>> SLED = ENTITIES.registerEntityType("sled", SledEntity::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(1.3F, 0.55F).eyeHeight(0.55F).clientTrackingRange(10));
    public static final DeferredItem<Item> SKATES = ITEMS.registerItem("skates", props -> new Item(props.stacksTo(1).component(DataComponents.EQUIPPABLE,
            Equippable.builder(EquipmentSlot.FEET).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER)
                    .setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(MODID, "skates"))).build())));
    static final DeferredItem<BoatItem> SLED_ITEM = ITEMS.registerItem("sled", props -> new BoatItem(SLED.get(), props.stacksTo(1)));

    /** Never placed: parts of the snowmen, their snowballs and the snowdrift. */
    static final DeferredBlock<PartBlock> PARTS = BLOCKS.registerBlock("snowman_part", PartBlock::new,
            () -> BlockBehaviour.Properties.of().noOcclusion().noLootTable());
    public static final Map<SnowmanKind, Supplier<EntityType<SnowmanEntity>>> SNOWMEN = new EnumMap<>(SnowmanKind.class);

    static {
        for (SnowmanKind kind : SnowmanKind.values()) {
            SNOWMEN.put(kind, ENTITIES.registerEntityType("snowman_" + kind.name().toLowerCase(Locale.ROOT),
                    (type, level) -> new SnowmanEntity(type, level, kind), MobCategory.MISC,
                    builder -> builder.noLootTable().noSave().sized(kind.width, kind.height).eyeHeight(kind.height * 0.8F).clientTrackingRange(10)));
        }
    }

    public static final Supplier<EntityType<SnowmanBall>> SNOWMAN_BALL = ENTITIES.registerEntityType("snowman_ball", SnowmanBall::new,
            MobCategory.MISC, builder -> builder.noLootTable().noSave().sized(0.35F, 0.35F).clientTrackingRange(6).updateInterval(5));
    public static final Supplier<EntityType<SnowmanBall>> GIANT_BALL = ENTITIES.registerEntityType("giant_ball", SnowmanBall::new,
            MobCategory.MISC, builder -> builder.noLootTable().noSave().sized(1.2F, 1.2F).clientTrackingRange(6).updateInterval(5));
    public static final Supplier<EntityType<SnowdriftEntity>> SNOWDRIFT = ENTITIES.registerEntityType("snowdrift", SnowdriftEntity::new,
            MobCategory.MISC, builder -> builder.noLootTable().noSave().sized(1.2F, 1.0F).clientTrackingRange(10));

    /** The last window of the calendar. Players put their photo in themselves. */
    static final DeferredBlock<? extends Block> PHOTO_PAINTING = block("photo_painting", PhotoBlock::new, 0, SoundType.WOOD);
    public static final Supplier<BlockEntityType<PhotoBlock.Picture>> PHOTO_ENTITY = BLOCK_ENTITIES.register("photo_painting",
            () -> new BlockEntityType<>(PhotoBlock.Picture::new, Set.of(PHOTO_PAINTING.get())));
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    /** The hash of the photo on a painting. */
    static final Supplier<DataComponentType<String>> PHOTO = COMPONENTS.registerComponentType("photo",
            builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    static final DeferredBlock<FightSnowBlock> FIGHT_SNOW = BLOCKS.registerBlock("fight_snow", FightSnowBlock::new,
            () -> BlockBehaviour.Properties.of().replaceable().noCollision().instabreak().noOcclusion().noLootTable()
                    .sound(SoundType.SNOW).pushReaction(PushReaction.DESTROY));

    public static final Supplier<EntityType<SnowLump>> SNOW_LUMP = ENTITIES.registerEntityType("snow_lump", SnowLump::new,
            MobCategory.MISC, builder -> builder.noLootTable().sized(1.0F, 1.0F).clientTrackingRange(8).updateInterval(1));
    public static final Supplier<EntityType<SnowFriend>> SNOW_FRIEND = ENTITIES.registerEntityType("snow_friend", SnowFriend::new,
            MobCategory.MISC, builder -> builder.noLootTable().sized(0.9F, 1.9F).eyeHeight(1.45F).clientTrackingRange(10));

    static final DeferredBlock<CrownBlock> ICE_CROWN = BLOCKS.registerBlock("ice_crown", CrownBlock::new,
            () -> BlockBehaviour.Properties.of().strength(0.3F).sound(SoundType.GLASS).noOcclusion().lightLevel(state -> 12));
    static final DeferredItem<BlockItem> ICE_CROWN_ITEM = ITEMS.registerItem("ice_crown", props -> new BlockItem(ICE_CROWN.get(),
            props.useBlockDescriptionPrefix().stacksTo(1).rarity(Rarity.EPIC).equippable(EquipmentSlot.HEAD)));
    static final Supplier<BlockEntityType<CrownBlock.Memory>> CROWN_ENTITY = BLOCK_ENTITIES.register("ice_crown",
            () -> new BlockEntityType<>(CrownBlock.Memory::new, Set.of(ICE_CROWN.get())));

    static final DeferredItem<TreatItem> MANDARIN = treat("mandarin", 3, 0.4F, false, null,
            () -> new MobEffectInstance(MobEffects.REGENERATION, 60));
    static final DeferredItem<TreatItem> GINGERBREAD = treat("gingerbread", 5, 0.6F, false, null,
            () -> new MobEffectInstance(MobEffects.SPEED, 600));
    static final DeferredItem<TreatItem> OLIVIER = treat("olivier", 10, 0.9F, false, Items.BOWL,
            () -> new MobEffectInstance(MobEffects.ABSORPTION, 1200));
    static final DeferredItem<TreatItem> COCOA = treat("cocoa", 4, 0.5F, true, null,
            () -> new MobEffectInstance(MobEffects.REGENERATION, 200));

    static final List<DeferredBlock<GiftBlock>> GIFTS = List.of(
            block("gift_red", GiftBlock::new, 0, SoundType.WOOL),
            block("gift_green", GiftBlock::new, 0, SoundType.WOOL),
            block("gift_blue", GiftBlock::new, 0, SoundType.WOOL),
            block("gift_gold", GiftBlock::new, 0, SoundType.WOOL));

    static final Supplier<BlockEntityType<GiftBlockEntity>> GIFT_ENTITY = BLOCK_ENTITIES.register("gift",
            () -> new BlockEntityType<>(GiftBlockEntity::new,
                    Set.of(GIFTS.get(0).get(), GIFTS.get(1).get(), GIFTS.get(2).get(), GIFTS.get(3).get())));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + MODID))
                .icon(() -> new ItemStack(BIG_TREE.get()))
                .displayItems((params, output) -> {
                    // The painting is a surprise: neither the tab nor recipe viewers may show it.
                    ALL.stream().filter(block -> block != PHOTO_PAINTING).forEach(block -> output.accept(new ItemStack(block.get())));
                    List.of(ICE_CROWN_ITEM, SLED_ITEM, SKATES, MANDARIN, GINGERBREAD, OLIVIER, COCOA).forEach(item -> output.accept(new ItemStack(item.get())));
                })
                .build());
    }

    public WinterTale(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        ATTACHMENTS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Photos::register);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(SNOW_FRIEND.get(), SnowFriend.attributes()));
        modBus.addListener((EntityAttributeCreationEvent event) ->
                SNOWMEN.forEach((kind, type) -> event.put(type.get(), SnowmanEntity.attributes(kind))));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            Celebration.tick(event.getServer());
            SnowFight.tick();
            SnowmanFight.tick();
            Skating.tick(event.getServer());
        });
        NeoForge.EVENT_BUS.addListener(SnowFight::onImpact);
        NeoForge.EVENT_BUS.addListener(Skating::onInteract);
        NeoForge.EVENT_BUS.addListener(SnowLump::onUse);
        NeoForge.EVENT_BUS.addListener(SnowFriend::onImpact);
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem event) -> {
            if (event.getItemStack().is(Items.SNOWBALL) && event.getEntity() instanceof ServerPlayer player && SnowmanFight.isFrozen(player)) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            Celebration.clear();
            SnowFight.clear();
            SnowmanFight.clear();
            Skating.clear();
            Photos.clear();
        });
        NeoForge.EVENT_BUS.addListener(WinterTale::registerCommands);
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Function<BlockBehaviour.Properties, B> factory,
            int light, SoundType sound) {
        return add(name, BLOCKS.registerBlock(name, factory,
                () -> BlockBehaviour.Properties.of().strength(0.3F).sound(sound).noOcclusion().lightLevel(state -> light)));
    }

    private static DeferredItem<TreatItem> treat(String name, int nutrition, float saturation, boolean drink, @Nullable Item leftover,
            Supplier<MobEffectInstance> effect) {
        FoodProperties food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible().build();
        return ITEMS.registerItem(name, props -> {
            Item.Properties eaten = drink ? props.food(food, Consumables.DEFAULT_DRINK) : props.food(food);
            return new TreatItem(leftover == null ? eaten : eaten.usingConvertsTo(leftover), effect);
        });
    }

    private static <B extends Block> DeferredBlock<B> add(String name, DeferredBlock<B> block) {
        ITEMS.registerSimpleBlockItem(block);
        ALL.add(block);
        return block;
    }

    /** /newyear starts the show at once, handy for a rehearsal. */
    private static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("newyear")
                .requires(source -> Commands.LEVEL_GAMEMASTERS.check(source.permissions()))
                .executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    Celebration.start(context.getSource().getLevel(), player.blockPosition().above(3));
                    return 1;
                }));
        // Rehearsal of the snowman fight from any wave.
        event.getDispatcher().register(Commands.literal("snowmen")
                .requires(source -> Commands.LEVEL_GAMEMASTERS.check(source.permissions()))
                .then(Commands.argument("wave", IntegerArgumentType.integer(1, SnowmanFight.LAST_WAVE)).executes(context -> {
                    String problem = SnowmanFight.start(context.getSource().getLevel(), BlockPos.containing(context.getSource().getPosition()),
                            IntegerArgumentType.getInteger(context, "wave"));
                    if (problem != null) {
                        context.getSource().sendFailure(Component.literal(problem));
                    }
                    return problem == null ? 1 : 0;
                })));
        // Rehearsal of the night visit: stand near a star.
        event.getDispatcher().register(Commands.literal("dedmoroz")
                .requires(source -> Commands.LEVEL_GAMEMASTERS.check(source.permissions()))
                .executes(context -> {
                    var level = context.getSource().getLevel();
                    var center = BlockPos.containing(context.getSource().getPosition());
                    for (BlockPos pos : BlockPos.withinManhattan(center, 16, 16, 16)) {
                        if (level.getBlockState(pos).is(STAR.get())) {
                            if (NightGuest.visit(level, pos.immutable())) {
                                return 1;
                            }
                            context.getSource().sendFailure(Component.literal("У ёлки нет свободного места на полу"));
                            return 0;
                        }
                    }
                    context.getSource().sendFailure(Component.literal("Рядом нет ёлки со звездой"));
                    return 0;
                }));
    }
}
