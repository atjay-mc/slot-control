# Slot Control

Mark slots in your chests, hoppers, droppers and more so that hoppers, droppers and comparators treat them the way you want. No new blocks or items: you just hold a key and click a slot.

- **Locked:** a hopper always leaves the last item behind, and only puts matching items back. A permanent "reference item" for sorting systems.
- **Disabled:** the slot is switched off, like a Crafter's disabled slot. Nothing goes in or out through hoppers, and a comparator reads it as full (in droppers and dispensers it is left out of the reading instead, see below).
- **Frozen:** the item count is fixed. Hoppers can't add or remove, droppers never fire it, and comparators read the real contents. Great for exact redstone signal strengths.

Works on chests, trapped chests, double chests, barrels, hoppers, droppers, dispensers, crafters (Locked only), hopper minecarts and placed shulker boxes. Locking also works on your own inventory and hotbar, to keep items from being moved or dropped by accident. Each kind of container has its own settings, and everything can also be changed with a command (see Settings).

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

Click the same slot again to clear it. You can also **hold the key and the mouse button and drag across slots**: every slot you pass gets the same result as the first one, so you can paint a whole row. Hover a marked slot to see "Locked slot", "Disabled slot" or "Frozen slot". Marked slots are tinted in the container and on your hotbar. On a hopper that is locked by redstone (powered), its locked slots are shown in the frozen colour while it is locked, since a locked hopper holds all its items like a frozen slot does. That is only a colour; nothing about how it works changes, and the slots go back to the locked colour when the hopper is unlocked.

On a Mac without a middle button, bind another click for Frozen (see Settings below).

### What each state does
| | Hoppers and droppers | Comparators | You, by hand |
|---|---|---|---|
| **Locked** | A hopper takes items out until one is left, never the last. It only inserts the same item. Droppers and dispensers never fire the last item. | Read normally. In a **dropper or dispenser** (comparator rule ON, the default there) only the items above the reference item count (item count minus one) | A click takes the whole stack. Shift-click, Q and Ctrl+Q only take items above the last one (one item always stays) in your inventory and in containers. Number-key swaps and double-click collect are refused, and F is refused on a container slot. |
| **Disabled** | Nothing goes in or out. Never fired by droppers or dispensers. | Read as full. In a **dropper or dispenser** (comparator rule ON, the default there) they are left out: the signal comes only from the other slots (0-15, vanilla's formula), and it reads 15 when every slot is disabled | You can take items out, but nothing can be placed in, including by shift-click. |
| **Frozen** | Nothing goes in or out. Never fired by droppers or dispensers. | Read the real items | A click takes the stack and you can place items. Shift-click, Q, swaps and double-click collect take nothing. **Not available on droppers and dispensers** unless that container's comparator rule is OFF |

**Dropper tower example:** disable every slot of a dropper except one. The comparator then reads only that slot: 0 when it's empty, up to 15 when it's full, so it works as a clean item counter. Lock a slot with a reference item and the comparator ignores that one item, so it reads 0 while only the reference item is left.

A slot can only have one state at a time. A slot that holds items can't be disabled (like a Crafter slot); empty it first. Locked and frozen work on slots that are full.

### Hoppers: locked slots output first
A hopper with a locked slot sends the items above its reference item to the container it **faces** first, ahead of its other slots. While that container can take the item, a hopper that pulls from this one (one below it, for example) can't take it, so it goes where this hopper points. If the output can't take it (full, refuses it, or nothing there), the usual rules apply: it drains downwards as in vanilla, or just stays if nothing pulls it. Unlocked slots always follow vanilla. It is **OFF by default**; turn it on in Mod Menu (Hopper section) or with `/slotcontrol output hopper on`. (Hopper minecarts have no facing, so it only applies to hopper blocks.)

### Filling: unfinished stacks first
Vanilla puts an item (from a hopper, dropper or dispenser) into the first slot that can take it, even if that slot is empty and a half-full stack of the same item sits further along. With this switched on for a container, the item first tops up unfinished stacks of the same item, in slot order, and only what is left goes into the first empty slot. It is **on by default**, and it is one setting for all containers with slots (chests, barrels, hoppers, droppers, dispensers, shulker boxes; **not crafters**, which keep their own rules): Mod Menu > Filling, or `/slotcontrol stack containers off`. Locked, disabled and frozen slots still follow their own rules. Mods such as Lithium that replace how hoppers insert items may bypass it.

### Your own inventory
Only **Locked** is available on your inventory, hotbar, armor slots and offhand slot, and only outside creative mode: while you are in creative, your own inventory locks are hidden and don't do anything (nothing is lost in creative anyway), and they come back as they were when you are in survival or adventure again. Marks on containers are not affected. A click picks a locked stack up. **Shift-click, Q and Ctrl+Q work, but one item always stays in the slot**: Ctrl+Q throws everything above the last item, Q drops one item while more than one is left, and the last item can't be thrown. **Shift-click in your own inventory screen (no chest or other container open) moves the whole stack**, because it only rearranges your own slots (hotbar, inventory, armor) and nothing leaves; with a container open, shift-click moves everything above the last item, which stays. Number-key swaps, double-click collect and (armor) right-click replacement are refused. **F** (swap with the offhand) is allowed and the lock moves with the item: the locked item goes to the offhand slot and that slot is locked from then on, and the slot it left is not. It's a way to protect your best tool from stray clicks. Shelves leave locked hotbar slots alone too: right-clicking a shelf does nothing while your selected slot is locked, and a powered shelf (or a chain of shelves) swaps your hotbar except for locked slots, and the shelf slot that would have traded with a locked slot keeps its item. Optional (**off** by default; Mod Menu > Shelf or `/slotcontrol swap shelf on`): with it on, a powered shelf swap includes locked slots and **the lock moves with the item**, onto the shelf slot and back onto whichever hotbar slot receives the item. A locked empty slot moves its lock the same way. Unpowered shelves never move locks. The shelf forgets its locks when it is depowered, broken, or the setting is turned off, and its locks belong to the player who put them there (another player's swap drops them first).

**Locked items survive death** (optional, **off** by default; Mod Menu > Inventory or `/slotcontrol death player on`): when you die with the `keepInventory` game rule **off**, the items in your locked slots (hotbar, inventory, armor and offhand) stay with you and come back when you respawn, in the same slots with their locks; everything unlocked drops as usual. With `keepInventory` **on** this setting does nothing (you keep everything anyway). Items with Curse of Vanishing are still destroyed. Locks hidden in creative mode don't count.

**Keep all items** (optional, **off** by default; Mod Menu > Inventory or `/slotcontrol hold player on`): a locked slot of your own inventory keeps its whole count, like a frozen container slot. Q, Ctrl+Q, number-key swaps and shift-click with a container open take nothing from it, and a locked stack of blocks or other stackable items in your hand can't be placed or used at all (tools are unaffected). Shifting items around inside your own inventory screen still works, and a click still picks the stack up. While this is on, **Keep the last item** below has no effect (it is greyed out in Mod Menu and remembers its value for when you turn this off).

**Keep the last item** (optional, **off** by default; Mod Menu > Inventory or `/slotcontrol keep player on`): one item always stays in a locked slot of your own inventory. The last item of a locked stack in your hand can't be placed or used, and Q, Ctrl+Q and shift-click (with a container open) leave one item behind. With it **off**, all of those work on the whole stack like on any other slot (Ctrl+Q can throw a full locked stack), and only clicks, number-key swaps and double-click collect are guarded as described above. Locked slots in chests and other containers always keep their last item against Q, Ctrl+Q and shift-click. It applies to stackable items (blocks, torches, food, arrows and so on); a single tool or weapon is never affected.

With it on, **middle-click** (Pick Block) also refills: when the selected hotbar slot is locked and down to its one last item, middle-click tops it up from your inventory (up to a full stack) instead of picking the block you point at, so you don't need to point at anything. It takes from your main inventory in slot order; a locked source slot keeps its own last item. If your inventory has no more of that item, middle-click works as in vanilla.

### Crafters
Only **Locked** is available on a crafter, and there it works as a **recipe placeholder**. The last item in a locked slot is a reference that stays: the crafter never uses it up, and hoppers only refill that slot with the same item, so the slot remembers what belongs there. Only the items above the reference are real ingredients, like a locked slot in a dropper (item count minus one). **The crafter only crafts when every locked slot holds at least 2 items** (the reference plus one to use); until then it does nothing, so a half-filled pattern never matches a smaller recipe while hoppers are still filling the other slots. A crafter without locked slots is vanilla, and unlocked slots behave as usual (disable the ones you don't use). Every craft uses a real item, so nothing is duplicated. If two recipes accept the same items, control which one fires with redstone as in vanilla. The crafter has its own **comparator rule** (ON by default, switch it in Mod Menu or with `/slotcontrol redstone crafter off`): its signal normally counts every slot that holds an item or is disabled, and with the rule ON a locked slot that holds only its reference is not counted, so the signal means "real ingredients present". OFF gives the vanilla signal. The crafter keeps its own vanilla disabled slots (click an empty slot as usual); Disabled and Frozen from this mod don't apply to it.

### Shulker boxes
Marks on a placed shulker box stay on the box when you break it and carry it, and come back when you place it again.

## Settings
**Controls:** Options > Controls > Slot Control has six bindings.
- *Lock Slot*, *Disable Slot*, *Freeze Slot*: the key to hold. Default Left Alt / Option. Unbind one to need no key.
- *Lock Click*, *Disable Click*, *Freeze Click*: what triggers the state while you hover a slot. Any mouse button or keyboard key. Default left, right and middle click.
- Controls may show red conflict warnings against Attack, Use or Pick Block. That's harmless in container screens.

**Mod Menu > Slot Control** (one page, seven sections: Slots, Appearance, Redstone, Hopper, Filling, Inventory, Shelf; it scrolls if the window is small; each setting has a one-line description there, and this README has the details):
- Turn Locked, Disabled or Frozen **ON or OFF for each kind of container** (chest, barrel, hopper (hopper minecarts share its settings), dropper, dispenser, shulker box, crafter; the crafter and the player inventory only have Locked). A state that is off can't be set and existing marks of it are ignored (they're kept, so turning it back on restores them). Handy if you only want some of them somewhere.
- **Comparator rule** for each kind of container (ON by default for droppers, dispensers and crafters, OFF for the others): disabled slots are left out of the comparator signal and a locked slot only counts the items above its reference item. Frozen slots are not available on a container while its rule is ON. Turn it OFF to make disabled slots count as full again (like in a Crafter), locked slots read normally, and allow frozen slots there.
- Change the **colours** of locked and frozen slots (`#RRGGBB` or `#AARRGGBB`).
- **Reset all** (next to Done) puts the colours and every switch back to the defaults; it only takes effect when you press Done or Esc, like any other change.
- On someone else's server the ON/OFF switches are read-only: the server's settings apply. The screen then shows your own local file, not the server's; use `/slotcontrol` to see what the server uses.

**Config files** (in the `config` folder):
- `slot_control.json`: `color` and `frozenColor`.
- `slot_control_rules.json`: for each container (`chest`, `barrel`, `hopper`, `dropper`, `dispenser`, `shulker_box`, `crafter`, `player`) the switches `lock`, `disable`, `freeze` and `redstone` (the comparator rule), for `hopper` also `output` (locked slots output first), `containers` has just `stack` (fill unfinished stacks first, for all containers with slots except crafters), `player` also has `keep` (locked slots keep their last item) and `death` (locked items survive death) and `hold` (locked slots keep all their items), and `shelf` has just `swap` (locks travel with powered shelf swaps) as `true` / `false`. On a server you can edit this file; changes apply within a few seconds, no restart.

**Commands** (no Mod Menu needed, handy on servers; changing needs operator permission, showing doesn't):
- `/slotcontrol` shows every switch as coloured, clickable values (green on, red off; click one to flip it).
- `/slotcontrol <lock|disable|freeze|redstone|output|swap|stack|keep|death|hold> <container|all>` shows one; add `on` or `off` to change it. Examples: `/slotcontrol freeze all off`, `/slotcontrol redstone chest on`, `/slotcontrol lock barrel off`. Containers: `chest`, `barrel`, `hopper`, `dropper`, `dispenser`, `shulker_box`, `crafter` and `player` (lock only), and `shelf` (only for `swap`).
- `/slotcontrol reset` restores the defaults.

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

**The Mod Menu switches are greyed out.** You're connected to a server; its own settings decide. Use `/slotcontrol` to see them.

**I can't freeze a slot in a dropper or dispenser.** Their comparator rule is ON by default, and frozen slots aren't available while it is ON. Turn it OFF for that container (Mod Menu or `/slotcontrol redstone dropper off`).

**A mark has no effect on one kind of container.** Check that state is ON for that container in Mod Menu or with `/slotcontrol`. A state that is off is ignored, and turning it back on restores the marks.

**My crafter doesn't craft.** If it has locked slots, every one of them needs at least 2 items (the reference plus one to use). Unlock the slot, or add more of its item.

**Does the server need the mod?** Yes, on a server install it on the server and on every client.

## License
MIT. See [LICENSE](LICENSE). Developing or building the mod: [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
