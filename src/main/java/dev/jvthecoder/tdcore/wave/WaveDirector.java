package dev.jvthecoder.tdcore.wave;

import dev.jvthecoder.tdcore.wave.role.EnemyRole;
import dev.jvthecoder.tdcore.wave.role.EnemyRoles;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.core.CoreBlockEntity;
import dev.jvthecoder.tdcore.net.WaveHudPayload;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Runs the rounds: Preparation countdown, Combat (spawning bursts from the Spawn Portals until every
 * wave mob is dead), Reward, and Defeat when the Core falls. One authoritative copy per world, saved
 * in the overworld's data storage; the server is the only side that ticks it.
 */
public final class WaveDirector extends SavedData {
    private static final String NAME = TdCore.MOD_ID + "_wave_director";
    private static final int HUD_SYNC_TICKS = 10;

    private WaveState state = WaveState.IDLE;
    /** The round being fought, or the last one cleared during Preparation. 0 before the first round. */
    private int round = 0;
    private int countdownTicks = 0;
    @Nullable
    private ResourceKey<Level> coreDimension;
    @Nullable
    private BlockPos corePos;
    /** Set after a RESTART_ROUND defeat: the Core block is put back on the next tick. */
    private boolean restoreCore = false;
    /** Portal position to its lane of waypoints, in placement order (which decides when each Portal unlocks). */
    private final LinkedHashMap<BlockPos, List<BlockPos>> portals = new LinkedHashMap<>();

    // ---- Current wave ----
    private final Set<UUID> liveMobs = new HashSet<>();
    private final List<PendingSpawn> queue = new ArrayList<>();
    private final List<WaveModifier> modifiers = new ArrayList<>();
    /** Enemy roles seen this round (from the wave file and from promotions), for the HUD. */
    private final java.util.LinkedHashSet<ResourceLocation> roundRoles = new java.util.LinkedHashSet<>();
    private int waveTotal = 0;
    private int combatTicks = 0;
    private WaveDefinition.Reward reward = WaveDefinition.Reward.NONE;
    private int portalCursor = 0;
    private int hudTicker = 0;
    private boolean hudDirty = true;

    public static WaveDirector get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WaveDirector::new, WaveDirector::load), NAME);
    }

    @Override
    public void setDirty(boolean dirty) {
        super.setDirty(dirty);
        if (dirty) {
            hudDirty = true;
        }
    }

    // ---- Core and portals ---------------------------------------------------------------------

    /** Called when a player places the Core. Starts the first Preparation phase. */
    public void setCore(ServerLevel level, BlockPos pos) {
        boolean samePlace = corePos != null && level.dimension().equals(coreDimension) && pos.equals(corePos);
        if (corePos != null && !samePlace && state != WaveState.DEFEAT) {
            return;
        }
        if (state == WaveState.DEFEAT) {
            state = WaveState.IDLE; // a new Core after a lost run starts a new run
        }
        coreDimension = level.dimension();
        corePos = pos.immutable();
        if (state == WaveState.IDLE) {
            round = 0;
            enterPreparation();
            broadcast(level.getServer(), Component.translatable("message.tdcore.run_started",
                    TdConfig.PREPARATION_SECONDS.get() / 60).withStyle(ChatFormatting.GOLD));
        }
        setDirty();
    }

    /** True if another Core may be placed at this position (only one Core per world). */
    public boolean canPlaceCore(ServerLevel level, BlockPos pos) {
        if (corePos == null) {
            return true;
        }
        ServerLevel coreLevel = level.getServer().getLevel(coreDimension);
        // A Core that was removed by other means (commands, world edits) frees the slot.
        return coreLevel == null || (coreLevel.isLoaded(corePos) && !coreLevel.getBlockState(corePos).is(TdRegistries.CORE.get()));
    }

    /** The Core can't be moved once the first round has started. */
    public boolean isCoreLocked() {
        return corePos != null && round >= 1;
    }

    /** Called when the Core block is removed for any reason other than reaching 0 HP. */
    public void onCoreRemoved(ServerLevel level, BlockPos pos) {
        if (!pos.equals(corePos) || !level.dimension().equals(coreDimension) || state == WaveState.DEFEAT || restoreCore) {
            return;
        }
        clearWave(level.getServer());
        corePos = null;
        coreDimension = null;
        round = 0;
        state = WaveState.IDLE;
        setDirty();
    }

    /** Called by the Core when its HP reaches 0, before the block breaks. */
    public void onCoreDestroyed(ServerLevel level) {
        MinecraftServer server = level.getServer();
        int survived = Math.max(0, round - 1);
        clearWave(server);
        if (TdConfig.DEFEAT_MODE.get() == TdConfig.DefeatMode.RESTART_ROUND) {
            broadcast(server, Component.translatable("message.tdcore.defeat_restart", round).withStyle(ChatFormatting.RED));
            round = Math.max(0, round - 1);
            restoreCore = true;
            enterPreparation();
        } else {
            broadcast(server, Component.translatable("message.tdcore.defeat_end", survived).withStyle(ChatFormatting.RED));
            state = WaveState.DEFEAT;
        }
        setDirty();
    }

    /** Null if placing a Portal here is allowed, otherwise the reason it isn't. */
    @Nullable
    public Component portalPlacementProblem(ServerLevel level, BlockPos pos) {
        if (corePos == null) {
            return null; // No Core yet — portal registers freely, mobs will spawn here once a Core is placed.
        }
        if (!level.dimension().equals(coreDimension)) {
            return Component.translatable("message.tdcore.portal_wrong_dimension");
        }
        int min = TdConfig.PORTAL_MIN_DISTANCE.get();
        if (pos.distSqr(corePos) < (double) min * min) {
            return Component.translatable("message.tdcore.portal_too_close", corePos.toShortString(),
                    Mth.floor(Math.sqrt(pos.distSqr(corePos))), min);
        }
        return null;
    }

    public void addPortal(BlockPos pos) {
        portals.putIfAbsent(pos.immutable(), new ArrayList<>());
        setDirty();
    }

    public void removePortal(BlockPos pos) {
        if (portals.remove(pos) != null) {
            setDirty();
        }
    }

    public boolean isPortal(BlockPos pos) {
        return portals.containsKey(pos);
    }

    /** Every Spawn Portal, in the order they were placed. */
    public List<BlockPos> getPortals() {
        return List.copyOf(portals.keySet());
    }

    /** The round this Portal opens at, or -1 if it is not a Portal or there are more Portals than unlock rounds. */
    public int unlockRoundOf(BlockPos portal) {
        List<? extends Integer> unlocks = TdConfig.PORTAL_UNLOCK_ROUNDS.get();
        int i = 0;
        for (BlockPos p : portals.keySet()) {
            if (p.equals(portal)) {
                return i < unlocks.size() ? unlocks.get(i) : -1;
            }
            i++;
        }
        return -1;
    }

    /** Portals that are open in the given round, in placement order. */
    public List<BlockPos> activePortals(int forRound) {
        List<? extends Integer> unlocks = TdConfig.PORTAL_UNLOCK_ROUNDS.get();
        List<BlockPos> active = new ArrayList<>();
        int i = 0;
        for (BlockPos portal : portals.keySet()) {
            if (i < unlocks.size() && forRound >= unlocks.get(i)) {
                active.add(portal);
            }
            i++;
        }
        return active;
    }

    // ---- Player actions -----------------------------------------------------------------------

    /** The Start button on the Core: ends Preparation now. */
    public boolean skipPreparation(MinecraftServer server, @Nullable ServerPlayer player) {
        if (state != WaveState.PREPARATION || restoreCore) {
            return false;
        }
        // TODO milestone 4: pay a coin bonus that grows with the time skipped (design doc, Round states).
        countdownTicks = 0;
        if (player != null) {
            broadcast(server, Component.translatable("message.tdcore.round_skipped", player.getDisplayName(), round + 1)
                    .withStyle(ChatFormatting.YELLOW));
        }
        setDirty();
        return true;
    }

    /** Admin: makes {@code nextRound} the next round to be fought, and restarts Preparation. */
    public void setNextRound(MinecraftServer server, int nextRound, int prepTicks) {
        clearWave(server);
        round = Math.max(0, nextRound - 1);
        if (corePos != null) {
            state = WaveState.PREPARATION;
            countdownTicks = prepTicks;
        }
        setDirty();
    }

    /** Admin: kills every live wave mob and drops the queue, so the round ends and pays out. */
    public int killWave(MinecraftServer server) {
        int killed = 0;
        queue.clear();
        for (UUID id : List.copyOf(liveMobs)) {
            Entity mob = findEntity(server, id);
            if (mob != null) {
                mob.kill();
                killed++;
            }
        }
        liveMobs.clear();
        setDirty();
        return killed;
    }

    /** Admin and tests: forgets the Core, the portals and the current run. */
    public void reset(MinecraftServer server) {
        clearWave(server);
        state = WaveState.IDLE;
        round = 0;
        countdownTicks = 0;
        corePos = null;
        coreDimension = null;
        restoreCore = false;
        portals.clear();
        setDirty();
    }

    // ---- Wave mob bookkeeping -----------------------------------------------------------------

    public void onWaveMobGone(UUID id) {
        if (liveMobs.remove(id)) {
            setDirty();
        }
    }

    /** Adds a mob spawned outside the queue (for example by Splitting) to the current wave. */
    public void trackExtraMob(Mob mob) {
        if (state == WaveState.COMBAT) {
            liveMobs.add(mob.getUUID());
            waveTotal++;
            setDirty();
        }
    }

    // ---- Ticking ------------------------------------------------------------------------------

    public void tick(MinecraftServer server) {
        if (corePos == null || coreDimension == null) {
            return;
        }
        ServerLevel level = server.getLevel(coreDimension);
        if (level == null || !level.isLoaded(corePos)) {
            return;
        }
        if (restoreCore) {
            restoreCoreBlock(level);
        }
        if (hudDirty || ++hudTicker >= HUD_SYNC_TICKS) {
            hudTicker = 0;
            hudDirty = false;
            PacketDistributor.sendToPlayersInDimension(level, hudPayload(level));
        }
        if (state == WaveState.DEFEAT || (TdConfig.PAUSE_WHEN_EMPTY.get() && server.getPlayerCount() == 0)) {
            return;
        }
        switch (state) {
            case PREPARATION -> {
                if (--countdownTicks <= 0) {
                    startCombat(level);
                } else if (countdownTicks % 20 == 0) {
                    setDirty();
                }
            }
            case COMBAT -> tickCombat(level);
            default -> {
            }
        }
    }

    private void enterPreparation() {
        state = WaveState.PREPARATION;
        countdownTicks = TdConfig.PREPARATION_SECONDS.get() * 20;
    }

    private void startCombat(ServerLevel level) {
        round++;
        WaveDefinition wave = WaveDefinitions.forRound(round);
        int players = Math.max(1, level.getServer().getPlayerCount());

        modifiers.clear();
        if (round >= TdConfig.MODIFIERS_FROM_ROUND.get()) {
            modifiers.addAll(WaveModifier.roll(level.getRandom(), wave.modifierRolls()));
        }
        queue.clear();
        liveMobs.clear();
        waveTotal = 0;
        roundRoles.clear();
        for (WaveDefinition.SpawnGroup group : wave.groups()) {
            EnemyRole role = group.role().map(EnemyRoles::get).orElse(null);
            if (group.role().isPresent() && role == null) {
                TdCore.LOGGER.warn("Wave group uses unknown enemy role {}; spawning it without a role", group.role().get());
            }
            EntityType<?> entity = group.entity().orElse(role != null ? role.entity().orElse(null) : null);
            if (entity == null) {
                TdCore.LOGGER.warn("Wave group has no entity and its role {} sets none; skipping it", group.role().orElse(null));
                continue;
            }
            int count = scaledCount(group.count(), round, players);
            queue.add(new PendingSpawn(BuiltInRegistries.ENTITY_TYPE.getKey(entity), role != null ? role.id() : null, count,
                    group.burst(), group.intervalTicks(), group.delayTicks()));
            if (role != null) {
                roundRoles.add(role.id());
            }
            waveTotal += count;
        }
        reward = wave.reward();
        combatTicks = 0;
        state = WaveState.COMBAT;
        setDirty();

        MutableComponent msg = Component.translatable("message.tdcore.round_started", round, waveTotal).withStyle(ChatFormatting.RED);
        if (!modifiers.isEmpty()) {
            msg.append(Component.literal(" ")).append(modifierList().withStyle(ChatFormatting.DARK_PURPLE));
        }
        if (!roundRoles.isEmpty()) {
            msg.append(Component.literal(" ")).append(roleList());
        }
        broadcast(level.getServer(), msg);
        level.playSound(null, corePos, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4.0F, 1.0F);
    }

    /** count(r) = floor(c0 * (1 + a*r) * (1 + b*(p - 1))), at least 1. */
    public static int scaledCount(int baseCount, int round, int players) {
        double scaled = baseCount
                * (1.0 + TdConfig.COUNT_PER_ROUND.get() * round)
                * (1.0 + TdConfig.COUNT_PER_EXTRA_PLAYER.get() * (players - 1));
        return Math.max(1, Mth.floor(scaled));
    }

    private void tickCombat(ServerLevel level) {
        combatTicks++;
        int cap = TdConfig.MAX_LIVE_MOBS.get();
        List<BlockPos> active = activePortals(round);
        for (PendingSpawn spawn : queue) {
            if (combatTicks < spawn.nextTick || spawn.remaining <= 0) {
                continue;
            }
            int room = cap - liveMobs.size();
            if (room <= 0) {
                break; // held in the queue until mobs die
            }
            int n = Math.min(Math.min(spawn.burst, spawn.remaining), room);
            BlockPos portal = active.isEmpty() ? null : active.get(portalCursor++ % active.size());
            for (int i = 0; i < n; i++) {
                spawnMob(level, spawn.entity, spawn.role, portal);
            }
            spawn.remaining -= n;
            spawn.nextTick = combatTicks + spawn.interval;
            setDirty();
        }
        queue.removeIf(s -> s.remaining <= 0);
        if (queue.isEmpty() && liveMobs.isEmpty()) {
            finishRound(level);
        }
    }

    private void spawnMob(ServerLevel level, ResourceLocation typeId, @Nullable ResourceLocation roleId, @Nullable BlockPos portal) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(typeId);
        if (!(type.create(level) instanceof Mob mob)) {
            TdCore.LOGGER.warn("Wave entity {} is not a mob; skipping it", typeId);
            return;
        }
        BlockPos at = portal != null ? portal.above() : fallbackSpawnPos(level);
        double ox = portal != null ? (level.random.nextDouble() - 0.5) : 0.0;
        double oz = portal != null ? (level.random.nextDouble() - 0.5) : 0.0;
        mob.moveTo(at.getX() + 0.5 + ox, at.getY(), at.getZ() + 0.5 + oz, level.random.nextFloat() * 360.0F, 0.0F);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        if ((mob instanceof Zombie || mob instanceof AbstractSkeleton)
                && mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            mob.setDropChance(EquipmentSlot.HEAD, 0.0F);
        }
        EnemyRole role = EnemyRoles.get(roleId);
        if (role == null) {
            role = EnemyRoles.rollPromotion(level.random, type, round);
        }
        WaveMobs.prepare(mob, round, portal, 0, modifiers, false, role);
        if (level.addFreshEntity(mob)) {
            liveMobs.add(mob.getUUID());
            if (role != null && roundRoles.add(role.id())) {
                setDirty();
            }
        }
    }

    /** With no open Portal, mobs come from a random point on a ring around the Core. */
    private BlockPos fallbackSpawnPos(ServerLevel level) {
        double radius = Math.max(8, TdConfig.PORTAL_MIN_DISTANCE.get());
        double angle = level.random.nextDouble() * Math.PI * 2;
        int x = corePos.getX() + Mth.floor(Math.cos(angle) * radius);
        int z = corePos.getZ() + Mth.floor(Math.sin(angle) * radius);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, corePos.getY(), z));
    }

    private void finishRound(ServerLevel level) {
        MinecraftServer server = level.getServer();
        int cleared = round;
        for (ServerPlayer player : level.players()) {
            giveReward(level, player);
        }
        modifiers.clear();
        roundRoles.clear();
        waveTotal = 0;
        enterPreparation();
        setDirty();
        MutableComponent msg = Component.translatable("message.tdcore.round_cleared", cleared).withStyle(ChatFormatting.GREEN);
        if (reward.coins() > 0) {
            msg.append(" ").append(Component.translatable("message.tdcore.round_coins", reward.coins()).withStyle(ChatFormatting.GOLD));
        }
        broadcast(server, msg);
        level.playSound(null, corePos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private void giveReward(ServerLevel level, ServerPlayer player) {
        if (reward.coins() > 0) {
            ItemStack coins = new ItemStack(TdRegistries.COIN.get(), reward.coins());
            if (!player.addItem(coins)) {
                player.drop(coins, false);
            }
        }
        reward.lootTable().ifPresent(id -> {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, player.position())
                    .withParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.GIFT);
            for (ItemStack stack : table.getRandomItems(params)) {
                if (!player.addItem(stack)) {
                    player.drop(stack, false);
                }
            }
        });
    }

    private void restoreCoreBlock(ServerLevel level) {
        restoreCore = false;
        level.setBlockAndUpdate(corePos, TdRegistries.CORE.get().defaultBlockState());
        if (level.getBlockEntity(corePos) instanceof CoreBlockEntity core) {
            core.setHealth(Mth.ceil(core.getMaxHealth() * TdConfig.RESTART_CORE_HEALTH.get()));
        }
        setDirty();
    }

    /** Removes every live wave mob and the spawn queue. */
    private void clearWave(MinecraftServer server) {
        for (UUID id : List.copyOf(liveMobs)) {
            Entity mob = findEntity(server, id);
            if (mob != null) {
                mob.discard();
            }
        }
        liveMobs.clear();
        queue.clear();
        modifiers.clear();
        roundRoles.clear();
        waveTotal = 0;
    }

    @Nullable
    private static Entity findEntity(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    // ---- HUD ------------------------------------------------------------------------------------

    /** "Roles: Digger, Brute", each in its role colour. */
    private MutableComponent roleList() {
        MutableComponent list = Component.translatable("message.tdcore.round_roles").withStyle(ChatFormatting.GRAY);
        int i = 0;
        for (ResourceLocation id : roundRoles) {
            EnemyRole role = EnemyRoles.get(id);
            list.append(i++ > 0 ? Component.literal(", ").withStyle(ChatFormatting.GRAY) : Component.literal(" "));
            list.append(role != null ? role.displayName() : Component.literal(id.toString()));
        }
        return list;
    }

    private MutableComponent modifierList() {
        MutableComponent list = Component.literal("[");
        for (int i = 0; i < modifiers.size(); i++) {
            if (i > 0) {
                list.append(", ");
            }
            list.append(Component.translatable(modifiers.get(i).translationKey()));
        }
        return list.append("]");
    }

    public WaveHudPayload hudPayload(ServerLevel level) {
        int hp = 0;
        int maxHp = 0;
        if (corePos != null && level.getBlockEntity(corePos) instanceof CoreBlockEntity core) {
            hp = core.getHealth();
            maxHp = core.getMaxHealth();
        }
        int remaining = liveMobs.size() + queue.stream().mapToInt(s -> s.remaining).sum();
        int shownRound = state == WaveState.COMBAT ? round : round + 1;
        List<WaveHudPayload.PortalView> views = new ArrayList<>();
        for (BlockPos portal : portals.keySet()) {
            int unlock = unlockRoundOf(portal);
            views.add(new WaveHudPayload.PortalView(portal, state != WaveState.DEFEAT && unlock > 0 && unlock <= shownRound));
        }
        return new WaveHudPayload(state, shownRound, countdownTicks,
                remaining, waveTotal, modifiers.stream().map(WaveModifier::id).toList(),
                state == WaveState.COMBAT ? roundRoles.stream().map(ResourceLocation::toString).toList() : List.of(),
                hp, maxHp, isCoreLocked(), corePos != null ? corePos : BlockPos.ZERO, views);
    }

    // ---- Accessors ------------------------------------------------------------------------------

    public WaveState getState() {
        return state;
    }

    public int getRound() {
        return round;
    }

    public int getCountdownTicks() {
        return countdownTicks;
    }

    @Nullable
    public BlockPos getCorePos() {
        return corePos;
    }

    @Nullable
    public ResourceKey<Level> getCoreDimension() {
        return coreDimension;
    }

    public int getLiveMobCount() {
        return liveMobs.size();
    }

    public int getWaveTotal() {
        return waveTotal;
    }

    public List<WaveModifier> getModifiers() {
        return List.copyOf(modifiers);
    }

    // ---- Saving -------------------------------------------------------------------------------

    private static final class PendingSpawn {
        final ResourceLocation entity;
        @Nullable
        final ResourceLocation role;
        int remaining;
        final int burst;
        final int interval;
        int nextTick;

        PendingSpawn(ResourceLocation entity, @Nullable ResourceLocation role, int remaining, int burst, int interval, int nextTick) {
            this.entity = entity;
            this.role = role;
            this.remaining = remaining;
            this.burst = burst;
            this.interval = interval;
            this.nextTick = nextTick;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Entity", entity.toString());
            if (role != null) {
                tag.putString("Role", role.toString());
            }
            tag.putInt("Remaining", remaining);
            tag.putInt("Burst", burst);
            tag.putInt("Interval", interval);
            tag.putInt("NextTick", nextTick);
            return tag;
        }

        @Nullable
        static PendingSpawn load(CompoundTag tag) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("Entity"));
            ResourceLocation role = tag.contains("Role") ? ResourceLocation.tryParse(tag.getString("Role")) : null;
            return id == null ? null : new PendingSpawn(id, role, tag.getInt("Remaining"), Math.max(1, tag.getInt("Burst")),
                    Math.max(1, tag.getInt("Interval")), tag.getInt("NextTick"));
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", 1);
        tag.putString("State", state.name());
        tag.putInt("Round", round);
        tag.putInt("Countdown", countdownTicks);
        if (corePos != null && coreDimension != null) {
            tag.putString("CoreDimension", coreDimension.location().toString());
            tag.put("CorePos", NbtUtils.writeBlockPos(corePos));
        }
        tag.putBoolean("RestoreCore", restoreCore);

        ListTag portalList = new ListTag();
        portals.forEach((pos, lane) -> {
            CompoundTag p = new CompoundTag();
            p.putLong("Pos", pos.asLong());
            ListTag laneTag = new ListTag();
            lane.forEach(w -> laneTag.add(LongTag.valueOf(w.asLong())));
            p.put("Lane", laneTag);
            portalList.add(p);
        });
        tag.put("Portals", portalList);

        ListTag live = new ListTag();
        liveMobs.forEach(id -> live.add(NbtUtils.createUUID(id)));
        tag.put("LiveMobs", live);
        ListTag queueTag = new ListTag();
        queue.forEach(s -> queueTag.add(s.save()));
        tag.put("Queue", queueTag);
        ListTag mods = new ListTag();
        modifiers.forEach(m -> mods.add(StringTag.valueOf(m.id())));
        tag.put("Modifiers", mods);
        ListTag roles = new ListTag();
        roundRoles.forEach(id -> roles.add(StringTag.valueOf(id.toString())));
        tag.put("Roles", roles);
        tag.putInt("WaveTotal", waveTotal);
        tag.putInt("CombatTicks", combatTicks);
        tag.putInt("RewardCoins", reward.coins());
        reward.lootTable().ifPresent(id -> tag.putString("RewardLoot", id.toString()));
        return tag;
    }

    public static WaveDirector load(CompoundTag tag, HolderLookup.Provider registries) {
        WaveDirector d = new WaveDirector();
        try {
            d.state = WaveState.valueOf(tag.getString("State"));
        } catch (IllegalArgumentException e) {
            d.state = WaveState.IDLE;
        }
        d.round = tag.getInt("Round");
        d.countdownTicks = tag.getInt("Countdown");
        if (tag.contains("CorePos")) {
            ResourceLocation dim = ResourceLocation.tryParse(tag.getString("CoreDimension"));
            d.corePos = NbtUtils.readBlockPos(tag, "CorePos").orElse(null);
            d.coreDimension = dim == null ? null : ResourceKey.create(Registries.DIMENSION, dim);
            if (d.corePos == null || d.coreDimension == null) {
                d.corePos = null;
                d.coreDimension = null;
                d.state = WaveState.IDLE;
            }
        }
        d.restoreCore = tag.getBoolean("RestoreCore");

        ListTag portalList = tag.getList("Portals", Tag.TAG_COMPOUND);
        for (int i = 0; i < portalList.size(); i++) {
            CompoundTag p = portalList.getCompound(i);
            List<BlockPos> lane = new ArrayList<>();
            ListTag laneTag = p.getList("Lane", Tag.TAG_LONG);
            for (Tag w : laneTag) {
                lane.add(BlockPos.of(((LongTag) w).getAsLong()));
            }
            d.portals.put(BlockPos.of(p.getLong("Pos")), lane);
        }

        for (Tag id : tag.getList("LiveMobs", Tag.TAG_INT_ARRAY)) {
            d.liveMobs.add(NbtUtils.loadUUID(id));
        }
        ListTag queueTag = tag.getList("Queue", Tag.TAG_COMPOUND);
        for (int i = 0; i < queueTag.size(); i++) {
            PendingSpawn s = PendingSpawn.load(queueTag.getCompound(i));
            if (s != null) {
                d.queue.add(s);
            }
        }
        ListTag mods = tag.getList("Modifiers", Tag.TAG_STRING);
        for (int i = 0; i < mods.size(); i++) {
            WaveModifier m = WaveModifier.byId(mods.getString(i));
            if (m != null) {
                d.modifiers.add(m);
            }
        }
        ListTag roles = tag.getList("Roles", Tag.TAG_STRING);
        for (int i = 0; i < roles.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(roles.getString(i));
            if (id != null) {
                d.roundRoles.add(id);
            }
        }
        d.waveTotal = tag.getInt("WaveTotal");
        d.combatTicks = tag.getInt("CombatTicks");
        d.reward = new WaveDefinition.Reward(tag.getInt("RewardCoins"),
                tag.contains("RewardLoot") ? java.util.Optional.ofNullable(ResourceLocation.tryParse(tag.getString("RewardLoot"))) : java.util.Optional.empty());
        return d;
    }
}
