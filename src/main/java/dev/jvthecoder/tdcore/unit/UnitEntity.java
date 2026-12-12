package dev.jvthecoder.tdcore.unit;

import dev.jvthecoder.tdcore.stat.StatSheet;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.goal.ReturnToPostGoal;
import dev.jvthecoder.tdcore.unit.goal.UnitMeleeAttackGoal;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * A villager unit: the pack's "tower". It owns a {@link StatSheet}, a class, a level and a post.
 * The stat sheet is the source of truth; its final values are pushed into vanilla attributes so
 * vanilla combat, movement and armor just work.
 */
public class UnitEntity extends PathfinderMob {
    private static final int MAX_LEVEL = 10;
    private static final int XP_PER_KILL = 10;
    /** How far past its guard range a unit keeps chasing before it gives up. */
    private static final double LEASH_MARGIN = 4.0;

    private final StatSheet stats = new StatSheet();
    private UnitClass unitClass = UnitClasses.MILITIA;
    private int unitLevel = 1;
    private int xp = 0;
    @Nullable
    private BlockPos post;
    private int appliedStatsVersion = -1;
    private int regenTicker = 0;

    public UnitEntity(EntityType<? extends UnitEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        applyClass(UnitClasses.MILITIA, true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new UnitMeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(2, new ReturnToPostGoal(this, 1.0));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));

        // Fight back when hurt (never against other units or players), and call nearby units to help.
        targetSelector.addGoal(1, new HurtByTargetGoal(this, UnitEntity.class, Player.class).setAlertOthers());
        // Attack monsters, but only those inside the guard area around the post.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false, (target, level) -> isInGuardArea(target)));
    }

    // ---- Class, level and stats -------------------------------------------------------------

    /**
     * Sets the class and rebuilds base stats for the current level.
     *
     * @param freshSpawn true when the unit is new: gives the starting weapon and full health.
     */
    public void applyClass(UnitClass newClass, boolean freshSpawn) {
        this.unitClass = newClass;
        refreshBaseStats();
        if (freshSpawn && !level().isClientSide()) {
            setItemSlot(EquipmentSlot.MAINHAND, newClass.startingWeapon().get());
        }
        applyStatsToAttributes(freshSpawn);
    }

    private void refreshBaseStats() {
        for (StatType type : StatType.values()) {
            stats.setBase(type, unitClass.statAtLevel(type, unitLevel));
        }
    }

    private void applyStatsToAttributes(boolean fillHealth) {
        float healthRatio = getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 1.0F;

        setAttributeBase(Attributes.MAX_HEALTH, Math.max(1.0, stats.get(StatType.MAX_HEALTH)));
        setAttributeBase(Attributes.ARMOR, stats.get(StatType.ARMOR));
        setAttributeBase(Attributes.ATTACK_DAMAGE, stats.get(StatType.DAMAGE));
        setAttributeBase(Attributes.MOVEMENT_SPEED, stats.get(StatType.MOVEMENT_SPEED));
        setAttributeBase(Attributes.FOLLOW_RANGE, stats.get(StatType.RANGE) + LEASH_MARGIN);

        setHealth(fillHealth ? getMaxHealth() : healthRatio * getMaxHealth());
        appliedStatsVersion = stats.version();
    }

    private void setAttributeBase(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public void gainXp(int amount) {
        if (unitLevel >= MAX_LEVEL) {
            return;
        }
        xp += amount;
        boolean leveled = false;
        while (unitLevel < MAX_LEVEL && xp >= xpToNextLevel()) {
            xp -= xpToNextLevel();
            unitLevel++;
            leveled = true;
        }
        if (unitLevel >= MAX_LEVEL) {
            xp = 0;
        }
        if (leveled) {
            refreshBaseStats();
            applyStatsToAttributes(false);
            heal(getMaxHealth() * 0.25F);
            playSound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.2F);
        }
    }

    public int xpToNextLevel() {
        return 20 + 10 * unitLevel;
    }

    // ---- Post and guard area ----------------------------------------------------------------

    @Nullable
    public BlockPos getPost() {
        return post;
    }

    public void setPost(@Nullable BlockPos post) {
        this.post = post;
    }

    private boolean isInGuardArea(LivingEntity target) {
        if (post == null) {
            return true;
        }
        double range = stats.get(StatType.RANGE);
        return target.distanceToSqr(Vec3.atCenterOf(post)) <= range * range;
    }

    // ---- Ticking ----------------------------------------------------------------------------

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            return;
        }
        if (post == null) {
            // Until milestone 3 adds Tower blocks, a unit guards the spot where it was spawned.
            post = blockPosition();
        }
        if (appliedStatsVersion != stats.version()) {
            applyStatsToAttributes(false);
        }
        if (++regenTicker >= 20) {
            regenTicker = 0;
            double regen = stats.get(StatType.HEALTH_REGEN);
            if (regen > 0 && getHealth() < getMaxHealth()) {
                heal((float) regen);
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = getTarget();
        if (target != null && post != null) {
            double leash = stats.get(StatType.RANGE) + LEASH_MARGIN;
            if (target.distanceToSqr(Vec3.atCenterOf(post)) > leash * leash) {
                setTarget(null);
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        gainXp(XP_PER_KILL);
        return super.killedEntity(level, entity, source);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    // ---- Interaction ------------------------------------------------------------------------

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide()) {
            player.displayClientMessage(Component.translatable(unitClass.translationKey())
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(String.format(Locale.ROOT, "  Level %d  (%d/%d XP)",
                            unitLevel, xp, unitLevel >= MAX_LEVEL ? 0 : xpToNextLevel())).withStyle(ChatFormatting.GRAY)), false);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                    "Health %.0f/%.0f  Armor %.1f  Damage %.1f  Attack speed %.2f/s  Guard range %.0f  Morale %.2f",
                    getHealth(), getMaxHealth(),
                    stats.get(StatType.ARMOR),
                    stats.get(StatType.DAMAGE),
                    stats.get(StatType.ATTACK_SPEED),
                    stats.get(StatType.RANGE),
                    stats.getMorale())), false);
        }
        return InteractionResult.SUCCESS;
    }

    // ---- Saving -----------------------------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        CompoundTag unit = new CompoundTag();
        unit.putString("Class", unitClass.id().toString());
        unit.putInt("Level", unitLevel);
        unit.putInt("Xp", xp);
        if (post != null) {
            unit.putLong("Post", post.asLong());
        }
        unit.put("Stats", stats.save());
        output.store("TdUnit", CompoundTag.CODEC, unit);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        CompoundTag unit = input.read("TdUnit", CompoundTag.CODEC).orElse(null);
        if (unit == null) {
            return;
        }
        unitLevel = Math.max(1, Math.min(MAX_LEVEL, unit.getIntOr("Level", 1)));
        xp = unit.getIntOr("Xp", 0);
        post = unit.getLong("Post").map(BlockPos::of).orElse(null);
        stats.load(unit.getCompoundOrEmpty("Stats"));
        UnitClass saved = UnitClasses.get(Identifier.tryParse(unit.getStringOr("Class", "")));
        applyClass(saved != null ? saved : UnitClasses.MILITIA, false);
    }

    // ---- Accessors --------------------------------------------------------------------------

    public StatSheet getStats() {
        return stats;
    }

    public UnitClass getUnitClass() {
        return unitClass;
    }

    public int getUnitLevel() {
        return unitLevel;
    }
}
