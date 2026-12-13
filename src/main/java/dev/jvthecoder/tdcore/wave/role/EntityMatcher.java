package dev.jvthecoder.tdcore.wave.role;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

import java.util.List;

/**
 * Which mob types a role can be given to, from JSON: an entity id ({@code "minecraft:zombie"}), a tag
 * ({@code "#minecraft:skeletons"}), or a list of either. Unknown ids are allowed, so a role can list a
 * modded mob that may not be installed.
 */
public record EntityMatcher(List<String> entries) {
    public static final EntityMatcher NONE = new EntityMatcher(List.of());

    public static final Codec<EntityMatcher> CODEC = Codec.withAlternative(
            Codec.STRING.listOf(), Codec.STRING.xmap(List::of, list -> list.getFirst())
    ).comapFlatMap(EntityMatcher::validate, EntityMatcher::entries);

    private static DataResult<EntityMatcher> validate(List<String> entries) {
        for (String entry : entries) {
            if (ResourceLocation.tryParse(entry.startsWith("#") ? entry.substring(1) : entry) == null) {
                return DataResult.error(() -> "Bad entity or tag id: " + entry);
            }
        }
        return DataResult.success(new EntityMatcher(List.copyOf(entries)));
    }

    public boolean test(EntityType<?> type) {
        for (String entry : entries) {
            if (entry.startsWith("#")) {
                if (type.is(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(entry.substring(1))))) {
                    return true;
                }
            } else if (ResourceLocation.parse(entry).equals(BuiltInRegistries.ENTITY_TYPE.getKey(type))) {
                return true;
            }
        }
        return false;
    }
}
