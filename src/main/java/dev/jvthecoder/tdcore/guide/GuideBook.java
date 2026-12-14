package dev.jvthecoder.tdcore.guide;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;

/**
 * The tutorial book. Its pages are translation keys ({@code book.tdcore.guide.<id>.title} and
 * {@code .body}) so each player reads it in their own language; the client draws them in the Village
 * Heart frame. Every player gets one the first time they join a world; {@code /td guide} gives another.
 */
@EventBusSubscriber(modid = TdCore.MOD_ID)
public final class GuideBook {
    /** A page: its lang id and the item drawn as its icon, or a section header with no body. */
    public record Page(String id, String icon, boolean isSection) {
        public Page(String id, String icon) {
            this(id, icon, false);
        }

        /** Section header: shown as a category label in the TOC, not a navigable chapter. */
        public Page(String id) {
            this(id, null, true);
        }
    }

    public static final List<Page> PAGES = List.of(
            new Page("welcome", "tdcore:core"),
            // Getting Started
            new Page("setup"),
            new Page("heart", "tdcore:core"),
            new Page("portal", "tdcore:spawn_portal"),
            new Page("path", "tdcore:path_lens"),
            new Page("barracks", "tdcore:barracks_board"),
            // Units
            new Page("units_section"),
            new Page("training", "minecraft:bow"),
            new Page("posts", "tdcore:command_baton"),
            new Page("sheet", "minecraft:name_tag"),
            new Page("armor", "minecraft:iron_chestplate"),
            // Economy & Mods
            new Page("economy_mods"),
            new Page("rounds", "minecraft:clock"),
            new Page("coins", "tdcore:coin"),
            new Page("mage_jars", "ars_nouveau:novice_spell_book"),
            new Page("turret_upgrades", "create:precision_mechanism"));

    private static final String RECEIVED = TdCore.MOD_ID + ":guide_received";

    /** Opens the book screen. Set by the client at startup; a no-op on a dedicated server. */
    private static volatile Runnable opener = () -> {
    };

    private GuideBook() {
    }

    public static void setOpener(Runnable open) {
        opener = open;
    }

    public static void open() {
        opener.run();
    }

    /** Puts a guide in the player's inventory, or drops it at their feet when it is full. */
    public static void give(Player player) {
        ItemStack book = new ItemStack(TdRegistries.GUIDE_BOOK.get());
        if (!player.getInventory().add(book)) {
            player.drop(book, false);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CompoundTag data = player.getPersistentData();
        if (!data.getBoolean(RECEIVED)) {
            data.putBoolean(RECEIVED, true);
            give(player);
        }
    }
}
