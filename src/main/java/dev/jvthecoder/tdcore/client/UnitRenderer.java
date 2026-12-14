package dev.jvthecoder.tdcore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.client.ClientHooks;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a unit like a vanilla villager: biome clothes, the class outfit (its profession) with a level
 * badge, and worn armor. Weapons and shields are held in free arms the way skeletons and zombies hold
 * them (see {@link UnitModel}); anything else in hand (a brewing stand) sits in the crossed arms.
 */
public class UnitRenderer extends MobRenderer<UnitEntity, UnitModel> {
    private static final ResourceLocation BASE = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");

    public UnitRenderer(EntityRendererProvider.Context context) {
        super(context, new UnitModel(context.bakeLayer(UnitModel.LAYER)), 0.5F);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
        addLayer(new VillagerProfessionLayer<>(this, context.getResourceManager(), "villager"));
        addLayer(new CrossedArmsItemLayer<>(this, context.getItemInHandRenderer()) {
            @Override
            public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, UnitEntity unit, float limbSwing,
                               float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
                if (!UnitModel.isArmed(unit)) {
                    super.render(poseStack, buffer, packedLight, unit, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
                }
            }
        });
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()) {
            @Override
            public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, UnitEntity unit, float limbSwing,
                               float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
                if (UnitModel.isArmed(unit)) {
                    super.render(poseStack, buffer, packedLight, unit, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
                }
            }
        });
        addLayer(new ArmorLayer(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.ZOMBIE_VILLAGER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.ZOMBIE_VILLAGER_OUTER_ARMOR))));
    }

    @Override
    public void render(UnitEntity unit, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        // A helmet replaces the profession hat, which would poke through it. Only the hat: vanilla's
        // VillagerModel.hatVisible hides the whole head.
        getModel().getHead().getChild("hat").visible = unit.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        super.render(unit, entityYaw, partialTick, poseStack, buffer, packedLight);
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

    /**
     * Worn armor, drawn like a zombie villager's: vanilla's zombie villager armor models (shaped for the
     * villager's taller head), with the chest piece made a little deeper for the villager's torso, and posed
     * from the villager's head and legs. Sleeves are drawn only on free arms (a unit holding a weapon).
     */
    private static final class ArmorLayer extends RenderLayer<UnitEntity, UnitModel> {
        private final HumanoidArmorModel<UnitEntity> inner;
        private final HumanoidArmorModel<UnitEntity> outer;

        ArmorLayer(RenderLayerParent<UnitEntity, UnitModel> parent,
                   HumanoidArmorModel<UnitEntity> inner, HumanoidArmorModel<UnitEntity> outer) {
            super(parent);
            this.inner = inner;
            this.outer = outer;
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, UnitEntity unit, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (unit.isInvisible()) {
                return;
            }
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD}) {
                ItemStack stack = unit.getItemBySlot(slot);
                if (stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == slot) {
                    HumanoidArmorModel<UnitEntity> model = slot == EquipmentSlot.LEGS ? inner : outer;
                    pose(model, slot);
                    renderPiece(poseStack, buffer, packedLight, unit, stack, armor, slot, model);
                }
            }
        }

        private void pose(HumanoidArmorModel<UnitEntity> model, EquipmentSlot slot) {
            UnitModel villager = getParentModel();
            // Adult size: an EntityModel starts out as a baby until the renderer copies its flags over.
            villager.copyPropertiesTo(model);
            model.crouching = false;
            ModelPart vHead = villager.getHead();
            ModelPart vRight = villager.root().getChild("right_leg");
            ModelPart vLeft = villager.root().getChild("left_leg");
            model.setAllVisible(false);
            model.head.copyFrom(vHead);
            // A little higher than a zombie villager's, so the helmet's open front shows the eyes.
            model.head.y -= 1.5F;
            model.body.resetPose();
            model.body.zScale = 1.34F;
            model.body.xScale = 1.02F;
            model.rightLeg.copyFrom(vRight);
            model.leftLeg.copyFrom(vLeft);
            model.rightLeg.x = -2.0F;
            model.leftLeg.x = 2.0F;
            switch (slot) {
                case HEAD -> model.head.visible = true;
                case CHEST -> {
                    model.body.visible = true;
                    // Sleeves on free arms; crossed arms have none.
                    if (villager.armed()) {
                        model.rightArm.copyFrom(villager.rightArm);
                        model.leftArm.copyFrom(villager.leftArm);
                        model.rightArm.visible = true;
                        model.leftArm.visible = true;
                    }
                }
                case LEGS -> {
                    model.body.visible = true;
                    model.rightLeg.visible = true;
                    model.leftLeg.visible = true;
                }
                case FEET -> {
                    model.rightLeg.visible = true;
                    model.leftLeg.visible = true;
                }
                default -> {
                }
            }
        }

        private static void renderPiece(PoseStack poseStack, MultiBufferSource buffer, int light, UnitEntity unit, ItemStack stack,
                                        ArmorItem armor, EquipmentSlot slot, HumanoidArmorModel<UnitEntity> model) {
            boolean innerModel = slot == EquipmentSlot.LEGS;
            int dye = stack.is(ItemTags.DYEABLE) ? FastColor.ARGB32.opaque(DyedItemColor.getOrDefault(stack, -6265536)) : -1;
            for (ArmorMaterial.Layer layer : armor.getMaterial().value().layers()) {
                ResourceLocation texture = ClientHooks.getArmorTexture(unit, stack, layer, innerModel, slot);
                VertexConsumer consumer = buffer.getBuffer(RenderType.armorCutoutNoCull(texture));
                model.renderToBuffer(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, layer.dyeable() ? dye : -1);
            }
            if (stack.hasFoil()) {
                model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.armorEntityGlint()), light, OverlayTexture.NO_OVERLAY);
            }
        }
    }
}
