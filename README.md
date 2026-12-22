# Zombie Shooter 2, version Android

Le même jeu que la version Java pour Windows, avec des commandes au doigt. Android 10 ou plus récent.

## Installer
Copier `app-release.apk` sur le téléphone, l'ouvrir, et accepter l'installation d'une « source inconnue ». Une nouvelle version s'installe par-dessus l'ancienne et garde la progression.

## Jouer
- **Bouger** : le pouce côté gauche, n'importe où. Une petite marge au centre, puis pleine vitesse vers le haut ou le bas.
- **Tirer** : rester appuyé n'importe où à droite.
- **★** : le pouvoir, quand l'anneau est plein. **❤** : une vie, quand on peut la payer.
- **Centrale** : glisser vers la droite pour avancer. **Boxe** : toucher à gauche pour esquiver.
- Options : autre façon de bouger, sensibilité, gaucher, vibrations. Une manette Bluetooth marche aussi.

## Construire
Le dossier `zombie-shooter-2-java` doit être juste à côté : ses classes, ses images et ses sons sont repris à chaque construction, sans être modifiés.

    gradlew assembleRelease

- `app/src/main/java/jeu` : les classes propres au téléphone. Elles remplacent celles du même nom.
- `app/src/main/java/awt` : le dessin de Java, refait avec celui d'Android.
- `app/retouches.txt` : les petites différences. Si un passage a changé dans la version Java, la construction s'arrête et dit lequel.
- `app/src/main/resources/langues-android.json` : les traductions des textes propres au téléphone.

La police est Cutive Mono (licence libre SIL Open Font License).
