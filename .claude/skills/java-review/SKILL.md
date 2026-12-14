---
name: java-review
description: >
  Java code review for the tdcore NeoForge 1.21.1 mod. Covers correctness, NeoForge patterns
  (event bus, registries, client/server separation, block entity sync), Java idioms (records,
  streams, Optional, concurrency), and project conventions. Use when asked to review Java code,
  a file, a feature, or the whole project.
allowed-tools: Read, Bash
---

# Java Code Review — tdcore (NeoForge 1.21.1)

This skill reviews Java source files in the tdcore project for correctness, safety, and adherence
to NeoForge and project conventions. Follow every phase in order.

---

## Severity labels

| Label | Meaning |
|---|---|
| 🔴 `[blocking]` | Bug, crash, or data loss — must fix before shipping |
| 🟡 `[important]` | Wrong pattern or likely bug — fix soon |
| 🟢 `[nit]` | Style, naming, or minor improvement — fix when convenient |
| 💡 `[suggestion]` | Optional improvement worth considering |
| 👍 `[praise]` | Non-obvious good decision, worth noting |

Do **not** flag things handled by the build (checkstyle, unused imports the compiler warns about,
formatting). Focus on logic, safety, and patterns.

---

## Phase 1 — Context (1–2 min)

Before reading any code, run:

```bash
git diff main --stat
```

Then answer:
- What feature or bug does this change address?
- Which systems does it touch (block entity, client screen, registry, event, compat)?
- Are game tests affected? Run `./gradlew compileTestJava` to verify they still compile.

---

## Phase 2 — High-level review

Scan the changed files for structural issues before reading line by line.

### Architecture
- [ ] Common code (non-`client` package) must never import `net.minecraft.client.*` or reference
  `Minecraft.getInstance()`. That crashes dedicated servers.
- [ ] Client-only code must live in the `client` package or a `*ClientCompat` class, only reached
  via `ModList.get().isLoaded(...)` guards in `TdClient`.
- [ ] Compat code (Create, Ars Nouveau) must be in the matching `compat/<mod>/` package and only
  loaded when the mod is present.

### Registries
- [ ] All game objects (blocks, items, entities, block entities, menus, …) must be registered via
  `DeferredRegister` and accessed through their `Supplier`/`DeferredHolder`. Never call
  `Registry.register(...)` directly.
- [ ] `DeferredRegister.register(bus)` must be called in the mod constructor or `@Mod` class, not
  in a static initialiser.

### Event bus
- [ ] `@SubscribeEvent` methods must be on the **correct bus**: game events on the NeoForge bus,
  mod lifecycle events (`FMLClientSetupEvent`, `RegisterEvent`, …) on the **mod** bus.
- [ ] `@EventBusSubscriber` classes must declare `modid = TdCore.MOD_ID` and, for client-only
  classes, `value = Dist.CLIENT`.

---

## Phase 3 — Line-by-line review

Work through each changed method. Apply the checks below.

### NeoForge block entity patterns

**Client packet sync**
Block entities that display data in a GUI must include that data in the client packet (`clientPacket = true`).
The pattern:
```java
@Override
protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
    super.write(tag, registries, clientPacket);
    // fields needed by the client screen go OUTSIDE the !clientPacket guard
    tag.put("DisplayData", ...);
    if (!clientPacket) {
        // server-only fields (cooldowns, transient state)
    }
}
```
🔴 `[blocking]` A screen reading a field that is only written under `!clientPacket` will always show
stale/zero data on the client.

**sendData() placement**
Call `sendData()` (or `notifyUpdate()`) after any state change that the client must see. Hot paths
(e.g. every shot) should avoid `sendData()` to prevent packet floods; track a flag and only sync on
state *transitions* (manned → unmanned).

**Level null guard**
`sendData()` checks `level instanceof ServerLevel` internally, but `level` can be null during early
load. Never call `level.isClientSide()` without a null check first.

### NeoForge entity patterns

**Entity data sync**
Custom fields on entities (post position, training state, unit class) must use `EntityDataAccessor`
(`SynchedEntityData`) to be readable on the client. A plain `private BlockPos post` field is NOT
synced — client code reading it always gets null/default.

🔴 `[blocking]` Avoid calling entity methods that depend on unsynced fields from client-side
rendering or screen code. Either sync the data or compute it server-side and cache the result in
the block entity / a synced entity data key.

**Tick performance**
Entity and block entity ticks run every game tick (20/s). Flag:
- Expensive entity searches (`getEntitiesOfClass`) called every tick without throttling.
- `sendData()` called every tick unconditionally.
- `setChanged()` called every tick (schedules disk writes).

Preferred pattern: throttle with `if (level.getGameTime() % N == 0)`.

### Java idioms

**Null handling**
- Prefer `@Nullable` annotation + null check over unchecked returns.
- Use `Optional` only as a **return type**, never as a field or parameter.
- Chain Optional: `.map(...).orElse(...)` instead of `isPresent()` + `get()`.

**Records for data carriers**
Use `record` for small, immutable data holders (e.g. upgrade entries, stat tuples). No need for
hand-written equals/hashCode/toString.

```java
// good
public record UpgradeEntry(String itemId, List<StatModifier> modifiers, String descKey) {}
```

**Switch expressions (Java 17+)**
Prefer `switch` expressions with arrow syntax over `if-else` chains on enums or sealed types.

```java
// good
int result = switch (operation) {
    case FLAT -> (int) amount;
    case MULTIPLY -> (int) (base * amount);
};
```

**Stream API**
- Avoid Streams for simple loops — a `for` loop is clearer and faster for small collections.
- Never call `.get()` on an `Optional` without an `isPresent()` guard; use `.orElse()` or `.map()`.
- Prefer `.toList()` (Java 16+, unmodifiable) over `Collectors.toList()`.

**Collections**
- Use `List.of(...)` / `Map.of(...)` for immutable constants.
- Use `List.copyOf(...)` / `Map.copyOf(...)` when wrapping a mutable collection.
- In shared/multithreaded contexts use `ConcurrentHashMap`; never use `HashMap` across threads.

**Exception handling**
- Never swallow exceptions silently (`catch (Exception e) {}`).
- Use specific exception types. Log with the mod's logger, not `System.out` / `e.printStackTrace()`.
- 🟡 `[important]` If a registry lookup or cast can fail, guard it with `instanceof` or `Optional`.

**Constants and magic values**
- Extract literal numbers/strings that have business meaning into named `static final` constants.
- 🟢 `[nit]` Magic tick counts (20, 100, …) should be a named constant explaining what they mean.

### Resource management and performance

- Never allocate new objects in a hot tick path (every-tick or every-shot). Cache reusable objects.
- Item stack comparisons: use `stack.is(item)` / `stack.is(tag)`, not `stack.getItem() == item`.
- Block position arithmetic: prefer `BlockPos.offset(dx, dy, dz)` over manual `new BlockPos(x, y, z)`.
- AABB inflation: prefer `.inflate(r)` over manually constructing min/max corners.

### Client rendering (Screen / HUD)

- 🔴 `[blocking]` Never call server-only methods from `render()` or `tick()` in a `Screen`. Check
  with `level.isClientSide()` where the level is accessible, or gate the call with `!(level instanceof ServerLevel)`.
- Rendering methods (`renderBackground`, `render`, `renderTooltip`) must call `super` in the
  correct order to avoid z-fighting and overlay clipping.
- Matrix transforms (`pose().pushPose()` / `popPose()`) must be paired. A missing `popPose()` will
  corrupt all subsequent rendering.

### Lang keys and localisation

- Every player-visible string must have a lang key in `en_us.json` and `pt_br.json`.
- 🟡 `[important]` Hardcoded English strings in `Component.literal("...")` are a localisation bug.
- Format strings with `%s`/`%d` placeholders must be passed as varargs to `Component.translatable`,
  not concatenated.

---

## Phase 4 — Summary and decision

After completing the review, state one of:

**✅ Approve** — no blocking issues found, code is correct and follows project patterns.

**💬 Comment** — no blocking issues, but important or nit-level points worth addressing.

**🚫 Request changes** — one or more 🔴 blocking issues must be fixed first.

Then give a grouped list of findings:

```
🔴 [blocking]
  - <file>:<line> — <what is wrong and why it matters>

🟡 [important]
  - <file>:<line> — <what is wrong>

🟢 [nit]
  - <file>:<line> — <minor point>

💡 [suggestion]
  - <optional improvements>
```

If there is nothing to report in a tier, omit it. Keep each finding to one line. If a fix is
non-obvious, add a one-line "Fix:" hint below the finding.

---

## Project conventions (quick reference)

| Convention | Detail |
|---|---|
| Package structure | `registry/`, `wave/`, `barracks/`, `unit/`, `stat/`, `guide/`, `client/`, `compat/<mod>/`, `net/` |
| Mod ID constant | `TdCore.MOD_ID` = `"tdcore"` |
| Resource location helper | `TdCore.id("name")` |
| Color palette | `WaveHudLayer.GOLD/SPARK/CYAN/ROSE/MUTED/TEXT` (all `public static final int`) |
| Frame sprite | `WaveHudLayer.FRAME` (`ResourceLocation`) |
| Client screen opener pattern | `static volatile Consumer<BlockPos>` on the block, registered in `CreateClientCompat.registerScreenOpeners()` |
| Guide book opener | `GuideBook.setOpener(Runnable)` called in `TdClient.clientSetup` |
| Coin costs | Soldier 20, Archer 30, Cleric/Engineer 40, Mage 120 |
| Stat modifier IDs | `TdCore.id("upgrade_<name>")` |
