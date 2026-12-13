package dev.jvthecoder.tdcore.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.function.Function;

/**
 * Something an enemy role does: dig, warp, heal nearby mobs, drain mana... A role JSON lists its
 * behaviours: {@code "behaviors": [{"type": "tdcore:dig"}]}. Behaviour objects are shared by every mob of
 * the role, so state that belongs to one mob lives on the mob (its goals or persistent data).
 *
 * <p>All hooks run on the server only, for wave mobs that have the role.
 */
public interface EnemyBehavior {
    Codec<EnemyBehavior> CODEC = Codec.lazyInitialized(
            () -> TdApi.ENEMY_BEHAVIORS.byNameCodec().dispatch(EnemyBehavior::codec, Function.identity()));

    MapCodec<? extends EnemyBehavior> codec();

    /** Once, when the mob is spawned with this role, after its gear and attributes are set. */
    default void onSpawn(Mob mob, int round) {
    }

    /** Every time the mob joins a level (goals aren't saved): add AI goals here. */
    default void addGoals(Mob mob) {
    }

    /** Every tick. Keep it cheap: do real work every N ticks ({@code mob.tickCount % N}). */
    default void tick(Mob mob) {
    }

    /**
     * How many failed progress checks (one a second) before the mob reacts to a blocked lane. -1 means
     * no opinion. The lowest value among the role's behaviours wins.
     */
    default int lanePatience() {
        return -1;
    }

    /**
     * The lane is blocked and the mob ran out of patience. Return true if this behaviour handled it (a
     * teleport, an explosion); otherwise the mob breaks the block in its way.
     */
    default boolean onLaneBlocked(Mob mob, BlockPos destination) {
        return false;
    }

    /** Ticks to break the block in its way. {@code ticks} is the value so far; return it to change nothing. */
    default int digTicks(Mob mob, BlockPos pos, BlockState state, int ticks) {
        return ticks;
    }

    /** Damage about to hit the mob: cancel or scale it here. */
    default void onIncomingDamage(Mob mob, LivingIncomingDamageEvent event) {
    }
}
