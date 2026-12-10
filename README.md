# Lijstje

A simple Android app for a sortable list: a shopping list in store order or a to-do list by priority.

The app's interface is in Dutch. Button and screen labels are quoted below as they appear in the app, with a translation in parentheses.

## Usage

| Action | What happens |
|---|---|
| **Swipe right** | The item is **checked off**: it disappears from the screen but keeps its place in the list. |
| **Swipe left** | The item is **deleted**: it is gone and no longer appears in the suggestions. |
| **Drag by ≡** (or long-press an item) | The item is moved. That order is kept, including for checked-off items. |
| **Type in the input field** | Checked-off items appear as suggestions. Pick one and the item returns to its **old place**. |
| **New text + Enter/＋** | A new item is added **at the top**. Then drag it to the right place. |
| **After adding** | An item you had before automatically gets the quantity from **last time**. A bar shows the **last 3 quantities** (one tap) and a field for a different one. Want to skip it? Just keep typing or tap ✕. |
| **Tap an item** | The quantity bar appears: pick a recent quantity, type a new one (such as `500 g`) or tap **Wissen** (Clear). |

After checking off or deleting an item, a message appears with **Ongedaan maken** (Undo).

The top of the screen shows how many items are on the list. Once you check something off today, this becomes today's progress (e.g. **6 te gaan · 3 afgevinkt**, "6 to go · 3 checked off") with a bar below it. Tomorrow the count starts again at zero.

How the order is kept with checked-off items: if you drag an item down, it goes directly after the visible item above it. If you drag it up, it goes directly before the visible item below it. Checked-off items in between stay where they are.

## Sharing a list

Tap the person icon at the top right:

- **Lijstje delen** (Share list) creates a code (e.g. `ABCD-EFGH`). **Code versturen** (Send code) lets you send it via WhatsApp, email, etc.
- **Meedoen** (Join) with a code you received. Your own list on that device is then replaced by the shared list.
- Everyone with the code sees and edits the same list: adding, checking off, quantities and the order. Changes show up for everyone right away. Without internet everything keeps working and syncs later.
- **Stoppen met delen op dit toestel** (Stop sharing on this device) only disconnects this device; the list stays on this device and the others keep the shared list.

### Setting up Firebase (one time)

Syncing runs through [Firebase](https://console.firebase.google.com). Without configuration the app works locally only, and the sharing screen says that syncing has not been set up yet.

1. Create a project in the [Firebase Console](https://console.firebase.google.com) (Google Analytics is not needed).
2. **Build → Authentication → Get started → Sign-in method**: enable **Anonymous**.
3. **Build → Firestore Database → Create database**: choose a location in Europe (e.g. `eur3`) and start in **production mode**.
4. Under **Firestore → Rules**, paste the contents of [`firestore.rules`](firestore.rules) and publish.
5. **Project settings → Your apps → Add app → Android** with package name `nl.lijstje`. Download `google-services.json` and put it in the `app/` folder.
6. Rebuild the app.

## Building

Open the folder in **Android Studio**, wait for Gradle to finish syncing, connect your phone (with USB debugging enabled) and press ▶ Run.

Or from the command line, with the Android SDK installed and `ANDROID_HOME` set:

```bash
./gradlew assembleRelease
```

The APK is then at `app/build/outputs/apk/release/app-release.apk`.

### Signing

The release APK is signed with its own key (`release.jks`), not the debug key: virus scanners on phones distrust apps with a debug signature. Gradle reads the key from `keystore.properties` in the root folder:

```properties
storeFile=release.jks
storePassword=...
keyAlias=lijstje
keyPassword=...
```

Both files are in `.gitignore` and do not belong in git. **Back them up**: without this key you can no longer install updates over an installed app; you would have to uninstall the app first. If `keystore.properties` is missing, the build falls back to the debug key.

To create your own key:

```bash
keytool -genkeypair -keystore release.jks -storetype PKCS12 -alias lijstje \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Lijstje"
```

Tests for the list logic:

```bash
./gradlew test
```

## Structure

- `ItemList.kt`: the list logic, without Android code.
  - `Item`: `id` (UUID, unique across all devices), `text`, `order` (position; when moving, only the moved item gets a new number between its neighbours), `checkedOff`, `quantity` (current quantity, free text), `recentQuantities` (last 3 quantities, newest first) and `checkedOffAt` (when it was checked off, for today's progress).
  - `ItemList`: `add()`, `checkOff()` / `undoCheckOff()`, `delete()` / `restoreDeleted()`, `moveVisible()`, `setQuantity()` and `checkedOffSince()` (number checked off since a given moment). `visible` returns the items on screen, `checkedOffTexts` the checked-off items for the suggestions.
- `Storage.kt`: storage as JSON (`lijst.json`) in the app's storage, with `id`, `text`, `order`, `checkedOff`, `quantity`, `recentQuantities` and `checkedOffAt` per item. Also the share code of the shared list.
- `ListSync.kt`: syncing via Firestore. Each list is `lists/{code}` with one document per item in `items/{id}`, so simultaneous changes to different items don't affect each other. After each change, only the changed items are sent to the server. Sign-in is anonymous; the code is the key.
- `MainActivity.kt` / `ItemAdapter.kt`: the screen, with swiping (right = check off, left = delete) and dragging via `ItemTouchHelper`, plus the quantity bar.
