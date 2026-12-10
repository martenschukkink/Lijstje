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

## Lijstje delen

Tik op het poppetje rechtsboven:

- **Lijstje delen** maakt een code (bijv. `ABCD-EFGH`). Met **Code versturen** stuur je die via WhatsApp, mail enz.
- **Meedoen** met een code die je gekregen hebt. Je eigen lijstje op dat toestel wordt dan vervangen door het gedeelde lijstje.
- Iedereen met de code ziet en bewerkt hetzelfde lijstje: toevoegen, afvinken, hoeveelheden en de volgorde. Wijzigingen verschijnen meteen bij iedereen. Zonder internet werkt alles gewoon door en wordt later gesynchroniseerd.
- **Stoppen met delen op dit toestel** ontkoppelt alleen dit toestel; het lijstje blijft op dit toestel staan en de anderen houden het gedeelde lijstje.

### Firebase instellen (eenmalig)

Synchroniseren loopt via [Firebase](https://console.firebase.google.com). Zonder configuratie werkt de app alleen lokaal en zegt het deelscherm dat synchroniseren nog niet is ingesteld.

1. Maak in de [Firebase Console](https://console.firebase.google.com) een project aan (Google Analytics is niet nodig).
2. **Build → Authentication → Aan de slag → Sign-in method**: zet **Anoniem** aan.
3. **Build → Firestore Database → Database maken**: kies een locatie in Europa (bijv. `eur3`) en start in **productiemodus**.
4. Plak bij **Firestore → Regels** de inhoud van [`firestore.rules`](firestore.rules) en publiceer.
5. **Projectinstellingen → Je apps → Android-app toevoegen** met pakketnaam `nl.lijstje`. Download `google-services.json` en zet het in de map `app/`.
6. Bouw de app opnieuw.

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
  - `Item`: `id` (UUID, uniek over alle toestellen), `text`, `order` (volgorde; bij verplaatsen krijgt alleen het verplaatste item een nieuw getal tussen zijn buren), `checkedOff` (afgevinkt), `quantity` (huidige hoeveelheid, vrije tekst) en `recentQuantities` (laatste 3 hoeveelheden, nieuwste eerst) en `checkedOffAt` (moment van afvinken, voor de voortgang van vandaag).
  - `ItemList`: `add()`, `checkOff()` / `undoCheckOff()` (afvinken en ongedaan maken), `delete()` / `restoreDeleted()`, `moveVisible()`, `setQuantity()` en `checkedOffSince()` (aantal afgevinkt sinds een moment). `visible` geeft de items op het scherm, `checkedOffTexts` de afgevinkte items voor de suggesties.
- `Storage.kt`: opslag als JSON (`lijst.json`) in de app-opslag, met per item `id`, `text`, `order`, `checkedOff`, `quantity`, `recentQuantities` en `checkedOffAt`. Ook de deelcode van het gedeelde lijstje.
- `ListSync.kt`: synchroniseren via Firestore. Per lijstje `lists/{code}` met één document per item in `items/{id}`, zodat gelijktijdige wijzigingen aan verschillende items elkaar niet raken. Na elke wijziging gaan alleen de veranderde items naar de server. Inloggen gebeurt anoniem; de code is de sleutel.
- `MainActivity.kt` / `ItemAdapter.kt`: het scherm, met swipen (rechts = check off, links = verwijderen) en slepen via `ItemTouchHelper`, plus het hoeveelheden-balkje.
