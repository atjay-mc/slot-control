# Slot Control: manual client checklist

What the headless tests (`npm test`) cannot see. Run `npm run client` (Mod Menu is loaded in the dev client), make a creative world and `/give` yourself chests, hoppers, droppers, a Crafter, shulker boxes and hopper minecarts.

**GUI scale 5 is set automatically by `npm run client`** (it writes `guiScale:5` into `run/options.txt`; `npm run client:fresh` also deletes the dev worlds first). It is the narrowest layout, so overlaps show up first. If the window is too small, Minecraft lowers the scale to what fits. Resize the window while a screen is open.

**Test world is always noon, time frozen.** A dev-only data pack (`src/dev`, loaded by `npm run client` / `runServer`, not in the released jar) runs `gamerule advance_time false` and `time set noon` whenever a world loads, so there is no night and no day cycle while testing. Use `/time set midnight` yourself if you need night (it resets to noon on the next world load).

## Bindings (Options > Controls > Slot Control)
- [ ] Six rows appear: Lock/Disable/Freeze Slot (keys, default Left Alt/Option) and Lock/Disable/Freeze Click (default left, right, middle).
- [ ] Hold Alt + click a chest slot: locked (gold). Alt + right-click: disabled (Crafter look). Alt + middle-click: frozen (blue).
- [ ] Rebind a Click to a keyboard key: hovering a slot and pressing it toggles the state; holding the key does not flicker.
- [ ] Unbind a Slot (hold) key: the click alone works; unbind a Click: that state can no longer be set.
- [ ] Red conflict warnings against Attack/Use/Pick Block are expected and harmless.

## Behaviour on screen
- [ ] Clicking a pinned slot again clears it. Clicking a state on a slot with another state replaces it.
- [ ] A filled slot cannot be disabled (the click does nothing); an empty one can. Locked and frozen work on filled slots.
- [ ] Disabled slots refuse items placed by hand and by shift-click; taking out works.
- [ ] Drag-paint: hold key + button, drag across slots: all get the first slot's result; release outside the window or alt-tab mid-drag: painting stops and normal drag-split works again.
- [ ] Hover a pinned slot, empty or filled: tooltip says Locked / Disabled / Frozen slot.
- [ ] Your own inventory: only Lock is available; Alt+right/middle click does nothing there.
- [ ] Creative inventory screen: pinning your own slots works, the item grid does not react.
- [ ] Marks show in a double chest (both halves), barrel, hopper, dropper, dispenser, shulker, hopper minecart.
- [ ] Two clients on the same chest (LAN): a mark set by one shows for the other.

## Mod Menu > Slot Control
- [ ] Controls-style background, three rows with ON/OFF switches, two colour fields, Reset, Done. At GUI scale 5 nothing overlaps, no text leaves its row or the panel, and Done stays visible; the same after resizing the window.
- [ ] Typed colour text survives a window resize; invalid text shows "Invalid (ignored)"; Done saves; reopening shows the saved colours.
- [ ] Turning a state OFF: it can't be set and existing marks are ignored; ON again restores them.
- [ ] Connected to another server: the switches are read-only.

## Other mods and removal
- [ ] With Lithium, Easy Shulker Boxes, Bundle Upgrade: no mixin errors, hoppers still obey the marks.
- [ ] Remove the mod from a world that has marks: it loads like vanilla (log warning about unknown attachments only); put it back: marks return.
- [ ] Remove the mod while holding a pinned shulker item: the item still works.
