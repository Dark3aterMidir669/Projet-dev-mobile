# Voyage Planner — Planification de voyages et gestion des itinéraires

Application Android (Java / XML, SQLite) réalisée d'après le cours *Développement Mobile – Chapitre 2*
(Activity, findViewById, Intent, ListView + ArrayAdapter, menus et dialogues) et le cahier des charges du projet.

## Fonctionnalités

- **Voyages** : ajouter, afficher, modifier, supprimer (destination, dates, budget, transport, type, notes, photo).
- **Itinéraire** : chaque voyage contient des étapes (titre, lieu, catégorie, date, heure, description), triées chronologiquement.
- Recherche par destination, tri par date / budget / destination.
- **Météo actuelle** de la destination (API REST Open-Meteo, sans clé).
- **Rappel** la veille du départ (notification), bouton « Tester la notification » pour la démo.
- Partage de l'itinéraire (texte) et ouverture d'une étape dans l'application de cartes.

## Correspondance avec le cahier des charges

| Exigence | Où dans le projet |
|---|---|
| Interfaces adaptées | 4 écrans : `activity_main`, `activity_voyage_form`, `activity_voyage_detail`, `activity_etape_form` ; formulaires dans un `ScrollView` |
| Widgets | `TextView`, `EditText`, `Button`, `ImageView`, `Spinner`, `RadioGroup/RadioButton`, `CheckBox`, `SwitchCompat`, `ProgressBar` |
| Au moins 2 ViewGroup | `LinearLayout`, `ConstraintLayout` (`item_voyage`), `FrameLayout` (`activity_main`), `TableLayout` (`header_voyage_detail`), `ScrollView` |
| ListView + ArrayAdapter | `VoyageAdapter` et `EtapeAdapter` (`ArrayAdapter<T>` personnalisés, `ViewHolder`) ; `Spinner` avec `ArrayAdapter.createFromResource` |
| Navigation / Intent explicites | `MainActivity` → `VoyageDetailActivity` → `EtapeFormActivity` / `VoyageFormActivity` ; ids transmis par `putExtra` (`Constants`) |
| Menus et dialogues | `menu_main`, `menu_detail`, menus contextuels (appui long) ; `AlertDialog` de confirmation, `DatePickerDialog`, `TimePickerDialog` |
| Persistance + CRUD | `db/DbHelper` (SQLite, 2 tables, clé étrangère `ON DELETE CASCADE`) |
| Multithreading + ProgressBar | `ExecutorService` pour tous les accès SQLite ; `WeatherService` (thread dédié + `Handler` UI) ; `ProgressBar` pendant le chargement, l'enregistrement et la météo |
| API Android native | **Caméra** (`TakePicture` + `FileProvider`) et **notifications** (`AlarmManager` + `NotificationManager`) |
| Intent implicite + BroadcastReceiver | `ACTION_SEND` (partage), `ACTION_VIEW geo:` (carte) ; `receiver/ReminderReceiver` déclenché par l'alarme |
| Réseau / REST / JSON / erreurs | `net/WeatherService` : `HttpURLConnection`, `org.json`, gestion hors-ligne / timeout / HTTP ≠ 200 / ville inconnue / JSON invalide |
| Sécurité / validation / permissions | Validation de tous les champs (dates réelles, retour ≥ départ, budget ≥ 0, étape dans les dates du voyage) ; `INTERNET` ; `POST_NOTIFICATIONS` demandée à l'exécution (Android 13+) ; pas de permission caméra nécessaire ; requêtes SQL paramétrées |
| Tests | `app/src/test/.../DateUtilsTest.java` (JUnit) + plan de test manuel ci-dessous |

## Ouvrir et lancer

1. Android Studio (Hedgehog ou plus récent, JDK 17) → **Open** → dossier `VoyagePlanner`.
2. Laisser Gradle se synchroniser (AGP 8.2.2, Gradle 8.2, `compileSdk 34`, `minSdk 24`).
3. Lancer sur un émulateur ou un téléphone (**Run ▶**).

## Générer l'APK installable

- Android Studio : **Build → Build Bundle(s) / APK(s) → Build APK(s)**
- ou en ligne de commande : `./gradlew assembleDebug`

L'APK se trouve dans `app/build/outputs/apk/debug/app-debug.apk` (signé avec la clé de debug : installable directement).

## Plan de test manuel (pour la soutenance)

1. Liste vide → message d'accueil. « Nouveau voyage » → enregistrer sans destination : erreur affichée.
2. Retour avant le départ : erreur. Budget vide : accepté (0). Créer « Paris » avec dates, transport, type.
3. Ouvrir « Paris » : la météo se charge (ProgressBar). Mode avion : message d'erreur réseau, puis « Actualiser ».
4. Ajouter 2–3 étapes ; date hors du voyage : refusée. Appui long sur une étape : carte / modifier / supprimer.
5. Menu ⋮ → « Tester la notification » ; clic sur la notification → retour au détail du voyage.
6. Partager → l'itinéraire s'ouvre dans une application de messagerie.
7. Fermer complètement l'application puis la rouvrir : les données sont conservées.
8. Appui long sur un voyage → Supprimer → boîte de confirmation.

## Git (dépôt mis à jour après chaque séance)

```
git init
git add .
git commit -m "Voyage Planner : version initiale"
git branch -M main
git remote add origin <url-du-depot>
git push -u origin main
```

## Limites connues

- Les rappels sont des alarmes non exactes : ils peuvent se déclencher avec un léger retard, et ne sont pas
  reprogrammés après un redémarrage du téléphone.
- La météo affiche les conditions actuelles uniquement (pas de prévisions pour les dates du voyage).
