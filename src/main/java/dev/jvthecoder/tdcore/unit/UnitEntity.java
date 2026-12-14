package dev.jvthecoder.tdcore.unit;

import dev.jvthecoder.tdcore.net.UnitInfoPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import java.util.Optional;

import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.barracks.Training;
import dev.jvthecoder.tdcore.stat.StatSheet;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.goal.ReturnToPostGoal;
import dev.jvthecoder.tdcore.unit.goal.TrainAtBarracksGoal;
import dev.jvthecoder.tdcore.unit.goal.UnitMeleeAttackGoal;
import dev.jvthecoder.tdcore.unit.goal.UnitRangedAttackGoal;
import dev.jvthecoder.tdcore.unit.goal.UnitSupportGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.neoforged.neoforge.common.ItemAbilities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A villager unit: the pack's "tower". It has a class (from data pack JSON), a level, a post, a stat
 * sheet and the pool of its class resource (mana, arrows, potions). The stat sheet is the source of
 * truth; its final values are pushed into vanilla attributes so vanilla combat, movement and armor just
 * work. A new unit is a Recruit; a Barracks trains it into a class.
 */
public class UnitEntity extends PathfinderMob implements VillagerDataHolder {
    public static final int MAX_LEVEL = 10;
    private static final int XP_PER_KILL = 10;
    /** How far past its guard range a unit keeps chasing before it gives up. */
    private static final double LEASH_MARGIN = 4.0;

    /** Outfit (class profession), biome look and level badge, synced so the client can draw them. */
    private static final EntityDataAccessor<VillagerData> DATA_LOOK =
            SynchedEntityData.defineId(UnitEntity.class, EntityDataSerializers.VILLAGER_DATA);
    /** Post position, synced so client-side code (screens, renderers) can read it. */
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_POST =
            SynchedEntityData.defineId(UnitEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final int TAUNT_INTERVAL = 40;
    public static final int MAX_NAME = 32;

    private final StatSheet stats = new StatSheet();
    private ResourceLocation classId = UnitClasses.RECRUIT_ID;
    private UnitClass unitClass = UnitClasses.getOrRecruit(UnitClasses.RECRUIT_ID);
    private int classGeneration = -1;
    private int unitLevel = 1;
    private int xp = 0;
    /** The Barracks this unit lives at (takes one of its beds). */
    @Nullable
    private BlockPos home;
    @Nullable
    private Training training;
    private double resource = 0;
    private int attackCooldown = 0;
    private int appliedStatsVersion = -1;
    private int secondTicker = 0;
    /** Game time until which this unit mans a machine and must not leave its post. Not saved: machines renew it. */
    private long stationedUntil = 0;

    public UnitEntity(EntityType<? extends UnitEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        applyClass(UnitClasses.getOrRecruit(UnitClasses.RECRUIT_ID), true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, new VillagerData(VillagerType.PLAINS, VillagerProfession.NONE, 1));
        builder.define(DATA_POST, Optional.empty());
    }

    @Override
    public VillagerData getVillagerData() {
        return entityData.get(DATA_LOOK);
    }

    @Override
    public void setVillagerData(VillagerData data) {
        entityData.set(DATA_LOOK, data);
    }

    /** Dresses the unit as its class, with a badge for its level (stone at 1-2 up to diamond at 9-10). */
    private void updateLook() {
        VillagerProfession profession = BuiltInRegistries.VILLAGER_PROFESSION.getOptional(unitClass.profession())
                .orElse(VillagerProfession.NONE);
        int badge = Mth.clamp((unitLevel + 1) / 2, 1, 5);
        setVillagerData(getVillagerData().setProfession(profession).setLevel(badge));
    }

    /** Units wear the villager clothes of the biome they were first placed in. */
    @Override
    @SuppressWarnings("deprecation") // NeoForge marks it for callers; overriding it is still how mobs set up spawns
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                        @Nullable SpawnGroupData groupData) {
        setVillagerData(getVillagerData().setType(VillagerType.byBiome(level.getBiome(blockPosition()))));
        return super.finalizeSpawn(level, difficulty, spawnType, groupData);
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
        // Goals are fixed per entity; each combat goal checks the current class's attack role, so a
        // unit that trains into a new class switches behaviour without rebuilding its goals.
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TrainAtBarracksGoal(this));
        goalSelector.addGoal(2, new UnitMeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(2, new UnitRangedAttackGoal(this));
        goalSelector.addGoal(2, new UnitSupportGoal(this));
        goalSelector.addGoal(3, new ReturnToPostGoal(this, 1.0));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        // Fight back when hurt (never against other units or players), and call nearby units to help.
        targetSelector.addGoal(1, new HurtByTargetGoal(this, UnitEntity.class, Player.class).setAlertOthers());
        // Attack monsters inside the guard area around the post. Support classes never pick targets.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
                target -> getAttack().role() != UnitAttack.Role.SUPPORT && !isHoldingStation() && isInGuardArea(target)));
    }

    // ---- Class, level and stats -------------------------------------------------------------

    /**
     * Sets the class and rebuilds base stats for the current level.
     *
     * @param freshSpawn true when the unit is new or just trained: fills empty equipment slots with the
     *                   class equipment, gives full health and a full resource pool.
     */
    public void applyClass(UnitClass newClass, boolean freshSpawn) {
        this.unitClass = newClass;
        this.classId = newClass.id();
        this.classGeneration = UnitClasses.generation();
        refreshBaseStats();
        if (freshSpawn && !level().isClientSide()) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND) {
                    // Items the player handed over (training kit) stay; the class only fills empty slots.
                    var item = newClass.equipment().get(slot);
                    if (getItemBySlot(slot).isEmpty() && item != null) {
                        setItemSlot(slot, new ItemStack(item));
                        setDropChance(slot, 0.0F);
                    }
                }
            }
        }
        applyStatsToAttributes(freshSpawn);
        resource = freshSpawn ? getResourceCapacity() : Math.min(resource, getResourceCapacity());
    }

    /** The class, looked up again after a /reload so data pack edits apply to living units. */
    public UnitClass getUnitClass() {
        if (classGeneration != UnitClasses.generation() && !level().isClientSide()) {
            UnitClass reloaded = UnitClasses.getOrRecruit(classId);
            classGeneration = UnitClasses.generation();
            if (reloaded != unitClass) {
                unitClass = reloaded; // classId stays, so a class whose mod comes back is restored
                refreshBaseStats();
            }
        }
        return unitClass;
    }

    public UnitAttack getAttack() {
        return getUnitClass().attack();
    }

    public boolean isRecruit() {
        return getUnitClass().id().equals(UnitClasses.RECRUIT_ID);
    }

    private void refreshBaseStats() {
        Map<StatType, Double> base = unitClass.statsAtLevel(unitLevel);
        unitClass.applyEquipmentBonuses(base, this::getItemBySlot);
        stats.setAllBase(base);
        updateLook();
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        super.setItemSlot(slot, stack);
        // Re-apply stats so equipment_bonuses (e.g. shield granting block_chance) take effect immediately.
        if (unitClass != null && !level().isClientSide()) {
            refreshBaseStats();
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

    // ---- Resource pool ------------------------------------------------------------------------

    public double getResourceAmount() {
        return resource;
    }

    public double getResourceCapacity() {
        UnitClass current = getUnitClass();
        return current.resource().map(spec -> spec.type().capacity(this, spec)).orElse(0.0);
    }

    public void setResourceAmount(double amount) {
        resource = Mth.clamp(amount, 0.0, getResourceCapacity());
    }

    /** Takes {@code amount} from the pool if it holds that much. */
    public boolean trySpendResource(double amount) {
        if (resource + 1e-9 < amount) {
            return false;
        }
        resource = Math.max(0.0, resource - amount);
        return true;
    }

    private void refillResource() {
        UnitClass current = getUnitClass();
        if (current.resource().isPresent()) {
            UnitResource.Spec spec = current.resource().get();
            double capacity = spec.type().capacity(this, spec);
            if (resource < capacity) {
                resource = Mth.clamp(spec.type().refill(this, spec, resource), 0.0, capacity);
            }
        }
    }

    // ---- Attacks ------------------------------------------------------------------------------

    public boolean isAttackReady() {
        return attackCooldown <= 0;
    }

    public void startAttackCooldown() {
        attackCooldown = getAttack().cooldownTicks(this);
    }

    /** Turns body, head and aim exactly toward the target, for attacks that fire along the facing (Ars spells). */
    public void faceTarget(LivingEntity target) {
        double dx = target.getX() - getX();
        double dy = target.getEyeY() - getEyeY();
        double dz = target.getZ() - getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(dy, horizontal) * Mth.RAD_TO_DEG);
        setYRot(yaw);
        setXRot(pitch);
        yHeadRot = yaw;
        yBodyRot = yaw;
    }

    // ---- Post, home and guard area ----------------------------------------------------------

    @Nullable
    public BlockPos getPost() {
        return entityData.get(DATA_POST).orElse(null);
    }

    public void setPost(@Nullable BlockPos post) {
        entityData.set(DATA_POST, Optional.ofNullable(post));
    }

    @Nullable
    public BlockPos getHome() {
        return home;
    }

    public void setHome(@Nullable BlockPos home) {
        this.home = home;
    }

    public boolean isInGuardArea(LivingEntity target) {
        BlockPos post = getPost();
        if (post == null) {
            return true;
        }
        double range = stats.get(StatType.RANGE);
        return target.distanceToSqr(Vec3.atCenterOf(post)) <= range * range;
    }

    // ---- Training -----------------------------------------------------------------------------

    @Nullable
    public Training getTraining() {
        return training;
    }

    public boolean isTraining() {
        return training != null;
    }

    public void startTraining(Training training) {
        this.training = training;
        setTarget(null);
    }

    /** Called by the training goal once the training time has passed at the Barracks. */
    public void finishTraining() {
        if (training == null) {
            return;
        }
        UnitClass trained = UnitClasses.get(training.unitClass());
        BlockPos barracks = training.barracks();
        training = null;
        if (trained == null) {
            return; // the class was removed by a /reload during training
        }
        unitLevel = 1;
        xp = 0;
        applyClass(trained, true);
        home = barracks;
        if (getPost() == null) {
            setPost(blockPosition());
        }
        playSound(SoundEvents.VILLAGER_CELEBRATE, 1.0F, 1.0F);
    }

    // ---- Ticking ----------------------------------------------------------------------------

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            return;
        }
        getUnitClass(); // picks up a /reload
        if (getPost() == null) {
            setPost(blockPosition());
        }
        if (appliedStatsVersion != stats.version()) {
            applyStatsToAttributes(false);
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (++secondTicker >= 20) {
            secondTicker = 0;
            double regen = stats.get(StatType.HEALTH_REGEN);
            if (regen > 0 && getHealth() < getMaxHealth()) {
                heal((float) regen);
            }
            refillResource();
        }
        if ((tickCount + getId()) % TAUNT_INTERVAL == 0) {
            taunt();
        }
    }

    // ---- Manning machines ---------------------------------------------------------------------

    /**
     * Called by a machine this unit operates (a Turret calls it for its Engineer twice a second). While
     * it lasts, the unit doesn't chase monsters or pick targets: it stays at its post next to the machine.
     */
    public void holdStation(int ticks) {
        stationedUntil = Math.max(stationedUntil, level().getGameTime() + ticks);
        if (getTarget() != null) {
            setTarget(null);
        }
    }

    public boolean isHoldingStation() {
        return level().getGameTime() < stationedUntil;
    }

    // ---- Shield and taunt -------------------------------------------------------------------

    /** A unit with a shield in its off hand may block hits from the front (see {@link StatType#BLOCK_CHANCE}). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide() && tryShieldBlock(source)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    private boolean tryShieldBlock(DamageSource source) {
        double chance = Math.min(StatType.MAX_BLOCK_CHANCE, stats.get(StatType.BLOCK_CHANCE));
        if (chance <= 0 || isTraining() || !getOffhandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK)
                || source.is(DamageTypeTags.BYPASSES_SHIELD)) {
            return false;
        }
        Vec3 from = source.getSourcePosition();
        if (from == null) {
            return false;
        }
        Vec3 toSource = from.subtract(position()).multiply(1, 0, 1);
        Vec3 facing = Vec3.directionFromRotation(0, getYHeadRot());
        if (toSource.lengthSqr() < 1e-6 || toSource.normalize().dot(facing) <= 0 || random.nextDouble() >= chance) {
            return false; // from behind, or the roll failed
        }
        playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F + random.nextFloat() * 0.4F);
        if (source.getDirectEntity() instanceof LivingEntity attacker) {
            attacker.knockback(0.4, getX() - attacker.getX(), getZ() - attacker.getZ());
        }
        return true;
    }

    /**
     * Every 2 seconds a unit with {@link StatType#TAUNT_RADIUS} pulls nearby monsters onto itself: those
     * with no target, or attacking another unit or a player.
     */
    private void taunt() {
        double radius = stats.get(StatType.TAUNT_RADIUS);
        if (radius <= 0 || isTraining() || !isAlive()) {
            return;
        }
        List<Mob> pulled = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(radius), mob -> mob instanceof Enemy
                && mob.isAlive() && mob.distanceToSqr(this) <= radius * radius && mob.getTarget() != this
                && (mob.getTarget() == null || mob.getTarget() instanceof UnitEntity || mob.getTarget() instanceof Player));
        for (Mob mob : pulled) {
            mob.setTarget(this);
        }
        if (!pulled.isEmpty() && level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getEyeY() + 0.5, getZ(), 2, 0.3, 0.1, 0.3, 0.0);
            playSound(SoundEvents.VINDICATOR_CELEBRATE, 0.6F, 1.3F);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        BlockPos currentPost = getPost();
        if (target != null && (currentPost != null && !isTraining())) {
            double leash = stats.get(StatType.RANGE) + LEASH_MARGIN;
            if (target.distanceToSqr(Vec3.atCenterOf(currentPost)) > leash * leash) {
                setTarget(null);
            }
        } else if (target != null && isTraining()) {
            setTarget(null);
        }
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity) {
        gainXp(XP_PER_KILL);
        return super.killedEntity(level, entity);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    // ---- Interaction ------------------------------------------------------------------------

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return super.mobInteract(player, hand);
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof ArmorItem armor && UnitClasses.kitSlotFor(held) == null) {
            if (!level().isClientSide()) {
                wearArmor(player, held, armor.getEquipmentSlot());
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if (held.isEmpty() && player.isShiftKeyDown()) {
            if (!level().isClientSide()) {
                takeOffArmor(player);
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if (!held.isEmpty()) {
            if (UnitClasses.kitSlotFor(held) == null) {
                return super.mobInteract(player, hand);
            }
            if (level() instanceof ServerLevel serverLevel) {
                Training.giveItem(serverLevel, player, this, held);
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Optional<Component> status = training != null ? Optional.of(training.status())
                    : isRecruit() ? Optional.of(Component.translatable("message.tdcore.recruit_hint")) : Optional.empty();
            String resourceKey = getUnitClass().resource().map(UnitEntity::resourceKey).orElse("");
            String trainingClassKey = training != null
                    ? "unit." + training.unitClass().getNamespace() + "." + training.unitClass().getPath() : "";
            UnitInfoPayload info = new UnitInfoPayload(getId(),
                    getCustomName() != null ? getCustomName().getString() : "", getUnitClass().translationKey(),
                    unitLevel, MAX_LEVEL, xp, unitLevel >= MAX_LEVEL ? 0 : xpToNextLevel(),
                    getHealth(), getMaxHealth(),
                    (float) getArmorValue(), (float) stats.get(StatType.DAMAGE),
                    (float) stats.get(StatType.ATTACK_SPEED), (float) stats.get(StatType.RANGE),
                    resourceKey, (float) resource, (float) getResourceCapacity(),
                    getMainHandItem().copy(), getOffhandItem().copy(),
                    getItemBySlot(EquipmentSlot.HEAD).copy(), getItemBySlot(EquipmentSlot.CHEST).copy(),
                    getItemBySlot(EquipmentSlot.LEGS).copy(), getItemBySlot(EquipmentSlot.FEET).copy(), status, trainingClassKey);
            serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, p) -> new UnitMenu(id, inventory, this, info),
                    getDisplayName()), buf -> UnitInfoPayload.STREAM_CODEC.encode(buf, info));
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    /** Puts the held armor piece on, handing back whatever the unit wore in that slot. */
    private void wearArmor(Player player, ItemStack held, EquipmentSlot slot) {
        if (!isRecruit() && !isTraining()) {
            int minLevel = getUnitClass().minLevelFor(slot, held);
            if (minLevel > getUnitLevel()) {
                player.displayClientMessage(Component.translatable("message.tdcore.unit_level_too_low", minLevel)
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
        }
        ItemStack previous = getItemBySlot(slot);
        setItemSlot(slot, held.copyWithCount(1));
        setDropChance(slot, 2.0F); // the player's gear always drops back
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        if (!previous.isEmpty() && !player.getInventory().add(previous)) {
            player.drop(previous, false);
        }
        player.displayClientMessage(Component.translatable("message.tdcore.unit_wears",
                Component.translatable(getUnitClass().translationKey()), getItemBySlot(slot).getHoverName()), true);
    }

    /** Names the unit from its sheet; the name shows over its head like a name tag's. */
    public void rename(String name) {
        String clean = name.strip();
        if (clean.length() > MAX_NAME) {
            clean = clean.substring(0, MAX_NAME);
        }
        setCustomName(clean.isEmpty() ? null : Component.literal(clean));
        setCustomNameVisible(!clean.isEmpty());
    }

    /** Sneak + empty hand: the unit hands all its armor back. */
    private void takeOffArmor(Player player) {
        int count = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack worn = getItemBySlot(slot);
            if (!worn.isEmpty()) {
                setItemSlot(slot, ItemStack.EMPTY);
                if (!player.getInventory().add(worn)) {
                    player.drop(worn, false);
                }
                count++;
            }
        }
        player.displayClientMessage(Component.translatable(count > 0 ? "message.tdcore.unit_armor_removed"
                : "message.tdcore.unit_no_armor"), true);
    }

    private static String resourceKey(UnitResource.Spec spec) {
        ResourceLocation id = dev.jvthecoder.tdcore.api.TdApi.UNIT_RESOURCES.getKey(spec.type());
        return id == null ? "unit.resource.unknown" : "unit.resource." + id.getNamespace() + "." + id.getPath();
    }

    // ---- Saving -----------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        CompoundTag unit = new CompoundTag();
        unit.putInt("DataVersion", 2);
        unit.putString("Class", classId.toString());
        unit.putInt("Level", unitLevel);
        unit.putInt("Xp", xp);
        BlockPos savedPost = getPost();
        if (savedPost != null) {
            unit.putLong("Post", savedPost.asLong());
        }
        if (home != null) {
            unit.putLong("Home", home.asLong());
        }
        unit.putDouble("Resource", resource);
        if (training != null) {
            unit.put("Training", training.save());
        }
        unit.put("Stats", stats.save());
        unit.putString("Look", BuiltInRegistries.VILLAGER_TYPE.getKey(getVillagerData().getType()).toString());
        tag.put("TdUnit", unit);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("TdUnit", Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag unit = tag.getCompound("TdUnit");
        unitLevel = Math.max(1, Math.min(MAX_LEVEL, unit.getInt("Level")));
        xp = unit.getInt("Xp");
        setPost(unit.contains("Post") ? BlockPos.of(unit.getLong("Post")) : null);
        home = unit.contains("Home") ? BlockPos.of(unit.getLong("Home")) : null;
        training = unit.contains("Training", Tag.TAG_COMPOUND) ? Training.load(unit.getCompound("Training")) : null;
        stats.load(unit.getCompound("Stats"));
        ResourceLocation savedClass = ResourceLocation.tryParse(unit.getString("Class"));
        applyClass(UnitClasses.getOrRecruit(savedClass), false);
        classId = savedClass != null ? savedClass : UnitClasses.RECRUIT_ID; // keep the id even if its mod is gone
        resource = Mth.clamp(unit.getDouble("Resource"), 0.0, getResourceCapacity());
        ResourceLocation look = ResourceLocation.tryParse(unit.getString("Look"));
        if (look != null) {
            BuiltInRegistries.VILLAGER_TYPE.getOptional(look).ifPresent(type -> setVillagerData(getVillagerData().setType(type)));
        }
    }

    // ---- Accessors --------------------------------------------------------------------------

    public StatSheet getStats() {
        return stats;
    }

    public int getUnitLevel() {
        return unitLevel;
    }
}
