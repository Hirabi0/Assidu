# Assidu

Application Android pour tenir ses résolutions et ses habitudes, jour après jour.

![Les paramètres dans les deux styles, puis la journée et l'année en style jeu vidéo](docs/styles.png)

## Ce qu'elle fait

- **Aujourd'hui** : seulement ce qui est prévu ce jour-là, à cocher pour la journée. On peut revenir sur un jour passé.
- **Année** : le bilan de l'année en cours ou d'une autre, et l'organisation des résolutions.
- **Résolutions** : trois principales au maximum, autant de secondaires que voulu, toutes avec des sous-résolutions.
- **Quatre façons de suivre une sous-résolution** : certains jours de la semaine, un nombre de fois par semaine, une quantité à atteindre, ou une chose à faire une seule fois.
- **Rappels** : une notification à l'heure choisie pour chaque résolution, avec un bouton pour la cocher, et un rappel quotidien s'il reste des choses à faire.
- **Deux styles** : élégant, avec l'année en cadran de montre, ou jeu vidéo, avec de l'XP et des niveaux. Chacun existe en clair et en sombre.

Les données restent sur le téléphone : pas de compte, et l'application ne demande pas l'accès à Internet.

![Le style jeu vidéo, de jour et de nuit](docs/jeu-video.png)

## Installer

Il faut Android 8.0 ou plus récent, le SDK Android 37 et un JDK 21 ou plus récent.

Indiquer l'emplacement du SDK dans un fichier `local.properties` :

```properties
sdk.dir=/chemin/vers/Android/Sdk
```

Puis, avec le téléphone branché et le débogage USB activé :

```bash
./gradlew installDebug
```

## Développer

Écrit en Kotlin avec Jetpack Compose. Le code est dans `app/src/main/java/app/resolutions` :

| Fichier | Rôle |
| --- | --- |
| `Model.kt` | Les données et toutes les règles : avancement, jours prévus, XP |
| `Store.kt` | La sauvegarde en JSON et l'état de l'application |
| `DayTab.kt`, `YearTab.kt`, `SettingsTab.kt` | Les trois onglets |
| `Reminders.kt`, `ReminderFields.kt` | Les notifications et leurs réglages |
| `Form.kt` | La création et la modification d'une résolution |
| `Theme.kt`, `Dial.kt`, `Game.kt` | Les deux styles |

Lancer les tests :

```bash
./gradlew testDebugUnitTest
```

La police et les icônes en pixels sont générées par `python3 tools/pixels.py`.

## Polices

Noto Serif Display et Adwaita Sans ; leurs licences sont dans `app/src/main/assets/licences`.
