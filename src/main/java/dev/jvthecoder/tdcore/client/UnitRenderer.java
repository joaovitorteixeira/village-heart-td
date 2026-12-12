package dev.jvthecoder.tdcore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws a unit as a plains villager in a weaponsmith outfit, using vanilla textures. Per-class
 * outfits and held weapons come later.
 */
public class UnitRenderer extends MobRenderer<UnitEntity, VillagerModel<UnitEntity>> {
    private static final ResourceLocation BASE = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");
    private static final ResourceLocation BIOME = ResourceLocation.withDefaultNamespace("textures/entity/villager/type/plains.png");
    private static final ResourceLocation OUTFIT = ResourceLocation.withDefaultNamespace("textures/entity/villager/profession/weaponsmith.png");

    public UnitRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, UnitEntity unit,
                               float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                               float netHeadYaw, float headPitch) {
                if (unit.isInvisible()) {
                    return;
                }
                renderColoredCutoutModel(getParentModel(), BIOME, poseStack, buffer, packedLight, unit, -1);
                renderColoredCutoutModel(getParentModel(), OUTFIT, poseStack, buffer, packedLight, unit, -1);
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(UnitEntity unit) {
        return BASE;
    }

    @Override
    protected void scale(UnitEntity unit, PoseStack poseStack, float partialTick) {
        // Same scale vanilla uses for villagers.
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }
}
