# Multi-Skin

Mod Architectury pour Minecraft **1.21.1**, disponible sur Fabric et NeoForge.
Il ajoute des skins personnalisés, la gestion des parties du corps et le
réglage de la taille des joueurs.

## Skins

Le menu des skins s'ouvre avec **F12**. Il permet de créer, modifier, dupliquer
et supprimer des skins, de les organiser dans des dossiers, et de choisir leur
modèle (`slim` ou `steve`), leur taille et les parties du corps à masquer. Les
images peuvent être chargées depuis une URL ou un fichier local.

La bibliothèque locale est stockée dans `multi-skin/skins/` dans le dossier du
jeu. La taille d'un skin est configurable entre **10 et 1000 cm** ; les limites
par défaut sont **50 à 300 cm** et la valeur par défaut est **180 cm**.

Les commandes de skin s'appliquent au joueur qui les exécute :

```text
/skin slim <url> [taille_en_cm]
/skin steve <url> [taille_en_cm]
/skin reset
```

Les opérateurs peuvent aussi appliquer ou réinitialiser les skins d'autres
joueurs :

```text
/skinadmin <players> slim <url> [taille_en_cm]
/skinadmin <players> steve <url> [taille_en_cm]
/skinadmin <players> reset
```

## Parties du corps

Les opérateurs peuvent masquer ou rétablir les bras et les jambes des joueurs.
Les parties choisies dans un skin sont appliquées avec ce skin.

```text
/bodypart remove <players> arm right
/bodypart add <players> leg left
/bodypart reset <players>
```

## Taille

La taille modifie l'échelle du joueur. Les effets de la taille sur la vitesse de
déplacement et la portée se règlent par les opérateurs avec :

```text
/multiskinconfig get
/multiskinconfig size speed <coefficient>
/multiskinconfig size reach <coefficient>
/multiskinconfig reload
```

Les coefficients sont compris entre `0.0` et `2.0`. Ces options `size speed`
et `size reach` règlent les effets Pehkui.

Les opérateurs peuvent limiter la taille des joueurs en centimètres. Toute
taille existante ou demandée en dehors des limites est ramenée à la limite la
plus proche :

```text
/multiskinconfig get size height
/multiskinconfig size height min <10-1000>
/multiskinconfig size height max <10-1000>
```

La limite minimale ne peut pas dépasser la limite maximale. Les limites par
défaut sont `50` et `300` cm. Dans l'éditeur de skin, le petit bouton à gauche
du réglage de taille permet de choisir entre le curseur et la saisie directe
en centimètres ; ce choix est conservé jusqu'à la fermeture du jeu.

La taille maximale autorisée pour les images de skin se règle séparément. Les
opérateurs peuvent choisir une limite parmi `64`, `128`, `256`, `512` et `1024` :

```text
/multiskinconfig skin size <64|128|256|512|1024>
/multiskinconfig get skin size
```

La limite autorise également toutes les tailles inférieures parmi ces choix :
par exemple, une limite à `512` accepte les skins `64×64`, `128×128`, `256×256`
et `512×512`. La limite par défaut est `1024`. La configuration est enregistrée
dans `config/multi-skin/config.json`.

## Installation

Nécessite Minecraft `1.21.1`, Java 21 ou supérieur, Architectury API `13.0.8`
ou supérieur et Pehkui `3.8.3` ou supérieur. Sur Fabric, installez aussi
Fabric Loader et Fabric API. Sur NeoForge, installez NeoForge et Forgified
Fabric API.
