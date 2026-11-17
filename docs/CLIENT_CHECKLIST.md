# Slot Control: manual client checklist

What the headless tests (`npm test`) cannot see. Run `npm run client` (Mod Menu is loaded in the dev client), make a creative world and `/give` yourself chests, hoppers, droppers, a Crafter, shulker boxes and hopper minecarts.

**GUI scale 5 is set automatically in the dev client** by the shared dev-only `dev_util` mod (the `../dev_util` folder) (`npm run client:fresh` also deletes the dev worlds first). It is the narrowest layout, so overlaps show up first. If the window is too small, Minecraft lowers the scale to what fits. Resize the window while a screen is open.

**Test world is always noon, time frozen.** A data pack in the shared dev-only `dev_util` mod (the `../dev_util` folder, loaded by `npm run client` / `runServer`, not in the released jar) runs `gamerule advance_time false` and `time set noon` whenever a world loads, so there is no night and no day cycle while testing. Use `/time set midnight` yourself if you need night (it resets to noon on the next world load).

## Bindings (Options > Controls > Slot Control)
- [x] Six rows appear: Lock/Disable/Freeze Slot (keys, default Left Alt/Option) and Lock/Disable/Freeze Click (default left, right, middle).
- [x] Hold Alt + click a chest slot: locked (gold). Alt + right-click: disabled (Crafter look). Alt + middle-click: frozen (blue).
- [x] Rebind a Click to a keyboard key: hovering a slot and pressing it toggles the state; holding the key does not flicker.
- [x] Unbind a Slot (hold) key: the click alone works; unbind a Click: that state can no longer be set.
- [x] Red conflict warnings against Attack/Use/Pick Block are expected and harmless.

## Behaviour on screen
- [x] Clicking a pinned slot again clears it. Clicking a state on a slot with another state replaces it.
- [x] A filled slot cannot be disabled (the click does nothing); an empty one can. Locked and frozen work on filled slots.
- [x] Disabled slots refuse items placed by hand and by shift-click; taking out works.
- [x] Drag-paint: hold key + button, drag across slots: all get the first slot's result; release outside the window or alt-tab mid-drag: painting stops and normal drag-split works again.
- [x] Comparator on a dropper and on a dispenser: disable every slot = signal 15; enable just one empty slot = 0; put items in that one slot and the signal rises 1-15 with how full it is (vanilla formula). In a chest, a disabled slot still reads as full. Locked slots there: only the items above the reference item count (all slots locked with 1 item each reads 0). Alt+middle-click (freeze) on a dropper does nothing while its comparator rule is ON. Turn the dropper's comparator rule OFF in Mod Menu (the dispenser keeps its own): frozen works on droppers (and reads real contents); also the dropper then counts disabled slots as full again (8 disabled + 1 empty reads 13); ON restores the new reading.
- [x] Hopper locked by redstone: put a redstone torch/block powering a hopper whose slots are Locked, open it: the locked slots are drawn in the FROZEN colour; unpower it while the screen is open (or reopen): they go back to the locked colour. Disabled slots keep their look; nothing about hopper behaviour changes (still keeps the last item, still only matching inserts). Same for a hopper minecart that is switched off.
- [x] Hover a pinned slot, empty or filled: tooltip says Locked / Disabled / Frozen slot.
- [x] Your own inventory: only Lock is available; Alt+right/middle click does nothing there.
- [x] Creative inventory screen: pinning your own slots works, the item grid does not react.
- [x] Marks show in a double chest (both halves), barrel, hopper, dropper, dispenser, shulker, hopper minecart.
- [x] Two clients on the same chest (LAN): a mark set by one shows for the other.

## Mod Menu > Slot Control
- [x] Controls-style background, one page with four sections: **Slots** (Locked, Disabled, Frozen samples, then a table with an ON/OFF switch per container and state; the player inventory only has Locked), **Appearance** (two colour fields) and **Redstone** (what ON/OFF changes, then one switch per container; ON for dropper and dispenser by default), plus **Hopper** (one switch: locked slots output first), with Reset all and Done side by side in the footer (Reset all puts both colours and every switch back to the defaults and redraws the page; it stays clickable while the page is scrolled; on a remote server only the colours reset). At GUI scale 5 nothing overlaps and no text leaves its row; the same after resizing the window.
- [x] When the page is taller than the window, the middle scrolls with the mouse wheel and shows a scrollbar; header and footer stay fixed; widgets scrolled under the header or footer can't be clicked; typed colour text survives a resize.
- [x] Typed colour text survives a window resize; invalid text shows "Invalid (ignored)"; Done saves; reopening shows the saved colours.
- [x] Turning a state OFF: it can't be set and existing marks are ignored; ON again restores them.
- [x] Connected to another server: the switches are read-only.

## Other mods and removal
- [x] With Lithium, Easy Shulker Boxes, Bundle Upgrade: no mixin errors, hoppers still obey the marks.
- [x] Remove the mod from a world that has marks: it loads like vanilla (log warning about unknown attachments only); put it back: marks return.
- [x] Remove the mod while holding a pinned shulker item: the item still works.
- [x] Per-container switches: turn Locked OFF for barrels only, reopen a barrel with locked slots (colour gone, hoppers take the last item) and a chest (still locked); ON restores the marks. Turn the chest comparator rule ON: a disabled slot is left out of a comparator reading a chest and frozen is refused there.
- [x] Commands in a world with cheats: `/slotcontrol` lists every switch; `/slotcontrol freeze all off` then `/slotcontrol freeze chest on`; `/slotcontrol redstone hopper on`; tab completion offers the options; `/slotcontrol reset` restores the defaults. As a non-operator, showing works and changing is refused. Mod Menu shows the new values after reopening.
- [x] Crafter: Alt+left-click locks a slot (gold). Alt+right and Alt+middle do nothing special (vanilla behaviour). Plain click on an empty slot still disables it the vanilla way. Placeholder: put 1 oak log in a locked slot and power the crafter: nothing is crafted and the log stays. Add a second log: one craft happens (planks come out) and the reference log stays. Ready check: lock two slots, give one of them 2 logs and the other only 1 item: nothing is crafted until the second also has 2 (a single log alone would otherwise make planks). A hopper feeding the locked slot only inserts oak logs.
- [x] Crafter comparator: a crafter with 1 oak log in a locked slot and nothing else reads 0 (rule ON); with the log count 2 it reads 1; turn the crafter rule OFF in Mod Menu and the lone locked log reads 1 again (vanilla).
- [x] Hopper, locked slots output first (OFF by default: first turn it ON in Mod Menu > Hopper or with `/slotcontrol output hopper on`; with it OFF the lower hopper drains the stone as in vanilla): a hopper facing a chest (sideways) with a hopper under it; give it an unlocked slot with dirt and a locked slot with 3 stone. The surplus stone goes into the chest first (one per cooldown) and the lower hopper never takes it; the dirt follows vanilla. Fill the chest completely: the lower hopper now drains the stone. Remove the chest: it drains too. Turn the Hopper switch OFF again: vanilla.
