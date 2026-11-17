# Slot Control

Mark slots in your chests, hoppers, droppers and more so that hoppers, droppers and comparators treat them the way you want. No new blocks or items: you just hold a key and click a slot.

- **Locked:** a hopper always leaves the last item behind, and only puts matching items back. A permanent "reference item" for sorting systems.
- **Disabled:** the slot is switched off, like a Crafter's disabled slot. Nothing goes in or out through hoppers, and a comparator reads it as full.
- **Frozen:** the item count is fixed. Hoppers can't add or remove, droppers never fire it, and comparators read the real contents. Great for exact redstone signal strengths.

Works on chests, trapped chests, double chests, barrels, hoppers, droppers, dispensers, hopper minecarts and placed shulker boxes. Locking also works on your own inventory and hotbar, to keep items from being moved or dropped by accident.

## Install
1. Install [Fabric Loader](https://fabricmc.net/use/) 0.19.5 or newer and [Fabric API](https://modrinth.com/mod/fabric-api) 0.165.0 or newer for Minecraft 26.3 (Java 25).
2. Download the jar from the [Releases page](https://github.com/adjay-mc/slot-control/releases) (the file without `-sources`) and put it in your `mods` folder.
3. On a multiplayer server, install it on the server **and** on every player's game. In singleplayer, just install it.
4. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) adds a settings screen for colours and switches.

## How to use
Hold **Left Alt** (**Option** on a Mac) and click a slot in a container screen:

| Click | Result |
|---|---|
| Left-click | Locked (gold) |
| Right-click | Disabled (Crafter look) |
| Middle-click | Frozen (blue) |

Click the same slot again to clear it. You can also **hold the key and the mouse button and drag across slots**: every slot you pass gets the same result as the first one, so you can paint a whole row. Hover a marked slot to see "Locked slot", "Disabled slot" or "Frozen slot". Marked slots are tinted in the container and on your hotbar.

On a Mac without a middle button, bind another click for Frozen (see Settings below).

### What each state does
| | Hoppers and droppers | Comparators | You, by hand |
|---|---|---|---|
| **Locked** | A hopper takes items out until one is left, never the last. It only inserts the same item. Droppers and dispensers never fire the last item. | Read normally | Free to take and place. Throwing with Q is refused. |
| **Disabled** | Nothing goes in or out. Never fired by droppers or dispensers. | Read as full | You can take items out, but nothing can be placed in, including by shift-click. |
| **Frozen** | Nothing goes in or out. Never fired by droppers or dispensers. | Read the real items | Free to take and place |

A slot can only have one state at a time. A slot that holds items can't be disabled (like a Crafter slot); empty it first. Locked and frozen work on slots that are full.

### Your own inventory
Only **Locked** is available on your inventory and hotbar. A locked slot can't be shift-clicked, thrown with Q, swapped with F or a number key, or picked up. It's a way to protect your best tool from stray clicks.

### Shulker boxes
Marks on a placed shulker box stay on the box when you break it and carry it, and come back when you place it again.

## Settings
**Controls:** Options > Controls > Slot Control has six bindings.
- *Lock Slot*, *Disable Slot*, *Freeze Slot*: the key to hold. Default Left Alt / Option. Unbind one to need no key.
- *Lock Click*, *Disable Click*, *Freeze Click*: what triggers the state while you hover a slot. Any mouse button or keyboard key. Default left, right and middle click.
- Controls may show red conflict warnings against Attack, Use or Pick Block. That's harmless in container screens.

**Mod Menu > Slot Control:**
- Turn Locked, Disabled or Frozen **ON or OFF**. A state that is off can't be set and existing marks of it are ignored (they're kept, so turning it back on restores them). Handy if you only want one of them.
- Change the **colours** of locked and frozen slots (`#RRGGBB` or `#AARRGGBB`).
- On someone else's server the ON/OFF switches are read-only: the server's settings apply.

**Config files** (in the `config` folder):
- `slot_control.json`: `color` and `frozenColor`.
- `slot_control_rules.json`: `lock`, `disable`, `freeze` as `true` / `false`. On a server, edit this file; changes apply within a few seconds, no restart.

## Good to know
- Anyone who can open a container can mark its slots, just like a Crafter's slots. The marks belong to the block, so everyone sees the same thing.
- Breaking a chest drops its items and removes its marks.
- Easy Shulker Boxes works on shulker items in the inventory screen, which has no slots to mark: place the box to mark it. Bundle Upgrade needs nothing special. Lithium is supported.
- Works nicely with [Bundle References](https://github.com/adjay-mc/bundle-references).

## Removing the mod
Safe at any time. No blocks, items or registry entries are added, so your world loads as vanilla (the log may mention unknown saved data, which is skipped). Shulker boxes stay valid. Adding the mod back restores the marks.

## Problems
Check the [troubleshooting notes](#faq) below, then open an [issue](https://github.com/adjay-mc/slot-control/issues) with your game log.

## FAQ
**Alt + click does nothing.** Hold the key and click a slot of a supported container. On a Mac use Option. Check Options > Controls > Slot Control in case you changed a binding.

**I can't disable a slot.** Only an empty slot can be disabled. Empty it first, or use Locked or Frozen.

**I can't throw an item with Q.** Locked slots refuse Q on purpose. Clear the mark first.

**The Mod Menu switches are greyed out.** You're connected to a server; its own settings decide.

**Does the server need the mod?** Yes, on a server install it on the server and on every client.

## License
MIT. See [LICENSE](LICENSE). Developing or building the mod: [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
