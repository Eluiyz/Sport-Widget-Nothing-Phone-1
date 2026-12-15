# Sport Widget - Nothing Phone 1

Widget Android natif pour suivre quotidiennement trois objectifs personnels :

- nombre de pompes ;
- durée du gainage 1 ;
- durée du gainage 2.

Chaque compteur commence avec une valeur configurable au jour de départ, puis augmente chaque jour selon l'incrément configuré. Par exemple, avec le **1er décembre 2026**, une valeur initiale de 1 pompe et un incrément de 1 :

- le 1er décembre : 1 pompe ;
- le 13 décembre : 13 pompes ;
- le 14 décembre : 14 pompes.

Un gainage initialement à 3 secondes avec un incrément de 3 atteindra 39 secondes le 13 décembre. Un gainage initialement à 5 secondes avec un incrément de 5 atteindra 65 secondes le même jour.

## Compiler sans Android Studio

Installe un JDK 17 et les outils en ligne de commande du [SDK Android](https://developer.android.com/tools), avec la plateforme Android 35 et les Build Tools 35. Configure `JAVA_HOME` et `ANDROID_HOME` (`ANDROID_SDK_ROOT` peut aussi pointer vers le même dossier SDK).

Depuis la racine du projet, lance :

```powershell
.\gradlew.bat assembleDebug
```

Sur Linux ou macOS, lance `./gradlew assembleDebug`. L'APK est généré dans `app/build/outputs/apk/debug/app-debug.apk`.

## Installer sur le Nothing Phone 1

1. Transfère `app-debug.apk` sur le téléphone par câble USB, partage Nearby ou ton moyen habituel.
2. Depuis le téléphone, ouvre le fichier APK avec **Files**.
3. Autorise l'installation depuis cette application si Android le demande.
4. Lance **Compteur sport** une fois.

## Ajouter le widget

1. Depuis l'écran d'accueil, appuie longtemps sur une zone libre.
2. Appuie sur **Widgets**.
3. Sélectionne **Compteur sport**.
4. Place le widget sur l'écran d'accueil.

Le premier placement ouvre automatiquement l'écran de configuration.

Le widget vise un format de 4 × 2 cases, extensible à 5 × 2 selon la grille du lanceur. Pour le redimensionner, maintiens-le appuyé sur l'écran d'accueil puis fais glisser ses poignées. Les trois premiers compteurs s'affichent sur la première rangée et les deux suivants sur la seconde. La taille du texte s'ajuste à l'espace disponible.

## Paramétrer les compteurs

Dans l'application ou en appuyant sur le widget :

- choisis la **Date de départ** ;
- modifie le **nom affiché**, la valeur initiale et l'ajout quotidien de chaque compteur ;
- active **Afficher une unité** et saisis par exemple `s`, `min` ou `km` si nécessaire ;
- appuie sur **+ Ajouter un compteur** pour créer d'autres objectifs (jusqu'à 5) ou sur **Supprimer** pour en retirer ;
- appuie sur **Enregistrer mes compteurs**.

Le widget affiche la date de départ et recalcule les valeurs chaque jour. Sur Android 12 ou version ultérieure, tu peux autoriser **la mise à jour à minuit pile** depuis l'écran de configuration. Sans cette autorisation, Android effectue la mise à jour à une heure approximative.

La formule utilisée est :

```text
valeur du jour = valeur au jour 1 + (nombre de jours écoulés depuis le départ × incrément quotidien)
```

Avant le jour de départ, le widget conserve la valeur initiale. Chaque widget peut avoir sa propre configuration. Les valeurs et incréments sont des entiers égaux ou supérieurs à zéro.
