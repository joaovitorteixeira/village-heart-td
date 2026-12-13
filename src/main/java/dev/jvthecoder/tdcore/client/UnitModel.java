package dev.jvthecoder.tdcore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;

/**
 * The villager model with two free arms besides the crossed ones. A unit holding a weapon (a sword, an axe,
 * a bow, a shield...) uses the free arms and holds it the way skeletons and zombies do: a bow raised and
 * drawn toward its target, a sword swung from the hand, a shield at its side. A unit with something else
 * in hand (a Cleric's brewing stand) keeps the villager's crossed arms.
 *
 * <p>The free arms are textured from the villager's own arm pixels: the 4×8 upper arm, then a 4×4 hand
 * from the sleeve under it, so every villager skin and profession outfit fits them.
 */
public class UnitModel extends VillagerModel<UnitEntity> implements ArmedModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TdCore.id("unit"), "main");

    private final ModelPart crossedArms;
    public final ModelPart rightArm;
    public final ModelPart leftArm;
    private boolean armed;

    public UnitModel(ModelPart root) {
        super(root);
        this.crossedArms = root.getChild("arms");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = VillagerModel.createBodyModel();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(44, 22).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F)
                        .texOffs(44, 38).addBox(-3.0F, 6.0F, -2.0F, 4.0F, 4.0F, 4.0F),
                PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .texOffs(44, 22).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F)
                        .texOffs(44, 38).mirror().addBox(-1.0F, 6.0F, -2.0F, 4.0F, 4.0F, 4.0F),
                PartPose.offset(5.0F, 2.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Whether the unit holds its items in free arms (a weapon or shield) rather than crossed arms. */
    public static boolean isArmed(UnitEntity unit) {
        return isWeapon(unit.getMainHandItem()) || isWeapon(unit.getItemBySlot(EquipmentSlot.OFFHAND));
    }

    private static boolean isWeapon(ItemStack stack) {
        return stack.getItem() instanceof TieredItem || stack.getItem() instanceof ProjectileWeaponItem
                || stack.getItem() instanceof ShieldItem || stack.getItem() instanceof TridentItem
                || stack.getItem() instanceof MaceItem;
    }

    public boolean armed() {
        return armed;
    }

    @Override
    public void setupAnim(UnitEntity unit, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(unit, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        armed = isArmed(unit);
        crossedArms.visible = !armed;
        rightArm.visible = armed;
        leftArm.visible = armed;
        if (!armed) {
            return;
        }
        ModelPart head = getHead();
        // Hanging, swinging with the walk (HumanoidModel's idle arms).
        rightArm.resetPose();
        leftArm.resetPose();
        rightArm.xRot = Mth.cos(limbSwing * 0.6662F + Mth.PI) * limbSwingAmount;
        leftArm.xRot = Mth.cos(limbSwing * 0.6662F) * limbSwingAmount;

        ItemStack main = unit.getMainHandItem();
        if (unit.isAggressive() && main.getItem() instanceof CrossbowItem) {
            AnimationUtils.animateCrossbowHold(rightArm, leftArm, head, true);
        } else if (unit.isAggressive() && main.getItem() instanceof ProjectileWeaponItem) {
            // Skeleton drawing a bow: both arms raised toward where it looks.
            rightArm.yRot = -0.1F + head.yRot;
            leftArm.yRot = 0.1F + head.yRot + 0.4F;
            rightArm.xRot = -Mth.HALF_PI + head.xRot;
            leftArm.xRot = -Mth.HALF_PI + head.xRot;
        } else if (unit.isAggressive() && !(main.getItem() instanceof ProjectileWeaponItem)) {
            // Zombie-style lunge with the weapon, with the swing of an attack.
            AnimationUtils.animateZombieArms(leftArm, rightArm, true, attackTime, ageInTicks);
            if (!unit.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty()) {
                // A shield is held up in front rather than reaching out.
                leftArm.xRot = -0.9F;
                leftArm.yRot = 0.5F;
            }
        } else {
            AnimationUtils.bobArms(rightArm, leftArm, ageInTicks);
        }
    }

    @Override
    public void translateToHand(HumanoidArm side, PoseStack poseStack) {
        (side == HumanoidArm.LEFT ? leftArm : rightArm).translateAndRotate(poseStack);
    }
}
