# Giant Doors 1.0.0 (Minecraft 1.21.1, Fabric, Java 21)

Pas encore compilé ni testé en jeu.

## Compiler
Windows : `gradlew.bat build` ; Linux/macOS : `./gradlew build`.
JAR : `build/libs/giant-doors-1.0.0.jar`.

## Installer
Fabric Loader 1.21.1, puis dans `mods/` : ce JAR et Fabric API 1.21.1.

## Utiliser (mode Créatif)
1. Construire la porte, prendre le Door Selector (onglet Giant Doors).
2. Clic droit sur un coin, puis sur le coin opposé : l'interface s'ouvre.
3. Choisir mode, sens, distance, durées.
4. « Associer un contrôleur », puis clic droit sur un Door Controller placé hors de la sélection.
5. Alimenter le contrôleur avec un bouton ou une plaque.

Reconfigurer : clic droit avec le Selector sur la porte ou son contrôleur.
Annuler : accroupi + clic droit. Limites : `config/giantdoors.properties`.

## Limites connues
- Les battants pivotent de 90° uniquement.
- Épaisseur d'une porte à battants : au plus la moitié de sa largeur.
- Vertical et coulissant : l'espace d'arrivée doit être vide (prévoir une cavité).
- Pendant le mouvement, la porte n'a pas de collision.
- Coffres, panneaux, bannières et têtes sont invisibles pendant le mouvement (contenu conservé).
- Sable, gravier et blocs indestructibles sont refusés.
- Arrêt brutal (crash) pendant une animation : faire une sauvegarde du monde avant les tests.

## À tester
- [ ] Les trois modes, ouverture puis fermeture
- [ ] Porte de largeur impaire et d'épaisseur 2 ou plus
- [ ] Escaliers et dalles orientés après rotation
- [ ] Coffre rempli dans la porte
- [ ] Bouton et plaque : une seule action par appui
- [ ] Quitter puis rouvrir le monde, porte ouverte et en mouvement
- [ ] Multijoueur
