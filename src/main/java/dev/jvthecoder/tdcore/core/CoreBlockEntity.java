package dev.jvthecoder.tdcore.core;

import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Holds the Core's health. Every second, monsters touching the Core damage it. Every two seconds,
 * monsters nearby with nothing else to fight are sent walking toward it. Players nearby see its
 * health as a boss bar.
 */
public class CoreBlockEntity extends BlockEntity {
    public static final int DEFAULT_MAX_HEALTH = 200;
    private static final double LURE_RANGE = 32.0;
    public static final double CONTACT_RANGE = 1.0;
    private static final double FALLBACK_MONSTER_DAMAGE = 2.0;

    private int maxHealth = DEFAULT_MAX_HEALTH;
    private int health = DEFAULT_MAX_HEALTH;

    public CoreBlockEntity(BlockPos pos, BlockState state) {
        super(TdRegistries.CORE_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoreBlockEntity core) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        long time = level.getGameTime();
        if (time % 20 == 0) {
            core.takeContactDamage(serverLevel, pos);
        }
        if (time % 40 == 0) {
            core.lureMonsters(serverLevel, pos);
        }
    }

    /** True if this mob is close enough to the Core at {@code pos} to damage it. */
    public static boolean isTouching(net.minecraft.world.entity.Entity mob, BlockPos pos) {
        return mob.getBoundingBox().intersects(new AABB(pos).inflate(CONTACT_RANGE));
    }

    private void takeContactDamage(ServerLevel level, BlockPos pos) {
        List<Monster> attackers = level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(CONTACT_RANGE), Monster::isAlive);
        for (Monster monster : attackers) {
            monster.swing(InteractionHand.MAIN_HAND);
            damage(level, pos, attackDamageOf(monster));
            if (health <= 0) {
                return;
            }
        }
    }

    private static double attackDamageOf(Monster monster) {
        AttributeInstance attack = monster.getAttribute(Attributes.ATTACK_DAMAGE);
        return attack == null ? FALLBACK_MONSTER_DAMAGE : attack.getValue();
    }

    public void damage(ServerLevel level, BlockPos pos, double amount) {
        if (health <= 0 || amount <= 0) {
            return;
        }
        health = Math.max(0, health - (int) Math.ceil(amount));
        setChanged();
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.0F, 0.8F);
        if (health == 0) {
            onDestroyed(level, pos);
        }
    }

    private void onDestroyed(ServerLevel level, BlockPos pos) {
        if (pos.equals(WaveDirector.get(level.getServer()).getCorePos())) {
            WaveDirector.get(level.getServer()).onCoreDestroyed(level);
        }
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("message.tdcore.core_destroyed").withStyle(ChatFormatting.RED), false);
        level.playSound(null, pos, SoundEvents.WITHER_DEATH, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.destroyBlock(pos, false);
    }

    private void lureMonsters(ServerLevel level, BlockPos pos) {
        AABB area = new AABB(pos).inflate(LURE_RANGE);
        for (Monster monster : level.getEntitiesOfClass(Monster.class, area, Monster::isAlive)) {
            // Wave mobs follow their lane instead (FollowLaneGoal).
            if (monster.getTarget() == null && !WaveMobs.isWaveMob(monster)) {
                monster.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
            }
        }
    }

    public int getHealth() {
        return health;
    }

    public int getMaxHealth() {
        return maxHealth;
    }

    public void setHealth(int value) {
        health = Math.max(1, Math.min(maxHealth, value));
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Health", health);
        tag.putInt("MaxHealth", maxHealth);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        maxHealth = tag.contains("MaxHealth") ? tag.getInt("MaxHealth") : DEFAULT_MAX_HEALTH;
        health = tag.contains("Health") ? tag.getInt("Health") : maxHealth;
    }
}
