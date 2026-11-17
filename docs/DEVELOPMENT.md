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
| `client` | sets GUI scale 5 in `run/options.txt`, then `./gradlew runClient` (Mod Menu is loaded; the world is always noon, time frozen, from the dev-only data pack in `src/dev`) |
| `client:fresh` | the same, after deleting the dev worlds in `run/saves` |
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

## How it works
State is stored as 64-bit masks (one bit per slot) in three Fabric data attachments (locked, disabled, frozen) on the block entity (chest, barrel, hopper, dropper, dispenser, shulker box), the hopper minecart entity, and the player (copied on death). Breaking a chest removes its block entity, so its marks vanish with it. Shulker box marks travel on the item inside the vanilla `minecraft:custom_data` component under `slot_control`, so the item stays valid without the mod.

The server sends the marked-slot sets of a player's open menu whenever they change; the client mixin into `AbstractContainerScreen` draws them and handles the clicks (`TogglePinPayload`). The server validates against the menu the player really has open, like the Crafter's slot toggle.

| Rule | Where |
|---|---|
| A locked slot in the PLAYER inventory can't be picked up, dragged out or swapped | `SlotMixin.mayPickup` |
| Shift-click / Q / F / number-key swap on a locked player-inventory slot do nothing; Q on a locked slot in any container does nothing | `AbstractContainerMenuMixin` |
| Q or F with no screen open on a locked selected slot | `InventoryMixin`, `ServerGamePacketListenerImplMixin` |
| Hoppers and hopper minecarts drain a locked slot down to 1 item and only insert matching items; frozen and disabled slots are untouchable | `BaseContainerBlockEntityMixin` (+ `CompoundContainerMixin`, `MinecartHopperMixin`) |
| A hopper's own output keeps the last item of a locked slot and never empties a disabled or frozen slot | `HopperEjectMixin` (vanilla path; Lithium may bypass it) |
| Droppers and dispensers never fire disabled or frozen slots, nor the last item of a locked slot | `DispenserSlotMixin` |
| Nothing can be placed into a disabled slot by hand, shift-click or swap | `BlockedSlotMixin` (`Slot.mayPlace`) |
| A disabled slot counts as full on comparators | `ComparatorMixin` |
| Shulker marks travel with the item | `ShulkerPinComponentsMixin`, `ShulkerBoxBlockMixin` |

Hopper hooks sit on the `Container` methods that both vanilla and Lithium hoppers call, so no Lithium-specific code is needed. Internal names still use `block` / `BLOCKS` for the disabled state (saved data and the old `block` rules key stay compatible).
