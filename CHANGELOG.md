# Changelog

## 2.1.0 (2026-11-18)

### Added
- locked items survive death; hold and keep rules for locked slots; whole-stack shift-click inside the inventory
- optional keep-the-last-item rule for locked stacks, with middle-click refill
- locked inventory slots keep their last item; armor and offhand locks; F moves the lock
- fill unfinished stacks first when hoppers and droppers insert items
- shelves leave locked hotbar slots alone, and optionally move the lock with the item
- settings for shelf lock travel, stack filling and keeping the last item; creative hides inventory locks

### Fixed
- code-review fixes for locks, F swaps, equip checks, shelf marks and the keep rule

## 2.0.0 (2026-11-17)

### Added
- per-container rules, /slotcontrol command, crafter placeholders and hopper output first

### Other changes
- rename the mod from Pinned Slots to Slot Control (BREAKING)

## 1.0.0 (2026-11-16)
First release.

### Added
- Lock, disable (Crafter-style) and freeze slots in chests, barrels, double chests, hoppers, droppers, dispensers, hopper minecarts and placed shulker boxes. Locked slots in your own inventory are fully locked.
- Rebindable key and click per state in Controls (any key or mouse button), drag-painting, tooltips, per-state ON/OFF rules, and a Mod Menu config screen with slot colours.
- Shulker box pins travel on the item (vanilla `custom_data`), and removing the mod is safe.
- Headless game tests (`npm test`) and a manual client checklist.

### Development history (before 1.0.0)
- 0.1: lock slots in chests and barrels with a coloured background, hoppers keep the last item, full lock on your own inventory.
- 0.2: disabled slots, hoppers/droppers/dispensers/shulker boxes, shulker pins on the item, tooltip, Q refused on locked slots.
- 0.3: frozen slots, per-state keys and rules, safe removal, config screen.
- 0.4: hopper minecarts, drag-painting, bindings moved into Controls, Controls-style config screen.
- 0.5: "Blocked" renamed to "Disabled", no placing into disabled slots, only empty slots can be disabled, live rules reload, icon.
