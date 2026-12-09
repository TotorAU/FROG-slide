<img src="docs/FROG-icon.png" alt="Logo FROG-slide" width="200">

# FROG-slide

Lame FROG (Frugal Resolution Outside Golden regions) : script QuPath qui transforme une lame numérique entière (plusieurs gigaoctets) en une lame légère au format TIFF pyramidal ou OME-TIFF. La pleine résolution est conservée dans les régions annotées par le pathologiste, la résolution est réduite partout ailleurs.

## À quoi ça sert

* Réduire le volume : de quelques gigaoctets à quelques mégaoctets, en quelques secondes.
* Garder l'essentiel : navigation et zoom continus sur les régions choisies, vue d'ensemble du tissu, taille du pixel et grossissement conservés (mesures possibles dans QuPath).
* Usages : enseignement, partage de cas, archivage ciblé, constitution de corpus pour l'intelligence artificielle.
* Formats testés : SVS, NDPI, MRXS, DICOM et OME-TIFF, en fond clair comme en fluorescence multicanal.

## Prérequis

* [QuPath](https://qupath.github.io/) 0.5 ou ultérieure
* Aucune installation supplémentaire : un seul fichier, `FROG_WSI_export.groovy`

## Utilisation rapide

1. Ouvrez la lame dans QuPath et tracez des annotations, auxquelles vous attribuez une classe :
   * HR : régions à conserver en pleine résolution ;
   * MR : régions de contexte, en résolution divisée par 4 ;
   * EXCL : régions à effacer à tous les grossissements (étiquette, artefact…).
2. Ouvrez le script : Automate > Script editor > File > Open…, puis cliquez sur Run (une lame) ou Run for project (toutes les lames d'un projet).
3. Les résultats sont enregistrés dans le dossier `export_OMETIFF` du projet : la lame FROG (`.tif`, ou `.ome.tif` en format OME), un rapport (`.txt`) et un récapitulatif de tous les exports (`recapitulatif_exports.csv`).

Une lame sans annotation HR ni MR est signalée et ignorée. Les réglages (résolutions, format de sortie, cadres, compression…) se modifient dans la partie PARAMÈTRES en tête du script.

## Mode d'emploi

Le mode d'emploi complet (guide rapide, guide détaillé, dépannage, premiers pas avec QuPath) est disponible.

## Avertissement

Outil destiné à l'enseignement et à la recherche. La lame FROG perd définitivement la pleine résolution hors des régions annotées : elle ne remplace pas la lame entière pour le diagnostic, et ce script n'est pas un dispositif médical. Le nom de la lame d'origine est repris dans le fichier exporté : renommez la lame avant l'export si ce nom contient un identifiant de patient.

## Citation

Si vous utilisez ce script dans un travail publié, merci de le citer :
Uguen A, Uguen D, Le Rochais M et al. « Des lames virtuelles allégées pour l'enseignement et l'archivage ciblé en Anatomie et Cytologie Pathologiques : un outil libre fondé sur l'annotation des régions d'intérêt dans le logiciel QuPath », soumis pour publication. Version v11.1. DOI: 10.5281/zenodo.24971661

## Licence

Logiciel libre sous licence [GNU GPL v3.0] : utilisation, modification et diffusion libres et gratuites, à condition de conserver la mention des auteurs et de diffuser toute version modifiée sous la même licence.
© 2026 [Arnaud Uguen]

---

# FROG-slide (English)

FROG slide (Frugal Resolution Outside Golden regions): a QuPath script that turns a whole slide image (several gigabytes) into a lightweight slide in pyramidal TIFF or OME-TIFF format. Full resolution is kept in the regions annotated by the pathologist; resolution is reduced everywhere else.

## What it is for

* Reduce file size: from a few gigabytes to a few megabytes, in a few seconds.
* Keep what matters: continuous navigation and zoom in the selected regions, an overview of the whole tissue, and the original pixel size and magnification (measurements remain possible in QuPath).
* Uses: teaching, case sharing, targeted archiving, building datasets for artificial intelligence.
* Tested formats: SVS, NDPI, MRXS, DICOM and OME-TIFF, both brightfield and multichannel fluorescence.

## Requirements

* [QuPath](https://qupath.github.io/) 0.5 or later
* Nothing else to install: a single file, `FROG_WSI_export.groovy`

## Quick start

1. Open the slide in QuPath, draw annotations and assign each one a class:
   * HR: regions kept at full resolution;
   * MR: context regions, at 1/4 resolution;
   * EXCL: regions erased at every magnification (label, artefact…).
2. Open the script: Automate > Script editor > File > Open…, then click Run (one slide) or Run for project (all slides in a project).
3. Results are saved in the project's `export_OMETIFF` folder: the FROG slide (`.tif`, or `.ome.tif` in OME format), a report (`.txt`) and a summary of all exports (`recapitulatif_exports.csv`).

A slide without any HR or MR annotation is reported and skipped. Settings (resolutions, output format, frames, compression…) can be changed in the PARAMÈTRES section at the top of the script.

## User guide

The full user guide (quick guide, detailed guide, troubleshooting, getting started with QuPath) is available.

## Disclaimer

This tool is intended for teaching and research. A FROG slide permanently loses full resolution outside the annotated regions: it does not replace the whole slide image for diagnosis, and this script is not a medical device. The original slide name is copied into the exported file: rename the slide before export if its name contains a patient identifier.

## Citation

If you use this script in published work, please cite:
Uguen A, Uguen D, Le Rochais M et al. "Des lames virtuelles allégées pour l'enseignement et l'archivage ciblé en Anatomie et Cytologie Pathologiques : un outil libre fondé sur l'annotation des régions d'intérêt dans le logiciel QuPath", submitted for publication. Version v11.1. DOI: 10.5281/zenodo.24971661

## License

Free software under the [GNU GPL v3.0] license: free to use, modify and redistribute, provided the authors are credited and any modified version is distributed under the same license.
© 2026 [Arnaud Uguen]
