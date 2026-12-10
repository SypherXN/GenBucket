# Modifications to GenBucket

## Bottom slab generation update (2026-11-15)

`BlockUtil.set` now writes fresh Bukkit block data without physics, explicitly
sets slab data to `Slab.Type.BOTTOM`, and checks the resulting slab type.
This applies to initial placement and all generated blocks in both directions.
The server project's `scripts/modern-sakura/prepare-genbucket-types.py` prepares
15 material/direction definitions with zero placeholder prices. Live slab
placement and patch behaviour still require in-game checks; compilation alone
does not establish runtime correctness.

GENBUCKET is licensed under the GNU General Public License v3.0 (see `LICENSE`).
This file carries the prominent notice required by GPLv3 section 5(a).

## Provenance

| Step | Source | Notes |
|------|--------|-------|
| Upstream | `myattaw/GenBucket` | original plugin, authors Rages and Driftay |
| Fork | `SypherXN/GenBucket` | intermediate fork |
| This copy | `C:\Users\mattg\projects\GenBucket` | private adaptation, 2026-11-15 |

All original copyright notices, author credits (`Rages`, `Driftay`, retained in
`plugin.yml`) and the `LICENSE` file are preserved. This project remains GPLv3.

## Modification date

2026-11-15

## Purpose

Run the plugin unchanged in behaviour on a private factions server running
Minecraft 26.2 (Sakura 3.2.1+26.2, Java 25) with SaberFactions 4.2.5,
EssentialsX economy via VaultUnlocked 2.20.3 and WildStacker 2026.2, and
close the correctness gaps that configuration alone cannot close.

## Changes

### Build

- Reactor reduced to `api`, `core`, `plugin`. The `nms-v1_8_R3`,
  `nms-v1_21_R3` and `nms-v1_21_R5` modules are no longer built (sources left
  in place for history) because no version specific block writer is used any
  more.
- Removed the `org.spigotmc:spigot` snapshot dependencies, the SpecialSource
  remap plugins and the `XSeries` dependency.
- The build now compiles against the runtime it targets: `tools/build.ps1`
  installs `me.samsuik.sakura:sakura-api:26.2` (from the server's `libraries`),
  SaberFactions 4.2.5 and VaultUnlocked 2.20.3 (from the server's `plugins`),
  and the matching Kyori Adventure set, into the local Maven repository. Each is
  installed with a generated, dependency-free descriptor so the plugin jars'
  embedded build POMs (whose parents are not published) are never resolved.
  Nothing comes from Spigot BuildTools or JitPack.
- Sakura's API jar is thin, so `adventure-api`, `adventure-key`,
  `examination-*`, Guava, Gson, JetBrains annotations and `bungeecord-chat`
  (needed only because `CommandSender` declares `BaseComponent` overloads) are
  declared as `provided` compile-time dependencies.
- Compile target changed from Java 21 to Java 25.
- CombatLogX and WorldGuard support are resolved reflectively, removing the
  CombatLogX/BlueSlimeCore and WorldGuard/WorldEdit dependencies.
- `GeneratorData` existed in both `api` and `core`; the `core` copy is retired
  (comment-only file) so there is a single class and the shaded jar has no
  duplicate.

### Block writes

- `com.reliableplugins.genbucket.util.BlockUtil` replaces all NMS block writes
  with `Block#setType(Material, false)`. No physics is requested, so cannon and
  redstone behaviour is unchanged; nothing else about block placement changed.

### Permissions and claims

- `hook.BuildCheckHook` is now the single permission entry point and is called
  on placement *and* for every generated block, so a claim that changes hands
  mid-generation stops the bucket.
- `policy.PlacementPolicy` is a pure decision table: unknown claim data denies
  (fail closed), SafeZone and WarZone always deny, faction role/permission
  denials deny, wilderness is opt-in.
- `FactionUUIDCheck` (SaberFactions 4.2.5) reads SafeZone/WarZone and the
  player's faction explicitly and additionally consults Saber's canonical
  `FactionsBlockListener.playerCanBuildDestroyBlock`. `ModernFactionsUUIDCheck`
  and `WorldGuardCheck` were converted to the same fact-reporting shape.

### Economy

- `hook.VaultHook` resolves the `Economy` service through the Bukkit services
  manager instead of matching a plugin name (VaultUnlocked reports itself as
  `Vault`, EssentialsX is the provider).
- `policy.Purchase` enforces the order: permission checks, then affordability,
  then withdrawal. A missing economy provider refuses paid buckets instead of
  making them free. Exact balance (`balance == cost`) succeeds.
- Charging now happens after the claim checks and before `GenBucketPlaceEvent`,
  and any placement abandoned after charging (cancelled event, un-replaceable
  target block) is refunded.

### Bucket identity and stacking

- GenBucket items carry a persistent data tag (`genbucket:bucket-type`).
  Display names remain a fallback for already-issued items but are no longer
  the primary identifier. Stacking plugins rewrite display names; they do not
  rewrite persistent data.
- WildStacker merges bucket items only when `ItemStack.isSimilar`, so tagged
  buckets of different types cannot merge into one another.

### Restart and interruption

- Running generators are saved with the owner's UUID instead of a live
  `Player` reference. After a restart a generator resumes only when its owner
  is online; otherwise it holds position instead of generating unchecked.
  All generator types are saved, not only vertical ones.
- Generation is skipped entirely while paused instead of advancing indexes.

### Fixed defects

- `CommandGive` gave the item to the sender instead of the target and ignored
  the amount argument.
- `CommandTest` had an inverted world-whitelist check and would throw when the
  `cobblevertical` bucket was not configured.
- `/gb` command interception used a precedence bug that cancelled `/genbucket`
  for everyone.
- `MainMenu` handed out the live menu `ItemStack` by reference and let any
  player mint buckets for free; it now builds a tagged copy and requires
  `genbucket.menu`.
- `GenBucketManager` no longer throws when a saved generator's world or bucket
  type no longer exists.

### Configuration

- Removed the obsolete `settings.version` and `settings.optimize-block-place`
  keys (logged as obsolete if present).
- Added `player-cant-gen-in-combat` and `gen-refunded` messages.
- `bucket-size` now works for vertical buckets as well (default 500).
- `plugin.yml` declares the permission nodes used in code.

## Not changed

- Cannon physics. No physics is applied to generated blocks in either the old
  NMS path or the new Bukkit path.
- Generation geometry (vertical downward from the placed block, horizontal
  along the clicked face), pricing semantics (cost per placement) and the
  tick-based scheduler.

## Review fixes (second pass)

- Fail-closed is now unconditional: with no working protection integration
  every change is refused. The earlier config escape hatch was removed because
  only the integration can report SafeZone/WarZone.
- Region adapters (WorldGuard) no longer narrow the faction-derived wilderness
  and same-faction facts; only claim-classifying sources do.
- Own-faction-only mode also requires `!wilderness`, because a factionless
  player can carry the wilderness faction id.
- Materials and the target block are validated before charging, and
  `BlockUtil.set` now reports whether the write took effect; a placement that
  did not write is refunded instead of silently charging.
- Refund failure is reported to the player and logged for manual correction.
- Both API events gained the static `getHandlerList()` Bukkit requires, so
  listener registration and cancellation work.
- Placement is processed at `HIGH` priority so earlier protection handlers can
  cancel first, and the permission verdict is recomputed after the event
  (listeners can move claims or disconnect the owner).
- Bucket consumption uses the hand that fired the event, not always the main
  hand.
- A bucket whose persistent tag no longer matches a configured entry is
  treated as retired instead of being re-identified by display name.
- `max-buckets` caps the buckets advanced per run (a bucket skipped by a check
  does not advance); `max-buckets: 1` advances exactly one. Leftover work
  resumes next run, bounded by the 3 ms per-run time budget.

Known residual, by design: WorldGuard 6 is checked through the legacy
`canBuild(Player, Location)`, and WorldGuard 7 through its region query
(`getRegionContainer().createQuery().testBuild(...)`) resolved reflectively;
if neither resolves the check fails closed and the placement is refused.
`/gen test` is an operator command that queues generators without charging.
