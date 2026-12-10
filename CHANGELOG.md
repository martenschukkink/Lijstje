# Changelog

All notable changes to Lijstje. The app is still in the design phase: the storage format may change without migration.

## 0.3 — Security and input limits

### Added
- Maximum lengths: an item can have at most 100 characters, a quantity at most 20. The input fields don't accept more, and the list logic truncates text that is too long without splitting an emoji.

### Changed
- Stricter Firestore rules (`firestore.rules`). These are now checked:
  - the format of the share code;
  - that every item id is a UUID;
  - that the list exists;
  - the type and maximum length of each field, matching the limits in the app.

  As a result, a single item that is too long can no longer block the whole sync.

## 0.2 — Sharing a list

### Added
- **Syncing with others** via Firebase Firestore:
  - you share a list with an 8-character code (e.g. `ABCD-EFGH`), without an account (anonymous sign-in);
  - a sharing screen to start a list, join one, send the code or stop sharing;
  - each item is its own document with a position between its neighbours, so simultaneous changes don't overwrite each other.
- **Own release key:** the release APK is signed with its own key instead of the debug key. The details are in `keystore.properties` and `release.jks`, which are not in git.

### Changed
- Items have a UUID as id and a decimal number as position. The storage format was changed for this, without migration.

### Removed
- The `READ_GSERVICES` permission, which Firebase added but the app doesn't use.

### Fixed
- Virus scanners on phones (OnePlus, Norton) flagged the app as malicious. This was caused by the debug signature and the unneeded permission. Tested on the OnePlus: the warning no longer appears there.

## 0.1 — First version

### Added
- **Keeping a list:** a new item is added at the top, and you sort the list by dragging items by ≡. The order is also kept for checked-off items.
- **Swiping:**
  - swipe right to check off an item (green ✓);
  - swipe left to delete it (red);
  - the swipe responds after a quarter of the width.
- **Bringing items back:** the input field autocompletes checked-off items. Pick one and it returns to its old place.
- **Quantities:**
  - after adding, a bar "… — hoeveel?" ("… — how many?") appears with the last 3 quantities used and an input field;
  - the bar is easy to skip by just continuing to type;
  - tap an item to change or clear its quantity;
  - when an item is brought back, the quantity from last time is the default.
- **Today's progress:** the top shows "X te gaan · Y afgevinkt" ("X to go · Y checked off") with a progress bar. Only items checked off today are counted.
- **Undo:** after checking off or deleting, a message to undo the action appears for 6 seconds, in a fixed place directly above the input field.
- **Appearance:**
  - items as cards with a coloured letter badge;
  - a custom colour palette;
  - dark mode.
