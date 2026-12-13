package dev.jvthecoder.tdcore.compat.create;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A Turret's shot: the ammo item itself, flying in a straight line (no gravity) at the Turret's
 * projectile_speed. It's a real entity, so players see it travel and a mob that moves out of its path
 * is missed. Its owner is the Engineer manning the Turret, so kills give the Engineer XP and shots pass
 * through units and players like other unit projectiles.
 */
public class TurretShot extends ThrowableItemProjectile {
    private float damage = 4.0F;
    private int maxAge = 40;

    public TurretShot(EntityType<? extends TurretShot> type, Level level) {
        super(type, level);
    }

    public void configure(float damage, int maxAge) {
        this.damage = damage;
        this.maxAge = maxAge;
    }

    public float getDamage() {
        return damage;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.IRON_NUGGET;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            level().addParticle(ParticleTypes.CRIT, getX(), getY(), getZ(), 0, 0, 0);
        } else if (tickCount > maxAge) {
            discard(); // out of range: missed
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        Entity owner = getOwner();
        target.hurt(damageSources().thrown(this, owner), damage);
        if (target instanceof LivingEntity living) {
            living.invulnerableTime = 0; // rapid fire isn't swallowed by hurt immunity
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide()) {
            level().broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            for (int i = 0; i < 6; i++) {
                level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, getItem()), getX(), getY(), getZ(),
                        (random.nextDouble() - 0.5) * 0.1, random.nextDouble() * 0.1, (random.nextDouble() - 0.5) * 0.1);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
        tag.putInt("MaxAge", maxAge);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("Damage");
        maxAge = tag.getInt("MaxAge");
    }
}
