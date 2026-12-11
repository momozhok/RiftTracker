# Journal de réalisation
### Application desktop RiftTracker

**Technologies :** Kotlin · Compose Multiplatform · SQLite · API Riot Games  
**Environnement :** IntelliJ IDEA

> **À propos de ce document**  
> Ce journal présente les demandes reformulées à partir des échanges de développement. Les prompts de conception Figma sont conservés séparément. Les clés API sont exclues du document.

---

## 01 — Création de la page d’accueil

**Objectif :** construire le premier écran de l’application.

> Développer la page d’accueil de RiftTracker en Kotlin avec Compose Multiplatform, dans un projet utilisable depuis IntelliJ IDEA. Reprendre la disposition et l’identité visuelle de la maquette existante.

---

## 02 — Intégration des données réelles

**Objectif :** afficher des informations provenant des services officiels.

> Connecter l’application aux API de Riot Games afin d’afficher des données réelles. Utiliser Data Dragon pour les ressources du jeu et signaler explicitement les informations indisponibles.

---

## 03 — Suivi du développement

**Objectif :** faciliter la compréhension des modifications.

> Indiquer les fichiers modifiés à chaque étape afin de permettre le suivi du développement dans IntelliJ IDEA et de faciliter la compréhension du code.

---

## 04 — Recherche dynamique

**Objectif :** proposer une recherche réactive et compréhensible.

> Ajouter une recherche dynamique proposant des suggestions pendant la saisie. Permettre la recherche d’un joueur à partir de son Riot ID complet et présenter clairement les états de chargement, les résultats et les erreurs.

---

## 05 — Index local des joueurs EUW

**Objectif :** conserver des suggestions de joueurs entre les sessions.

> Mettre en place une base SQLite contenant des identités de joueurs EUW issues des données officielles. Utiliser cet index pour fournir des suggestions persistantes, sans ajouter d’interface d’importation à l’application.

---

## 06 — Développement des pages joueur

**Objectif :** permettre la consultation détaillée des performances.

> Développer les pages de consultation des profils : identité, classements, historique des parties et performances. Utiliser le compte T12 momozhok#T12 pour vérifier l’intégration des données réelles.

> Poursuivre le travail directement dans l’application Kotlin ; la maquette Figma sert de référence visuelle.

---

## 07 — Corrections visuelles

**Objectif :** améliorer la lisibilité et la cohérence de l’interface.

> Corriger les espacements, les marges internes, les hauteurs de ligne et les alignements. Vérifier l’affichage dans différentes tailles de fenêtre et corriger les débordements.

> Points concernés :
- Alignement des textes et des statistiques.
- Régularité des espacements entre les composants.
- Adaptation des filtres et des cartes aux petites fenêtres.
- Présentation des messages d’erreur.
---

## 08 — Images et affichage des rangs

**Objectif :** accélérer l’affichage et préserver la qualité des ressources.

> Réduire les délais d’affichage des images grâce à des ressources officielles embarquées et à un cache persistant. Afficher les emblèmes de classement avec leur transparence et sans fond ajouté.

> Retirer la courbe de LP si les données disponibles ne permettent pas de représenter fidèlement l’évolution depuis le début de la saison. Harmoniser l’alignement des statistiques du résumé.

---

## 09 — Catalogue des champions et configuration

**Objectif :** améliorer la navigation et simplifier la configuration locale.

> Remplacer le catalogue présenté dans une grande fenêtre modale par une page desktop structurée, avec une recherche et des éléments régulièrement alignés.

> Remplacer les jauges circulaires par une présentation plus sobre. Permettre la lecture de la clé Riot depuis un fichier .env local afin d’éviter une nouvelle saisie à chaque lancement.

---

## 10 — États de survol et de clic

**Objectif :** harmoniser les interactions avec le style de l’application.

> Uniformiser les états de survol et de clic avec des surbrillances rectangulaires discrètes. Supprimer les effets circulaires et les formes arrondies sur ces interactions.
