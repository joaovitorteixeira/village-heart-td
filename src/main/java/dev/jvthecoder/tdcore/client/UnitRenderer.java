package dev.jvthecoder.tdcore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a unit like a vanilla villager: biome clothes, the class outfit (its profession) with a level
 * badge, and the main-hand item held in its crossed arms (a bow, a spell book, a wrench...). An off-hand
 * item, such as a Shieldbearer's shield, is held at its left side.
 */
public class UnitRenderer extends MobRenderer<UnitEntity, VillagerModel<UnitEntity>> {
    private static final ResourceLocation BASE = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");

    public UnitRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
        addLayer(new VillagerProfessionLayer<>(this, context.getResourceManager(), "villager"));
        addLayer(new CrossedArmsItemLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new OffhandLayer(this, context.getItemInHandRenderer()));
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

    /** The off-hand item, held at the unit's left side like a player holds a shield. */
    private static final class OffhandLayer extends RenderLayer<UnitEntity, VillagerModel<UnitEntity>> {
        private final ItemInHandRenderer itemRenderer;

        OffhandLayer(RenderLayerParent<UnitEntity, VillagerModel<UnitEntity>> parent, ItemInHandRenderer itemRenderer) {
            super(parent);
            this.itemRenderer = itemRenderer;
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, UnitEntity unit, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            ItemStack stack = unit.getItemBySlot(EquipmentSlot.OFFHAND);
            if (stack.isEmpty() || unit.isInvisible()) {
                return;
            }
            poseStack.pushPose();
            // Where a humanoid's left hand is when its arm hangs down (HumanoidModel's left arm pivot,
            // then ItemInHandLayer's hand offset), so the item is held the way a player holds a shield.
            // Model space: +x is the unit's left, +y is down, -z is forward.
            poseStack.translate(5.0F / 16.0F, 2.0F / 16.0F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.translate(-1.0F / 16.0F, 0.125F, -0.625F);
            itemRenderer.renderItem(unit, stack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, true, poseStack, buffer, packedLight);
            poseStack.popPose();
        }
    }
}
