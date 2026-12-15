# Sport Widget - Nothing Phone 1

Widget Android natif permettant de créer et suivre jusqu'à cinq compteurs personnalisés. Choisis leur nom, leur valeur initiale, leur incrément quotidien et, si tu le souhaites, une unité. Chaque widget peut avoir sa propre configuration.

À partir de la date de départ choisie, la valeur de chaque compteur évolue automatiquement selon l'incrément défini.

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

Le widget démarre en 1 × 1. Maintiens-le appuyé sur l'écran d'accueil puis fais glisser ses poignées pour choisir sa largeur et sa hauteur. Une grille disposant de cinq colonnes et cinq rangées libres permet d'atteindre 5 × 5. Les valeurs de tous les compteurs restent affichées. Le nombre de colonnes et la taille du texte s'adaptent à l'espace disponible. Dans les petits formats, la date, les noms et les unités peuvent être masqués.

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
