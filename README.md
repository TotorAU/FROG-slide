**Lame FROG** (*Frugal Resolution Outside Golden regions*) : script QuPath qui transforme une lame numérique entière (plusieurs gigaoctets) en une lame légère au format OME-TIFF pyramidal. La pleine résolution est conservée dans les régions annotées par le pathologiste, la résolution est réduite partout ailleurs.

*English: QuPath script exporting whole slide images as lightweight FROG slides — annotation-guided multi-resolution OME-TIFF, with full resolution in annotated regions and reduced resolution elsewhere.*

## À quoi ça sert

- **Réduire le volume** : de quelques Gigaoctets à quelques Megaoctets en quelques secondes
- **Garder l'essentiel** : navigation et zoom continus sur les régions choisies, vue d'ensemble du tissu, taille du pixel et grossissement conservés (mesures possibles dans QuPath).
- **Usages** : enseignement, partage de cas, archivage ciblé, constitution de corpus pour l'intelligence artificielle.
- **Formats testés** : SVS, NDPI, MRXS, DICOM et OME-TIFF, en fond clair comme en fluorescence multicanal

## Prérequis

- [QuPath](https://qupath.github.io) 0.5 ou ultérieure
- Aucune installation supplémentaire : un seul fichier, `FROG_WSI_export.groovy`

## Utilisation rapide

1. Ouvrez la lame dans QuPath et tracez des annotations, auxquelles vous attribuez une classe :
   - **HR** : régions à conserver en pleine résolution ;
   - **MR** : régions de contexte, en résolution divisée par 4 ;
   - **EXCL** : régions à effacer à tous les grossissements (étiquette, artefact…).
2. Ouvrez le script : *Automate > Script editor > File > Open…*, puis cliquez sur **Run** (une lame) ou **Run for project** (toutes les lames d'un projet).
3. Les résultats sont enregistrés dans le dossier `export_OMETIFF` du projet : la lame FROG (`.ome.tif`), un rapport (`.txt`) et un récapitulatif de tous les exports (`recapitulatif_exports.csv`).

Une lame sans annotation HR ni MR est signalée et ignorée. Les réglages (résolutions, cadres, compression…) se modifient dans la partie **PARAMÈTRES** en tête du script.

## Mode d'emploi

Le mode d'emploi complet (guide rapide, guide détaillé, dépannage, premiers pas avec QuPath) est disponible.

## Avertissement

Outil destiné à l'enseignement et à la recherche. La lame FROG perd définitivement la pleine résolution hors des régions annotées : elle ne remplace pas la lame entière pour le diagnostic, et ce script n'est pas un dispositif médical. Le nom de la lame d'origine est repris dans le fichier exporté : renommez la lame avant l'export si ce nom contient un identifiant de patient.

## Citation

Si vous utilisez ce script dans un travail publié, merci de le citer :

> Uguen A, Uguen D, Le Rochais M et al."Des lames virtuelles allégées pour l'enseignement et l'archivage ciblé en Anatomie et Cytologie Pathologiques: un outil libre fondé sur l'annotation des régions d'intérêt dans le logiciel QuPath", soumis pour publcation Version v1.1. Zenodo ; 2026. DOI : [10.5281/zenodo.numéro]


## Licence

Logiciel libre sous licence [GNU GPL v3.0]: utilisation, modification et diffusion libres et gratuites, à condition de conserver la mention des auteurs et de diffuser toute version modifiée sous la même licence.

© 2026 [Arnaud Uguen]
