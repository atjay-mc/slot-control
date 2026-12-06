# Slot Control: development

Notes for people who build, test or change the mod. Players want the [README](../README.md).

## Requirements
- Java 25. Set `JAVA_HOME` to a JDK 25, or put `org.gradle.java.home=/path/to/jdk-25` in your own `~/.gradle/gradle.properties` (the repo contains no personal paths).
- Node 22+ (only for the npm scripts, lint and the release planner; no npm packages are installed).
- No Minecraft account is needed: Loom runs the dev client offline.

## Scripts (`npm run ...`)
| Script | What it does |
|---|---|
| `build` | `./gradlew build`: compiles, runs the game tests, writes `build/libs/*.jar` (ignore the `-sources` jar) |
| `test` | `./gradlew runGameTest`: headless game tests in `src/gametest` |
| `lint` | `node scripts/lint.mjs` plus a strict Java compile (`-PlintStrict`) |
| `lint:fast` | only the JSON / metadata checks |
| `client` | `./gradlew runClient` (Mod Menu is loaded; the shared dev-only `dev_util` mod (the `../dev_util` folder) starts the client at GUI scale 5 and makes the world always noon with time frozen) |
| `client:fresh` | the same, with no worlds: `run/saves` is moved to `run/saves-backup/<time>`, never deleted |
| `client:new-world` | the same, after duplicating a dev world to `run/saves/sc_<minecraft_version>` (for example `sc_26.3`). `npm run client:new-world -- <world>` copies that world from `run/saves`; with no name it copies the most recently played one. The original is untouched and no second copy is made when a world for that version already exists. With no world to copy, nothing is created: make a new one in the game |
| `server` | `./gradlew runServer` |
| `release:dry` | shows the version CI would release next |

Manual checks the automated tests cannot do (screens, bindings, drag-painting, other mods) are in [CLIENT_CHECKLIST.md](CLIENT_CHECKLIST.md).

## Commits, versions and releases
CI decides the version and publishes the release; you only write commit messages and push. Do not add co-author lines to commit messages.
- `.github/workflows/release.yml` runs on every push to `main`: lint, game tests, build (the jar is kept as a workflow artifact). Then it plans a release from the commit messages since the last tag:
  - `feat!:` (or a `BREAKING CHANGE` line in the body) is a **major** release, `feat:` is **minor**, `fix:` / `perf:` / `revert:` is **patch**.
  - `docs:`, `chore:`, `ci:`, `test:`, `refactor:`, `style:`, `build:` alone make **no release**.
  - A release bumps `gradle.properties`, writes the `CHANGELOG.md` entry, commits `chore(release): vX.Y.Z [skip ci]`, tags it, and publishes a GitHub Release with the jar attached. The Minecraft suffix (`+26.3`) is part of the file name, not of the bump.
  - With no tag yet, the version already in `gradle.properties` is released as is.
- Force a bump: Actions > Release > Run workflow > `patch`, `minor` or `major`.
- `.github/workflows/ci.yml` runs lint, tests and build on pull requests and branches other than `main`.

## Dev-only mod
`../dev_util` (a folder next to the mod projects, shared by all of them, see its README) is the dev-only `dev_util` mod: a data pack that makes the test world noon with frozen time, and a client entrypoint (`DevUtilClient`) that sets GUI scale 5. `build.gradle` wires it in only if that folder exists (so CI and other clones build normally), on the run classpath only (`runtimeOnly sourceSets.dev.output`), and `npm run lint` compiles it with the strict settings when present. It is never part of the released jar.

## How it works
State is stored as 64-bit masks (one bit per slot) in three Fabric data attachments (locked, disabled, frozen) on the block entity (chest, barrel, hopper, dropper, dispenser, shulker box, crafter), the hopper minecart entity, and the player (copied on death). Breaking a chest removes its block entity, so its marks vanish with it. Shulker box marks travel on the item inside the vanilla `minecraft:custom_data` component under `slot_control`, so the item stays valid without the mod.

The server sends the marked-slot sets of a player's open menu whenever they change; the client mixin into `AbstractContainerScreen` draws them and handles the clicks (`TogglePinPayload`). The server validates against the menu the player really has open, like the Crafter's slot toggle.

| Rule | Where |
|---|---|
| Double-click "collect all" skips locked slots (own inventory too) and frozen container slots; a plain click always picks a stack up | `SlotMixin.mayPickup` (via `PinStore.collecting()`) |
| A marked slot is only emptied by a click. Locked, in your own inventory (slots 0-40: hotbar, inventory, armor 36-39, offhand 40) as in a container: shift-click and Ctrl+Q move/throw all but the last item, Q drops one while more than one is left (`InventoryMixin` does the same for the drop key with no screen), number-key swaps are refused; F (menu swap button 40, or the offhand key with no screen via `ServerGamePacketListenerImplMixin`) is allowed and the lock travels (`PinStore.swapLocks`, the click's own pick-up check no longer refuses locked slots); right-click equipping into a locked armor/offhand slot is refused (`EquippableLockMixin`). Container, locked: shift-click and Ctrl+Q move/throw all but the last item (the click runs with one item set aside, `Slot.remove(1)`), Q drops one while more than one is left, swaps are refused. Container, frozen: shift-click, Q and swaps take nothing. Double-click collect skips locked and frozen container slots (`PinStore.collecting()` read by `SlotMixin`) | `AbstractContainerMenuMixin`, `SlotMixin` |
| Q or F with no screen open on a locked selected slot | `InventoryMixin`, `ServerGamePacketListenerImplMixin` |
| Hoppers and hopper minecarts drain a locked slot down to 1 item and only insert matching items; frozen and disabled slots are untouchable | `BaseContainerBlockEntityMixin` (+ `CompoundContainerMixin`, `MinecartHopperMixin`) |
| A hopper's own output keeps the last item of a locked slot and never empties a disabled or frozen slot | `HopperEjectMixin` (vanilla path; Lithium may bypass it) |
| Droppers and dispensers never fire disabled or frozen slots, nor the last item of a locked slot | `DispenserSlotMixin` |
| Nothing can be placed into a disabled slot by hand, shift-click or swap | `BlockedSlotMixin` (`Slot.mayPlace`) |
| Comparators: by default a disabled slot counts as full (Crafter rule). With the comparator rule on for that kind (`SlotRules.comparator(ContainerKind)`; default on for droppers, dispensers and crafters, off elsewhere) disabled slots are left out and the signal is worked out from the remaining slots (15 if all are disabled), locked slots count item count - 1, and FROZEN is unavailable (`PinStore.frozenUnavailable`) | `ComparatorMixin` |
| Per-container switches: every kind (`ContainerKind`: chest, barrel, hopper incl. minecart, dropper, dispenser, shulker box, crafter, player) has its own lock / disable / freeze / redstone switches in `config/slot_control_rules.json` (the first versions' flat keys are still read). Crafter and player only have lock | `SlotRules`, `ContainerKind` |
| `/slotcontrol` command: show (clickable chips) and change the same switches, `reset`; changing needs gamemaster permission | `SlotCommands` |
| Crafter, locked slot = recipe placeholder: hoppers only insert the same item, the comparator doesn't count a lone reference item (rule on), and a crafter with locked slots only crafts when every locked slot holds at least 2 items (otherwise the recipe lookup gets an empty input, so vanilla shows its usual failed effect). Vanilla's "take one from every slot" then always leaves the reference | `CrafterLockMixin`, `CrafterReferenceMixin` |
| Hopper "locked slots output first" (switch `output`, hopper only, default off): `HopperOutputFirstMixin` injects at the head of `ejectItems` and moves one surplus item of a locked slot to the faced container before vanilla's slot order; `BaseContainerBlockEntityMixin.canTakeItem` refuses pulls of that surplus while the output can take it (`PinStore.lockedOutputWins`, unless the puller is the output itself). Lithium may bypass the eject part | `HopperOutputFirstMixin`, `BaseContainerBlockEntityMixin`, `PinStore` |
| Shelves write straight into the player's inventory, so `ShelfLockMixin` leaves locked hotbar slots alone: the single swap (unpowered shelf) is refused when the selected slot is locked, and the powered/chain swap skips locked slots (the paired shelf slot keeps its item). With the `swap` rule on (shelf kind, default off) a powered shelf's swap includes locked slots and swaps the lock marks too (marks live in the shelf's `PINS` attachment, bit = shelf slot); they are cleared when the shelf is depowered (`neighborChanged`), the rule is off, or the block entity goes | `ShelfLockMixin`, `PinStore.shelfLock` |
| Creative mode: the player's own inventory locks are inactive (not shown, enforced or changeable; marks are kept and return in survival/adventure). `PinStore.inactive` is checked in `mask`, `isPinnedServer`, `toggle` and `supports`, the tick sync resyncs on a game mode change, and shelf swaps skip creative players. Container marks are unaffected. Not configurable | `PinStore`, `SlotControl`, `ShelfLockMixin` |
| Fill unfinished stacks first (switch `stack`, ONE switch for all containers with slots except the crafter, stored under `containers`, default on): `HopperFillMixin` replaces the slot order of `HopperBlockEntity.addItem` (hoppers, droppers and dispensers insert through it): a first pass merges into unfinished stacks of the same item, then vanilla's `tryMoveInItem` order for the rest, so locks and the other slot rules still apply. Lithium may bypass it | `HopperFillMixin` |
| Rule `keep` (player kind, default off): the last item of a locked, stackable stack in hand can't be placed or used (`ItemStack.useOn` / `use` return FAIL on client and server; tools are unstackable so unaffected) | `KeepLastItemMixin`, `PinStore.keepsLastItem` |
| Rule `hold` (player kind, default off): a locked own-inventory slot keeps its whole count. `AbstractContainerMenuMixin` returns early for swaps/Q/Ctrl+Q/shift-click on it (whole-stack shift-click inside the inventory screen stays), `InventoryMixin` returns EMPTY for the no-screen drop, and `PinStore.keepsLastItem` refuses use/place for any stackable count. `SlotRules.keepLastItem()` returns `keep && !hold`, so the synced keep value is already the effective one; `PinSyncPayload` carries `holdAll` too | `AbstractContainerMenuMixin`, `InventoryMixin`, `KeepLastItemMixin`, `PinStore.holdRule` |
| Rule `death` (player kind, default off): `DeathKeepMixin` wraps `Inventory.dropAll` (called only when keepInventory is off): active locked stacks are set aside, the rest drops, the locked ones are put back; `SlotControl` registers `ServerPlayerEvents.COPY_FROM` (not alive, keepInventory off) and `PinStore.carryLockedOver` moves them into the new inventory. The `PINS` attachment already uses `copyOnDeath`, so the marks come along.| `DeathKeepMixin`, `SlotControl`, `PinStore` |
| Middle-click refill (part of rule `keep`): client `PickBlockMixin` (on `Minecraft.pickBlockOrEntity`) sends `RefillPayload` when the selected hotbar slot is locked with 1 stackable item and the main inventory has more, and cancels vanilla's pick block; the server runs `PinStore.refillSelected` (validates the rule, the lock and the count) | `PickBlockMixin`, `RefillPayload`, `PinStore.refillSelected` |
| Shulker marks travel with the item | `ShulkerPinComponentsMixin`, `ShulkerBoxBlockMixin` |

Hopper hooks sit on the `Container` methods that both vanilla and Lithium hoppers call, so no Lithium-specific code is needed. Internal names still use `block` / `BLOCKS` for the disabled state (saved data and the old `block` rules key stay compatible).

Visual hint: `PinSyncPayload` carries a `hopperLocked` flag (`PinStore.hopperLocked`: a hopper block with `ENABLED=false`, or a switched-off hopper minecart; slot 0 of a hopper menu is the hopper). The server re-sends when it changes, and the client draws locked slots in the frozen colour while it is set. No mechanics depend on it. The payload also carries the server's `keep` rule (`keepLastItem`) so the client predicts placing and middle-click refills from the server's value, never from its own local rules file. The payload changed, so client and server need the same mod version.
