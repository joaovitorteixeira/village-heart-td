package dev.jvthecoder.tdcore.core;

import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Holds the Core's health. Every second, monsters touching the Core damage it. Every two seconds,
 * monsters nearby with nothing else to fight are sent walking toward it. Players nearby see its
 * health as a boss bar.
 */
public class CoreBlockEntity extends BlockEntity {
    public static final int DEFAULT_MAX_HEALTH = 200;
    private static final double BOSS_BAR_RANGE = 48.0;
    private static final double LURE_RANGE = 32.0;
    private static final double CONTACT_RANGE = 1.0;
    private static final double FALLBACK_MONSTER_DAMAGE = 2.0;

    private int maxHealth = DEFAULT_MAX_HEALTH;
    private int health = DEFAULT_MAX_HEALTH;

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("bossbar.tdcore.core"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_10);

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
            if (core.isRemoved()) {
                return;
            }
            core.updateBossBar(serverLevel, pos);
        }
        if (time % 40 == 0) {
            core.lureMonsters(serverLevel, pos);
        }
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
        bossBar.removeAllPlayers();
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

    private void updateBossBar(ServerLevel level, BlockPos pos) {
        bossBar.setProgress(maxHealth > 0 ? health / (float) maxHealth : 0.0F);
        Vec3 center = Vec3.atCenterOf(pos);
        double rangeSqr = BOSS_BAR_RANGE * BOSS_BAR_RANGE;
        for (ServerPlayer player : List.copyOf(bossBar.getPlayers())) {
            if (player.isRemoved() || player.level() != level || player.distanceToSqr(center) > rangeSqr) {
                bossBar.removePlayer(player);
            }
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(center) <= rangeSqr) {
                bossBar.addPlayer(player);
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        bossBar.removeAllPlayers();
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

    /** Runs whenever the Core block is replaced (mined, exploded, /setblock): the run loses its Core. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel serverLevel) {
            WaveDirector.get(serverLevel.getServer()).onCoreRemoved(serverLevel, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Health", health);
        output.putInt("MaxHealth", maxHealth);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        maxHealth = input.getIntOr("MaxHealth", DEFAULT_MAX_HEALTH);
        health = input.getIntOr("Health", maxHealth);
    }
}
