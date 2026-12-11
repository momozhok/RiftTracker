# RiftTracker — application desktop Kotlin

Application de statistiques League of Legends en Kotlin/JVM et Compose Desktop,
avec données officielles Riot Games et images originales du jeu.

## Lancer dans IntelliJ

Ce projet utilise **Kotlin Toolchain**, avec le produit JVM GUI / Compose Desktop.
Il ne contient ni configuration ni wrapper Gradle.

1. Dans IntelliJ, installer/activer le plugin **Kotlin Toolchain** de JetBrains
   (Settings > Plugins). Le plugin Kotlin est déjà fourni par IntelliJ.
2. Ouvrir le dossier **RiftTracker-Kotlin**, celui qui contient `module.yaml`.
3. Laisser IntelliJ importer les dépendances, puis utiliser le bouton Run de
   `Main.kt` ou de `module.yaml`.

Dans le terminal de ce dossier :

```powershell
.\kotlin.bat run
```

La configuration est dans `module.yaml` : Kotlin 2.2.21, Compose 1.9.0,
Material3 1.8.2, JVM 21. Le wrapper officiel fixe Kotlin Toolchain à 0.15.0.
Le premier lancement télécharge les outils et bibliothèques nécessaires.
Un JDK 21 est utilisé via `JAVA_HOME`, ou téléchargé automatiquement.
La disposition `src/main/kotlin`, `src/main/resources` et `src/test/kotlin`
est conservée grâce à `layout: maven-like` (cela ne nécessite pas Maven).
L'ancien dossier RiftTracker reste disponible séparément comme sauvegarde.

Créer un fichier `.env` à la racine du dossier RiftTracker (un fichier vide est
préparé localement ; `.env.example` est fourni dans l'archive) :

```dotenv
RIOT_API_KEY=coller_la_cle_riot_ici
```

La clé est lue automatiquement au démarrage. Une variable d'environnement
`RIOT_API_KEY` non vide prend la priorité sur le fichier. Le bouton « Relire .env »
dans « Clé API » permet de charger une modification pendant la session.
Le fichier `.env` est ignoré par Git et exclu des archives ; ne pas le partager.
Le bouton « Mon profil » ouvre T12 momozhok#T12 sur EUW.

## Fonctionnalités

- Accueil avec catalogue des champions et classement Challenger EUW/KR/NA.
- Recherche dynamique et index SQLite prérempli avec 1 577 identités EUW.
- Profil : niveau, rangs Solo/Duo et Flex, historique par lots de 10 matchs.
- Filtres de file côté Riot, rôle/champion dans les parties déjà chargées.
- Statistiques de champions et rôles calculées sur l'échantillon chargé.
- Match déplié : participants, K/D/A, CS, objets et dégâts aux champions.
- Recherche de partie en cours via Spectator-v5, avec état hors partie.

Le résumé précise combien de parties sont chargées. Les remakes détectés sont
exclus des statistiques de WR/KDA. Les jauges affichent la participation réelle
aux éliminations. Les données manquantes restent indisponibles ; aucun score
MVP, MMR ou classement global de champions n'est inventé.
La courbe de LP et son onglet ont été retirés.

## Images locales et cache persistant

Le pack `src/main/resources/riot-assets` fournit 1 080 PNG officiels du patch
16.24.1 : champions, objets, sorts et quelques icônes de profils. Le catalogue
et les noms des sorts sont également embarqués pour éviter d'attendre le CDN
au démarrage. La clé Riot n'est pas utilisée pour les images.

`data/ImageRepository.kt` cherche les ressources embarquées, puis les fichiers
locaux dans `data/image-cache`, puis le CDN officiel si nécessaire. Une image
supplémentaire téléchargée reste disponible après redémarrage. Les requêtes
concurrentes d'une même URL partagent un téléchargement. Les PNG sont vérifiés ;
un fichier corrompu est remplacé. La mémoire des images décodées est limitée à
300 entrées. La version du patch fait partie de l'URL et donc de la clé du cache.

Pour actualiser le pack avant de reconstruire l'application :

```powershell
python tools/prepare_images.py
```

Ce script nécessite Python 3, utilise la bibliothèque standard et reprend les
images déjà téléchargées. Les appels de profil, classement et matchs nécessitent
toujours Internet et une clé valide. Les emblèmes de rang conservent leur canal
alpha et s'affichent sans fond ajouté par le composant.

## Index de joueurs

`src/main/resources/data/players-euw.sqlite` est copié dans
`data/players-euw.sqlite` à la première utilisation. La copie modifiable conserve
les identités des joueurs EUW recherchés. La recherche utilise des requêtes
paramétrées, une normalisation des accents et un index de préfixes. Un joueur
absent de la base nécessite son Riot ID complet `pseudo#tag`.
Les identités issues des matchs sont des observations et peuvent avoir changé.
Cliquer une proposition locale recharge son profil actuel auprès de Riot.

Pour enrichir la base source avec une clé définie dans l'environnement :

```powershell
python tools/seed_euw.py --target 1500 --max-requests 400
```

Le script utilise les classements et les participants de matchs EUW1 officiels,
évite les doublons et respecte les limites de requêtes. L'import est borné et
aucun bouton de remplissage n'apparaît dans l'interface.

## Fichiers principaux

| Fichier | Rôle |
| --- | --- |
| `ui/HomeScreen.kt` | Accueil et recherche |
| `ui/PlayerScreen.kt` | Profil, résumé et navigation |
| `ui/PlayerSidebar.kt` | Rangs et statistiques latérales |
| `ui/MatchScoreboard.kt` | Cartes de match et tableau détaillé |
| `ui/OfficialImage.kt` | Images Compose et mémoire des bitmaps |
| `data/ImageRepository.kt` | Ressources et cache disque |
| `data/RiotApi.kt` | Appels Riot et métadonnées embarquées |
| `data/PlayerDatabase.kt` | SQLite et identités EUW |

## Vérifications

```powershell
.\kotlin.bat test
```

14 tests locaux couvrent les identifiants, la persistance SQLite, les statistiques
de matchs et le cache d'images. Le test réseau est optionnel : définir
`RIOT_API_KEY` et `RIOT_TEST_ID`, puis exécuter
`.\kotlin.bat test`.

Contrôle dans l'application : rangs sans carré de fond, absence de courbe LP,
résumé aligné et portraits/objets locaux dans l'historique.
Arrêter puis relancer l'application après des changements de code.

## Sources et crédits

Images et données : Riot Data Dragon ; emblèmes originaux Riot distribués par
CommunityDragon. Police Inter sous SIL Open Font License ; voir
`assets-licenses/Inter-OFL.txt`. API : https://developer.riotgames.com/docs/lol.

RiftTracker is not endorsed by Riot Games and does not reflect the views or
opinions of Riot Games or anyone officially involved in producing or managing
Riot Games properties. Riot Games and all associated properties are trademarks
or registered trademarks of Riot Games, Inc.

## Catalogue et style desktop

Le catalogue Champions est une page de l'application : grille de portraits
locaux, recherche par nom et filtres de classe. Cliquer une carte affiche les
détails dans la page. La grande fenêtre modale du catalogue a été supprimée.
Les formes ont des coins discrets ; les statistiques en pourcentage utilisent
des valeurs et des barres horizontales, sans jauges circulaires.

Les survols, clics et focus clavier utilisent une surbrillance rectangulaire
commune (`ui/FlatHover.kt`), sans onde circulaire Material. Les boutons texte
et les boutons bordés ont une forme rectangulaire explicite.
