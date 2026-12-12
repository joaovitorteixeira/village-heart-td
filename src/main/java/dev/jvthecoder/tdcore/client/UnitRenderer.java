package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;

/**
 * Draws a unit as a plains villager in a weaponsmith outfit, using vanilla textures and the vanilla
 * profession layer. Per-class outfits and held weapons come later.
 */
public class UnitRenderer extends MobRenderer<UnitEntity, VillagerRenderState, VillagerModel> {
    private static final Identifier BASE = Identifier.withDefaultNamespace("textures/entity/villager/villager.png");

    private VillagerData look;

    public UnitRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new VillagerProfessionLayer<>(this, context.getResourceManager(), "villager",
                new VillagerModel(context.bakeLayer(ModelLayers.VILLAGER_NO_HAT)),
                new VillagerModel(context.bakeLayer(ModelLayers.VILLAGER_BABY_NO_HAT))));
    }

    @Override
    public Identifier getTextureLocation(VillagerRenderState state) {
        return BASE;
    }

    @Override
    public VillagerRenderState createRenderState() {
        return new VillagerRenderState();
    }

    @Override
    public void extractRenderState(UnitEntity unit, VillagerRenderState state, float partialTick) {
        super.extractRenderState(unit, state, partialTick);
        state.villagerData = look();
    }

    /** Built lazily: the registries are not ready when renderers are constructed. */
    private VillagerData look() {
        if (look == null) {
            look = new VillagerData(BuiltInRegistries.VILLAGER_TYPE.getOrThrow(VillagerType.PLAINS),
                    BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.WEAPONSMITH), 1);
        }
        return look;
    }
}
