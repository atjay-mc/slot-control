# Pinned Slots

Fabric mod (Minecraft 26.3, Fabric Loader 0.19.5+, Fabric API 0.165.0+26.3, Java 25). Required on client and server.

Each slot has four states:
- **Locked** (Alt + left-click, colored background): in a chest or barrel, a hopper drains the slot down to 1 item and never takes the last one, and only inserts matching items. In your own inventory, a locked slot is fully locked against shift-click, Q, F and pick-up.
- **Disabled** (Alt + right-click, shown like a Crafter's disabled slot; chests/barrels only): hoppers and golems can neither insert into nor extract from it, and, like a Crafter's disabled slot, nothing can be placed into it by hand or shift-click (taking items out is still allowed). Only an empty slot can be blocked; locking or freezing a filled slot is fine.
- **Frozen** (Alt + middle-click, or Alt + Shift + left-click; own color (default blue); chests/barrels/hoppers/droppers/dispensers/shulkers): the count is fixed. Hoppers cannot add or remove, droppers/dispensers never fire it, comparators read the real contents (good for exact signal strengths).
- **Normal**.
Players can add and take items freely in other containers (only Q-drop from a locked slot is refused). Left/right click again to clear a state.
Adds no blocks or items.

## Use
Everything is set under Options > Controls > Pinned Slots. Each state has two bindings: **Lock/Disable/Freeze Slot** is a key to hold (default Left Alt / Option; unbind it to need no key) and **Lock/Disable/Freeze Click** is what triggers it while hovering a slot, any key or mouse button (default left, right and middle click). Controls may show red conflict warnings with vanilla Attack/Use/Pick Block; that is harmless in container screens.
Pinned slots get a colored background, disabled slots show the Crafter's disabled-slot sprite, in screens and on the in-game hotbar. Change the color in Mod Menu > Pinned Slots > config, or edit `config/pinned_slots.json` (`"color": "#AARRGGBB"`). Supported: chests, trapped chests, double chests, barrels, hoppers, droppers, dispensers, hopper minecarts, shulker boxes (placed), and the player's main inventory + hotbar.

## Build
```
./gradlew build
```
Jar: `build/libs/pinned_slots-1.0.0+26.3.jar` (ignore the `-sources` jar). Drop it into `mods/`.
Gradle must run on Java 25. Set `JAVA_HOME` to a JDK 25, or put `org.gradle.java.home=/path/to/jdk-25` in your own `~/.gradle/gradle.properties` (the repo contains no personal paths).

**Drag-painting:** hold the key and the mouse button, then drag across slots: every slot you pass gets the same result as the first one (lock, disable or freeze on; or all cleared if the first slot was already set).

## Rules implemented (v1)
| Rule | Where |
|---|---|
| Player can't pick up / drag out / swap from a pinned PLAYER-INVENTORY slot (chests: unrestricted) | `SlotMixin.mayPickup` |
| Hoppers / hopper minecarts drain a pinned chest slot down to 1 item, never the last one | `BaseContainerBlockEntityMixin.canTakeItem` (+ `CompoundContainerMixin` for double chests) |
| Hoppers insert into a pinned slot only if the item matches (an empty pinned slot accepts anything) | `BaseContainerBlockEntityMixin.canPlaceItem` |
| Shift-click / Q / F on a pinned player-inventory slot do nothing; Q on a locked slot in any container does nothing | `AbstractContainerMenuMixin` |
| Q (no screen) drops nothing from a pinned selected slot | `InventoryMixin` |
| F (no screen) blocked when the selected slot is pinned | `ServerGamePacketListenerImplMixin` |
| Comparators: a disabled slot counts as full (like a Crafter's disabled slot); locked slots read normally | `ComparatorMixin` |
| Hopper / dropper / dispenser / shulker slots: same lock and disable rules as chests (hopper-in, hopper-out, comparators) | same mixins, via `PinStore.resolve` |
| A hopper's own output keeps the last item of a locked slot and never empties a disabled slot | `HopperEjectMixin` (vanilla path; Lithium may bypass it) |
| Dispensers/droppers never fire from a disabled slot, nor the last item of a locked slot | `DispenserSlotMixin` |
| Shulker pins travel with the item (stored in the vanilla `custom_data` component, so the item stays valid without the mod): break, pick up, place keeps them | `ShulkerPinComponentsMixin`, `ShulkerBoxBlockMixin` |
| Copper golems | untouched, see pinned items as normal contents |

Hopper hooks sit on the `Container` methods that both vanilla and Lithium hoppers call, so no Lithium-specific code is needed.
Storage: a Fabric data attachment (64-bit mask) on the chest/barrel block entity and on the player (copied on death). Breaking a chest removes its block entity, so its pins vanish with it.
Sync: the server sends the pinned-slot set of the open menu whenever it changes (no per-open hook needed).

## Manual test checklist
Run each once on vanilla, then again with Lithium installed (hoppers especially). Use a singleplayer world, and a LAN/dedicated server once for the packet checks.

**Pinning**
- [ ] Alt+left-click a chest slot: gold border appears. Click again: it disappears.
- [ ] Same for barrel, trapped chest, both halves of a double chest, a main-inventory slot, a hotbar slot.
- [ ] Alt+click on an unsupported slot (furnace, armor slot): nothing is pinned, no background.
- [ ] Rebind the key in Controls and confirm the new key works.
- [ ] Close and reopen the chest: pins and colors are still there. Quit and reload the world: still there.
- [ ] Two players with the same chest open: toggling by one shows up for the other.

**Hoppers** (chest -> hopper -> another chest)
- [ ] Pinned chest slot with 64 items: the hopper drains it down to exactly 1 and stops; other slots drain fully.
- [ ] Pinned slot with 1 item: the hopper takes nothing from it.
- [ ] Whole chest pinned (every slot has 1 reference item): hopper below leaves exactly the reference items.
- [ ] Unpin while the hopper is idle: it resumes and takes the last item (important with Lithium, which caches idle hoppers).
- [ ] Pin a slot while the hopper is running: it stops at 1.
- [ ] Hopper minecart under a pinned chest behaves the same. Double chest, pin in each half: both obey the rule.
- [ ] Hopper feeding INTO a chest: a pinned slot holding cobblestone accepts cobblestone and refuses dirt; an empty locked slot accepts anything.
- [ ] Disabled chest slot (Alt + right-click): hoppers neither fill nor drain it; the player can still use it; clicking again clears it; locking a disabled slot replaces the block (and the reverse).
- [ ] Copper golem delivering matching items into a pinned slot works.

**Players**
- [ ] In a chest, a pinned slot can be freely clicked, shift-clicked, dropped and swapped by the player (put in and take out), no restrictions.
- [ ] Pinned slot in the PLAYER inventory: pick-up, shift-click, Q (screen and no screen), F and double-click collect take nothing; placing the same item still works.
- [ ] After unpinning, the player-inventory slot works normally again.

**Persistence / misc**
- [ ] Player pins survive relog and death (keepInventory off, respawn).
- [ ] Break a pinned chest: all items drop, a new chest placed there has no pins.
- [ ] Comparator on a chest with only locked slots reads normal fullness. Each disabled slot adds a full slot to the reading (empty chest with 27 disabled slots reads 15); unblocking restores it, also with Lithium installed.
- [ ] Copper golem still sees and sorts using pinned items.
- [ ] Coexistence: load with Lithium, Easy Shulker Boxes, Bundle Upgrade, Tweakeroo, Jade, JEI and open a chest, inventory and a JEI overlay; no crashes or mixin errors in the log.

**v2 tests**
- [ ] Alt+click slots in a hopper, dropper, dispenser and a placed shulker box: lock (color) and disable (crafter look) both work and persist.
- [ ] Hopper A above hopper B with a locked slot in A: A keeps its last item. Disabled slot in A: nothing leaves it. A hopper feeding a locked hopper slot only inserts matching items.
- [ ] Dropper/dispenser with a locked slot holding 1 item: redstone pulse fires other slots only. Disabled slot is never fired. Only locked 1-item slots: it clicks without dispensing.
- [ ] Shulker with pins: break it (survival and creative pick-block), place it again: pins are back. Stacking two empty unpinned shulkers still works.
- [ ] Hopper under a shulker box respects locked/disabled slots; comparator on a shulker/hopper/dispenser counts disabled slots as full.
- [ ] Hopper minecart: pin its slots (Alt+click in its screen); a hopper above/below and the cart's own pickup respect lock/disable/freeze. Pins survive a world reload.
- [ ] Hover a pinned slot (empty or with an item): the tooltip shows Locked / Disabled / Frozen slot.
- Not covered: Easy Shulker Boxes works on shulker ITEMS directly in the inventory screen (no container menu, so no slots to pin); place the shulker to pin it. Both ESB and Bundle Upgrade only use vanilla components and screens, and this mod touches neither.

## Roadmap
Pins applied from inside Easy Shulker Boxes' item interactions.

**Frozen tests**
- [ ] Frozen slot with 5 items under a chest-fed hopper: nothing leaves, nothing is added. Comparator reads the real count. Player can still take/put.
- [ ] Disabled vs frozen: the same slot reads full on a comparator when blocked, real fullness when frozen.
- [ ] Dropper with a frozen slot never fires it. Frozen state survives breaking a shulker box.

## Settings and removing the mod
- `config/pinned_slots_rules.json` (`lock`, `disable`, `freeze`: true/false; an older `block` key still works) turns each state on or off; a state that is turned off can't be set and existing marks of it are ignored (kept, so re-enabling restores them). The server's file decides; the Mod Menu screen edits the local one.
- Removing the mod is safe: pins are Fabric attachments (unknown ones are skipped with a log warning) and shulker pins sit in vanilla `custom_data`; no blocks, items, or registry entries are added. Everything behaves as vanilla afterwards. Re-adding the mod restores pins that were not skipped.
- [ ] Drag-paint: hold Alt + left-button over several slots: all become locked; start on a locked slot and drag: they all clear. Same with right (disable) and middle (freeze). No item moves when releasing.

## Dev scripts (npm)
`npm run build` / `test` / `client` / `server` wrap Gradle (`./gradlew build`, `runGameTest`, `runClient`, `runServer`). `test` runs the headless game tests in `src/gametest`, no Minecraft account needed.
Releases: write commits as `feat: ...`, `fix: ...`, `docs: ...` (`feat!:` for a breaking change). `npm run release:dry` shows the next version and changelog; `npm run release` (or `release:patch|minor|major`) bumps `gradle.properties`, updates `CHANGELOG.md`, commits and tags `vX.Y.Z`. Do not add co-author lines to commit messages.

## CI and releases (GitHub Actions)
CI decides the version and publishes the release; you only write commit messages and push.
- `.github/workflows/release.yml` runs on every push to `main`: lint (`node scripts/lint.mjs` plus a strict Java compile), the game tests, and the build (the jar is kept as a workflow artifact). Then it plans a release from the commit messages since the last tag:
  - `feat!:` (or a `BREAKING CHANGE` line in the body) is a **major** release, `feat:` is **minor**, `fix:` / `perf:` / `revert:` is **patch**.
  - `docs:`, `chore:`, `ci:`, `test:`, `refactor:`, `style:`, `build:` alone make **no release**.
  - If there is a release, CI bumps `gradle.properties`, writes the `CHANGELOG.md` entry, commits `chore(release): vX.Y.Z [skip ci]`, tags it, and publishes a GitHub Release with the jar attached (the Minecraft suffix, e.g. `+26.3`, stays in the file name).
  - The first run, with no tag yet, releases the version already in `gradle.properties` (tag `v1.0.0`).
- Force a bump: Actions > Release > Run workflow > choose `patch`, `minor` or `major`.
- `.github/workflows/ci.yml` runs the same lint, tests and build on pull requests and on branches other than `main`.
- Locally: `npm run lint` runs the lint checks, and `npm run release:dry` shows the version CI would release next.
