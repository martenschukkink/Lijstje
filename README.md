# Lijstje

Een eenvoudige Android-app voor een sorteerbaar lijstje: een boodschappenlijst in winkelvolgorde of een takenlijst op prioriteit.

## Gebruik

| Actie | Wat er gebeurt |
|---|---|
| **Veeg naar rechts** | Het item wordt **afgevinkt**: het verdwijnt van het scherm, maar houdt zijn plek in de lijst. |
| **Veeg naar links** | Het item wordt **verwijderd**: het is weg en komt niet meer terug in de suggesties. |
| **Sleep aan ≡** (of druk lang op een item) | Het item wordt verplaatst. Die volgorde blijft bewaard, ook voor afgevinkte items. |
| **Typ in het invoerveld** | Afgevinkte items verschijnen als suggestie. Kies je er een, dan komt het item terug op zijn **oude plek**. |
| **Nieuwe tekst + Enter/＋** | Er komt een nieuw item **bovenaan**. Sleep het daarna naar de juiste plek. |
| **Na het toevoegen** | Een item dat je eerder had, krijgt automatisch de hoeveelheid van **de vorige keer**. Een balkje toont de **laatste 3 hoeveelheden** (één tik) en een veld voor een andere. Overslaan? Gewoon doortypen of op ✕ tikken. |
| **Tik op een item** | Het hoeveelheden-balkje verschijnt: kies een recente hoeveelheid, typ een nieuwe (ook `500 g`) of tik op **Wissen**. |

Na afvinken of verwijderen verschijnt een melding met **Ongedaan maken**.

Bovenaan staat hoeveel items er op de lijst staan. Zodra je vandaag iets afvinkt, wordt dat de voortgang van vandaag (bijv. **6 te gaan · 3 afgevinkt**) met een balkje eronder. Morgen begint de teller weer bij nul.

Hoe de volgorde met afgevinkte items wordt bewaard: sleep je een item naar beneden, dan komt het direct ná het zichtbare item erboven. Sleep je het naar boven, dan komt het direct vóór het zichtbare item eronder. Afgevinkte items daartussen blijven dus op hun plek.

## Bouwen

Open de map in **Android Studio**, wacht tot Gradle klaar is met synchroniseren, sluit je telefoon aan (met USB-foutopsporing aan) en druk op ▶ Run.

Of via de opdrachtregel, met Android SDK geïnstalleerd en `ANDROID_HOME` ingesteld:

```bash
./gradlew assembleRelease
```

De APK staat dan in `app/build/outputs/apk/release/app-release.apk`.

### Ondertekenen

De release-APK wordt ondertekend met een eigen sleutel (`release.jks`), niet met de debug-sleutel: virusscanners op telefoons wantrouwen apps met een debug-handtekening. Gradle leest de sleutel uit `keystore.properties` in de hoofdmap:

```properties
storeFile=release.jks
storePassword=...
keyAlias=lijstje
keyPassword=...
```

Beide bestanden staan in `.gitignore` en horen niet in git. **Maak er een back-up van**: zonder deze sleutel kun je geen updates meer over een geïnstalleerde app heen zetten, dan moet je de app eerst verwijderen. Ontbreekt `keystore.properties`, dan valt de build terug op de debug-sleutel.

Een eigen sleutel maken:

```bash
keytool -genkeypair -keystore release.jks -storetype PKCS12 -alias lijstje \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Lijstje"
```

Tests voor de lijstlogica:

```bash
./gradlew test
```

## Opbouw

- `ItemList.kt`: de lijstlogica, zonder Android-code.
  - `Item`: `text`, `checkedOff` (afgevinkt), `quantity` (huidige hoeveelheid, vrije tekst) en `recentQuantities` (laatste 3 hoeveelheden, nieuwste eerst) en `checkedOffAt` (moment van afvinken, voor de voortgang van vandaag).
  - `ItemList`: `add()`, `checkOff()` / `undoCheckOff()` (afvinken en ongedaan maken), `delete()` / `restoreDeleted()`, `moveVisible()`, `setQuantity()` en `checkedOffSince()` (aantal afgevinkt sinds een moment). `visible` geeft de items op het scherm, `checkedOffTexts` de afgevinkte items voor de suggesties.
- `Storage.kt`: opslag als JSON (`lijst.json`) in de app-opslag, met per item `id`, `text`, `checkedOff`, `quantity`, `recentQuantities` en `checkedOffAt`.
- `MainActivity.kt` / `ItemAdapter.kt`: het scherm, met swipen (rechts = check off, links = verwijderen) en slepen via `ItemTouchHelper`, plus het hoeveelheden-balkje.
