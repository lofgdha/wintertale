package dev.wintertale;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(WinterTale.MODID)
public class WinterTale {
    public static final String MODID = "wintertale";

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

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

    static final DeferredBlock<StarBlock> STAR = block("tree_star", StarBlock::new, 14, SoundType.METAL);

    static {
        block("snow_globe", props -> new FloorDecorBlock(props, 3, 12), 8, SoundType.GLASS);
        block("candy_cane", props -> new FloorDecorBlock(props, 4, 16), 0, SoundType.BONE_BLOCK);
        block("mini_tree", props -> new FloorDecorBlock(props, 3, 16), 9, SoundType.GRASS);
        block("mandarins", props -> new FloorDecorBlock(props, 2, 8), 0, SoundType.WOOD);
    }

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
                .displayItems((params, output) -> ALL.forEach(block -> output.accept(new ItemStack(block.get()))))
                .build());
    }

    public WinterTale(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> Celebration.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> Celebration.clear());
        NeoForge.EVENT_BUS.addListener(WinterTale::registerCommands);
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Function<BlockBehaviour.Properties, B> factory,
            int light, SoundType sound) {
        return add(name, BLOCKS.registerBlock(name, factory,
                () -> BlockBehaviour.Properties.of().strength(0.3F).sound(sound).noOcclusion().lightLevel(state -> light)));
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
    }
}
