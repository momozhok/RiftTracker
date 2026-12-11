# RiftTracker

Application desktop de suivi de performances sur **League of Legends**, développée en **Kotlin** avec **Compose Multiplatform**.

RiftTracker réunit la recherche de joueurs, leurs classements et leur historique de parties dans une interface sombre adaptée au bureau. Les profils et statistiques proviennent des services officiels de Riot Games.

## Fonctionnalités

- **Recherche de joueurs** par Riot ID, avec suggestions locales persistantes pour EUW.
- **Profil détaillé** : niveau, icône et rangs Solo/Duo et Flex.
- **Historique paginé** par lots de 10 matchs, avec filtres de file, rôle et champion.
- **Statistiques de performance** : taux de victoire, KDA, dégâts et résultats par champion ou rôle.
- **Tableau des scores** : participants, objets, sorts, CS et dégâts aux champions.
- **Partie en cours** via Spectator-v5.
- **Catalogue de champions** avec recherche et filtres de classe.
- **Classement Challenger** pour EUW, KR et NA.
- **Images officielles embarquées** et cache disque pour accélérer leur affichage.

## Stack technique

| Composant | Technologie |
| --- | --- |
| Langage | Kotlin 2.2.21 |
| Interface | Compose Multiplatform Desktop 1.9.0, Material3 1.8.2 |
| Construction du projet | Kotlin Toolchain 0.15.0 |
| Exécution | JVM 21 |
| Persistance | SQLite via JDBC |
| Traitements asynchrones | Kotlin Coroutines |
| Données et ressources | Riot Games API, Data Dragon, CommunityDragon |

Le projet utilise Kotlin Toolchain, sans Gradle. La disposition des sources est configurée avec `layout: maven-like` ; Maven n’est pas nécessaire.

## Installation

### Prérequis

- IntelliJ IDEA avec les plugins **Kotlin** et **Kotlin Toolchain**.
- Une connexion Internet pour le premier téléchargement des outils et les appels Riot.
- Une clé API Riot valide pour les profils, les classements et les matchs.
- Python 3 uniquement pour les scripts facultatifs de préparation des ressources.

Le wrapper télécharge les outils nécessaires au premier lancement. Un JDK 21 compatible peut être fourni via `JAVA_HOME` ou provisionné par Kotlin Toolchain.

### Configuration de la clé Riot

Depuis la racine du projet, copier le fichier de configuration :

```powershell
Copy-Item .env.example .env
```

Renseigner la clé dans `.env` :

```dotenv
RIOT_API_KEY=votre_cle_riot
```

Une variable d’environnement `RIOT_API_KEY` non vide prend la priorité sur ce fichier. La clé peut également être saisie dans l’application. Le bouton **Relire .env**, accessible depuis **Clé API**, recharge la configuration pendant la session.

Le fichier `.env` est ignoré par Git. Une clé de développement Riot expire régulièrement : remplacer sa valeur lorsqu’elle n’est plus valide.

### Lancement sous Windows

```powershell
.\kotlin.bat run --no-compose-hot-reload
```

Ou double-cliquer sur `lancer.bat`.

### Lancement dans IntelliJ IDEA

1. Ouvrir le dossier contenant `module.yaml`.
2. Attendre la synchronisation Kotlin Toolchain.
3. Sélectionner la configuration **RiftTracker**.
4. Cliquer sur **Run** ou utiliser **Maj + F10**.

La configuration partagée se trouve dans `.run/RiftTracker.run.xml`. **Compose Hot Reload doit rester désactivé** : une incompatibilité de versions du mode de rechargement a été observée avec cette configuration. Arrêter puis relancer l’application après une modification du code.

### Linux et macOS

```bash
chmod +x kotlin
./kotlin run --no-compose-hot-reload
```

Les ressources natives sont sélectionnées selon le système. La validation visuelle du projet a été réalisée sous Windows ; les autres systèmes restent à vérifier.

## Utilisation

Saisir un identifiant complet au format `pseudo#tag`, puis sélectionner le joueur. Les suggestions partielles EUW reposent sur l’index SQLite local : elles ne constituent pas une recherche exhaustive de tous les comptes Riot.

Depuis un profil, sélectionner une file ou un rôle, ouvrir une carte de match pour consulter son tableau des scores et utiliser **Charger 10 parties supplémentaires** pour étendre l’historique.

Le bouton **Mon profil** est actuellement configuré pour le compte `T12 momozhok#T12` sur EUW.

## Architecture

| Emplacement | Responsabilité |
| --- | --- |
| `module.yaml` | Versions, dépendances et configuration JVM |
| `src/main/kotlin/fr/rifttracker/Main.kt` | Point d’entrée et fenêtre desktop |
| `src/main/kotlin/fr/rifttracker/ui/` | Écrans, composants réutilisables et thème |
| `src/main/kotlin/fr/rifttracker/data/` | Modèles, API, SQLite et cache des images |
| `src/main/resources/` | Images, polices, métadonnées et base initiale |
| `src/test/kotlin/` | Tests automatisés |
| `tools/` | Préparation des images et enrichissement de l’index EUW |
| `PROMPTS.md` | Journal des demandes de développement reformulées |

L’interface est pilotée par des états observables Compose. Les accès réseau, fichiers et SQLite s’exécutent en arrière-plan avec les coroutines. Les réponses JSON sont converties en modèles Kotlin avant leur affichage.

### Données locales

| Chemin | Contenu |
| --- | --- |
| `data/players-euw.sqlite` | Copie modifiable de l’index des identités EUW |
| `data/image-cache/` | Images supplémentaires téléchargées depuis Data Dragon |
| `data/native/` | Bibliothèques natives extraites lors de l’exécution |

Ces fichiers sont créés localement et exclus du dépôt. La base initiale embarquée contient 1 577 identités EUW et est copiée à la première utilisation. Les profils consultés enrichissent cet index.

Les images sont recherchées dans les ressources embarquées, puis dans le cache disque, puis sur le CDN officiel. Un cache mémoire limite le nombre de bitmaps décodés à 300 entrées.

## Tests

```powershell
.\kotlin.bat test
```

Les 14 tests locaux couvrent la validation des identifiants, la lecture de configuration, la persistance SQLite, les calculs des matchs et le cache des images.

Un test d’intégration Riot est activé uniquement lorsque les deux variables suivantes sont définies :

```powershell
$env:RIOT_API_KEY = "votre_cle_riot"
$env:RIOT_TEST_ID = "pseudo#tag"
.\kotlin.bat test
```

Le compte de test doit disposer de parties accessibles. Ce test effectue de véritables appels réseau et peut être affecté par les limites ou la disponibilité des services Riot.

## Maintenance des ressources

Actualiser les métadonnées et images officielles avant une reconstruction :

```powershell
python tools/prepare_images.py
```

Le pack embarqué correspond au patch **16.24.1** et contient 1 080 PNG officiels. Il n’est pas automatiquement remplacé à chaque lancement.

Enrichir la base source EUW avec une clé fournie par la variable d’environnement `RIOT_API_KEY` :

```powershell
python tools/seed_euw.py --target 1500 --max-requests 400
```

Ces opérations sont facultatives pour utiliser l’application.

## Limites connues

- Les statistiques du profil sont calculées sur les parties chargées, pas sur l’ensemble de la saison. Les remakes détectés sont exclus des statistiques WR/KDA.
- Le filtre de file est transmis à Riot ; les filtres de rôle et de champion portent sur les matchs déjà chargés.
- L’index de suggestions persistant concerne uniquement EUW.
- Les détails des matchs sont conservés en mémoire pendant la session ; ils ne sont pas persistés dans SQLite.
- Les services Riot nécessitent une connexion et une clé valide. En cas de limitation, respecter le délai affiché avant de réessayer.
- Aucun score MVP, MMR ou classement global de champions n’est estimé. Les valeurs indisponibles sont signalées.
- Les observations locales de rang ne représentent pas un historique complet de saison ; aucune courbe saisonnière de LP n’est affichée.

## Dépannage

| Problème | Solution |
| --- | --- |
| Fenêtre vide avec une exception de Hot Reload | Utiliser la configuration **RiftTracker** ou ajouter `--no-compose-hot-reload` |
| Clé refusée ou expirée | Mettre à jour `.env`, puis choisir **Relire .env** |
| Limite de requêtes atteinte | Attendre le délai indiqué, puis réessayer |
| Aucun résultat dans les suggestions | Saisir le Riot ID complet avec son tag |
| Premier lancement lent | Laisser les outils et dépendances terminer leur téléchargement |

## Crédits

- Données et ressources du jeu : [Riot Games / Data Dragon](https://developer.riotgames.com/docs/lol/).
- Emblèmes de classement : ressources Riot distribuées par [CommunityDragon](https://www.communitydragon.org/).
- Police : [Inter](https://rsms.me/inter/), sous SIL Open Font License ; texte fourni dans `assets-licenses/Inter-OFL.txt`.

Les images et marques du jeu restent la propriété de leurs ayants droit.

RiftTracker is not endorsed by Riot Games and does not reflect the views or opinions of Riot Games or anyone officially involved in producing or managing Riot Games properties. Riot Games and all associated properties are trademarks or registered trademarks of Riot Games, Inc.
