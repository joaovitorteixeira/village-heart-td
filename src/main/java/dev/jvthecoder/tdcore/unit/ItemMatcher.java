package dev.jvthecoder.tdcore.unit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Which items fit a training slot, from JSON: an item id ({@code "minecraft:bow"}), a tag
 * ({@code "#minecraft:swords"}), or a list of either. Tags let any sword train a Militia, including
 * modded swords.
 */
public record ItemMatcher(List<String> entries) {
    public static final Codec<ItemMatcher> CODEC = Codec.withAlternative(
            Codec.STRING.listOf(), Codec.STRING.xmap(List::of, list -> list.getFirst())
    ).comapFlatMap(ItemMatcher::validate, ItemMatcher::entries);

    private static DataResult<ItemMatcher> validate(List<String> entries) {
        if (entries.isEmpty()) {
            return DataResult.error(() -> "Empty item list");
        }
        for (String entry : entries) {
            String id = entry.startsWith("#") ? entry.substring(1) : entry;
            ResourceLocation location = ResourceLocation.tryParse(id);
            if (location == null) {
                return DataResult.error(() -> "Bad item or tag id: " + entry);
            }
            if (!entry.startsWith("#") && !BuiltInRegistries.ITEM.containsKey(location)) {
                return DataResult.error(() -> "Unknown item: " + entry);
            }
        }
        return DataResult.success(new ItemMatcher(List.copyOf(entries)));
    }

    public boolean test(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (String entry : entries) {
            if (entry.startsWith("#")) {
                if (stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(entry.substring(1))))) {
                    return true;
                }
            } else if (stack.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry)))) {
                return true;
            }
        }
        return false;
    }

    /** A stack to show or hand out for this slot: the first plain item id, if any. */
    public ItemStack example() {
        for (String entry : entries) {
            if (!entry.startsWith("#")) {
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(entry));
                return new ItemStack(item);
            }
        }
        return ItemStack.EMPTY;
    }
}
