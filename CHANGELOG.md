# Changelog

Alle noemenswaardige wijzigingen aan Lijstje. De app zit nog in de ontwerpfase: het opslagformaat kan zonder migratie veranderen.

## 0.3 — Beveiliging en invoerlimieten

### Toegevoegd
- Maximale lengtes: een item heeft maximaal 100 tekens, een hoeveelheid maximaal 20. De invoervelden laten niet meer toe, en de lijstlogica kapt te lange tekst af zonder een emoji te splitsen.

### Gewijzigd
- Strengere Firestore-regels (`firestore.rules`). Deze worden gecontroleerd:
  - het formaat van de deelcode;
  - dat elk item-id een UUID is;
  - dat het lijstje bestaat;
  - per veld het type en de maximale lengte, gelijk aan de maxima in de app.

  Daardoor kan één te lang item ook niet meer de hele synchronisatie blokkeren.

## 0.2 — Lijstje delen

### Toegevoegd
- **Synchroniseren met anderen** via Firebase Firestore:
  - je deelt een lijstje met een code van 8 tekens (bijv. `ABCD-EFGH`), zonder account (anoniem inloggen);
  - een deelscherm om een lijstje te starten, mee te doen, de code te versturen of te stoppen met delen;
  - elk item is een eigen document met een volgorde tussen zijn buren in, zodat gelijktijdige wijzigingen elkaar niet overschrijven.
- **Eigen release-sleutel:** de release-APK wordt ondertekend met een eigen sleutel in plaats van de debug-sleutel. De gegevens staan in `keystore.properties` en `release.jks`, die niet in git staan.

### Gewijzigd
- Items hebben een UUID als id en een volgorde als kommagetal. Het opslagformaat is daarvoor aangepast, zonder migratie.

### Verwijderd
- De permissie `READ_GSERVICES`, die Firebase toevoegde maar die de app niet gebruikt.

### Opgelost
- Virusscanners op telefoons (OnePlus, Norton) merkten de app aan als kwaadaardig. Dat kwam door de debug-handtekening en de overbodige permissie. Getest op de OnePlus: de waarschuwing komt daar niet meer.

## 0.1 — Eerste versie

### Toegevoegd
- **Lijstje bijhouden:** een nieuw item komt bovenaan te staan, en je sorteert de lijst door items te slepen aan ≡. De volgorde blijft ook bewaard voor afgevinkte items.
- **Swipen:**
  - naar rechts vink je een item af (groen ✓);
  - naar links verwijder je het (rood);
  - de swipe reageert al na een kwart van de breedte.
- **Terughalen:** het invoerveld vult afgevinkte items automatisch aan. Kies je er een, dan komt het terug op zijn oude plek.
- **Hoeveelheden:**
  - na het toevoegen verschijnt een balkje "… — hoeveel?" met de laatste 3 gebruikte hoeveelheden en een invoerveld;
  - het balkje is makkelijk over te slaan door gewoon door te typen;
  - tik op een item om de hoeveelheid aan te passen of te wissen;
  - bij terughalen is de hoeveelheid van de vorige keer de standaard.
- **Voortgang van vandaag:** bovenaan staat "X te gaan · Y afgevinkt" met een voortgangsbalk. Alleen items die vandaag zijn afgevinkt tellen mee.
- **Ongedaan maken:** na afvinken of verwijderen verschijnt 6 seconden een melding om de actie ongedaan te maken, op een vaste plek direct boven het invoerveld.
- **Uiterlijk:**
  - items als kaartjes met een gekleurde letterbadge;
  - een eigen kleurenpalet;
  - donkere modus.
