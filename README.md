# Zombie Shooter 2, version Android

## ⬇️ [TÉLÉCHARGER LE JEU](https://github.com/MarmeMaxime/zombie-shooter-2-android/releases/latest/download/Zombie-Shooter-2.apk)

Pour les téléphones Android (10 ou plus récent). Touche le lien **depuis le téléphone**, ouvre le fichier téléchargé, et autorise l'installation depuis ton navigateur quand Android le demande. (Le bouton vert « Code » ne donne pas le jeu, seulement son code.)
Quand une nouvelle version sort, le jeu le dit, et un bouton du menu la télécharge. Elle s'installe par-dessus l'ancienne et garde la progression.

C'est le même jeu que la [version Windows](https://github.com/MarmeMaxime/zombie-shooter-2-java), avec des commandes au doigt.

## Jouer
- **Bouger** : le pouce côté gauche, n'importe où. Une petite marge au centre, puis pleine vitesse vers le haut ou le bas.
- **Tirer** : rester appuyé n'importe où à droite.
- **★** : le pouvoir, quand l'anneau est plein. **❤** : une vie, quand on peut la payer.
- **Centrale et Désert** : glisser vers la droite pour avancer. **Encerclement** : un bouton de tir de chaque côté, le perso se retourne tout seul. **Boxe contre Gégé** : toucher à gauche pour esquiver. **Mode Boxe** : garde (à tenir) et esquive d'un côté, coup rapide, coup lourd et uppercut de l'autre.
- **Cauchemar** : toucher les monstres à droite, glisser sur le terrain pour viser, lever le doigt pour envoyer le groupe. Finir sur la barre annule.
- Options : autre façon de bouger, sensibilité, gaucher, vibrations. Une manette Bluetooth marche aussi.

## Publier une version pour les joueurs
Committer et pousser ne change rien pour eux. Quand une version est prête, et seulement là :

```powershell
powershell -ExecutionPolicy Bypass -File publier.ps1 1.2
```

Le jeu est fabriqué et signé sur ce PC avec la clé du dossier `cle` (jamais dans le dépôt, à sauvegarder ailleurs), puis GitHub le publie dans les « releases ». La version Java est prise à son dernier commit, pas dans son état du moment.

## Construire
Le dossier `zombie-shooter-2-java` doit être juste à côté : ses classes, ses images et ses sons sont repris à chaque construction, sans être modifiés.

```powershell
.\gradlew.bat assembleRelease
```

- `app/src/main/java/jeu` : les classes propres au téléphone. Elles remplacent celles du même nom.
- `app/src/main/java/awt` : le dessin de Java, refait avec celui d'Android.
- `app/retouches.txt` : les petites différences. Si un passage a changé dans la version Java, la construction s'arrête et dit lequel.
- `app/src/main/resources/langues-android.json` : les traductions des textes propres au téléphone.

La police est Cutive Mono (licence libre SIL Open Font License).
