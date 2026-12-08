/**
 * FROG-slide - Lame FROG (Frugal Resolution Outside Golden regions)
 * Export multi-résolution guidé par annotations, en TIFF ou OME-TIFF pyramidal
 * Version v11.1 - https://github.com/TotorAU/FROG-slide
 *
 * MODIFICATIONS (2026-12-08, v11 -> v11.1, compatibilité Cytomine) :
 *  - tuiles JPEG déclarées en YCbCr (PhotometricInterpretation = 6, avec YCbCrSubSampling
 *    et ReferenceBlackWhite), conformément au contenu réel des flux JPEG : la v11 les
 *    déclarait en RGB, ce que libtiff refuse ("Improper JPEG sampling factors") et que
 *    libvips affiche avec de fausses couleurs ; Cytomine échouait à la conversion ;
 *  - nouveau paramètre FORMAT_SORTIE : "TIFF" (défaut) = TIFF pyramidal classique, niveaux
 *    chaînés comme IFD principaux, lisible par Cytomine, OpenSlide, libvips et QuPath ;
 *    "OME" = OME-TIFF pyramidal (niveaux en SubIFD) comme en v11 ;
 *  - taille de pixel écrite aussi dans les balises TIFF XResolution / YResolution ;
 *  - horodatage par défaut sans points dans le nom de fichier (dd-HH-mm-ss).
 * --------------------------------------------------------------------------------------
 *
 * Copyright (C) 2026 [Arnaud Uguen, CHU de Brest, service d'Anatomie et Cytologie Pathologiques, Brest F-29220, France; Université de Brest, Inserm LBAI, UMR1227, Brest, France ]
 *
 * LICENCE
 * Ce programme est un logiciel libre : vous pouvez le redistribuer et/ou le modifier
 * selon les termes de la GNU General Public License telle que publiée par la
 * Free Software Foundation, version 3 de la licence (GPL-3.0), la même que QuPath.
 * En résumé :
 *  - utilisation, copie et diffusion libres et gratuites, y compris dans un cadre commercial ;
 *  - toute copie, même partielle, doit conserver cet en-tête (mention des auteurs et de la licence) ;
 *  - toute version modifiée et diffusée doit l'être sous GPL-3.0, avec son code source,
 *    en indiquant les modifications et leur date.
 * Ce programme est distribué dans l'espoir qu'il sera utile, mais SANS AUCUNE GARANTIE,
 * ni explicite ni implicite, y compris de qualité marchande ou d'adéquation à un usage
 * particulier. Texte complet : fichier LICENSE du dépôt, ou https://www.gnu.org/licenses/gpl-3.0.html
 *
 * This program is free software: you can redistribute it and/or modify it under the terms
 * of the GNU General Public License as published by the Free Software Foundation, version 3.
 * It is distributed WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See <https://www.gnu.org/licenses/>.
 *
 * CITATION
 * Si vous utilisez ce script dans un travail publié, merci de citer :
 * Uguen A, Uguen D, Le Rochais M et al."Des lames virtuelles allégées pour l'enseignement et l'archivage ciblé en Anatomie et Cytologie Pathologiques: un outil libre fondé sur l'annotation des régions d'intérêt dans le logiciel QuPath"
 * soumis pour publcation DOI du script :  DOI: 10.5281/zenodo.24946517 
 *
 * AVERTISSEMENT
 * Outil destiné à l'enseignement et à la recherche. La lame FROG perd irréversiblement
 * la pleine résolution hors des régions annotées : elle ne remplace pas la lame numérique
 * entière pour le diagnostic, et ce script n'est pas un dispositif médical.
 * Le nom de la lame d'origine est repris dans le fichier exporté et dans le rapport :
 * renommez la lame dans QuPath avant l'export si ce nom contient un identifiant de patient.
 *
 * --------------------------------------------------------------------------------------
 * FONCTIONNEMENT
 *  - annotations "HR" (haute résolution)    : downsample DS_HIGH   (1 = pleine résolution)
 *  - annotations "MR" (moyenne résolution)   : downsample DS_MEDIUM
 *  - annotations "EXCL" (exclusion)           : effacées (vides) à tous les niveaux
 *  - reste de la lame                         : downsample DS_FOND
 *  - fond flou conservé aux faibles grossissements (DS >= DS_FOND_FLOU_MIN),
 *    vide aux forts grossissements (blanc en fond clair, noir en fluorescence),
 *    tuiles vides stockées une seule fois
 *  - cadres imprimés dans l'image autour des zones MR et HR
 *  - images RGB (HE, IHC...) et fluorescence (multicanal, 8 / 16 bits, virgule flottante)
 *  - Z-stacks et séries temporelles : tous les plans sont exportés
 *  - taille de pixel, grossissement, noms et couleurs des canaux repris de la lame telle qu'ouverte dans QuPath
 *  - nom de sortie : <lame>_HR_DS<x>_MR_DS<y>_<horodatage>.tif (ou .ome.tif en format OME)
 *  - bilan des tailles affiché en fin d'export et enregistré dans un .txt,
 *    avec le processeur, les cœurs utilisés et la RAM de l'ordinateur
 *  - récapitulatif CSV de tous les rapports .txt du dossier export_OMETIFF
 *
 * Écriture du TIFF par le script lui-même : les tuiles vides ne sont encodées qu'une
 * fois et partagées, seules les tuiles utiles sont calculées (en parallèle).
 *
 * Les annotations sont reconnues par leur CLASSE ou leur NOM (sans tenir
 * compte des majuscules). Si une zone HR est incluse dans une zone MR,
 * c'est la résolution HR qui l'emporte. Une zone EXCL l'emporte sur tout :
 * HR, MR, fond et cadres y sont effacés.
 *
 * UTILISATION
 * 1. Dans la lame ouverte dans QuPath, annoter les régions et leur attribuer la classe
 *    HR, MR ou EXCL (au moins une zone HR ou MR ; sinon la lame est signalée et ignorée).
 * 2. Automate > Script editor > File > Open... (ce fichier), puis Run
 *    (ou Run for project pour toutes les lames d'un projet).
 * 3. Résultat : dossier export_OMETIFF du projet (ou dossier personnel hors projet) :
 *    fichier .tif (ou .ome.tif), rapport .txt et recapitulatif_exports.csv.
 * Les réglages se modifient dans la partie PARAMÈTRES ci-dessous.
 * Mode d'emploi détaillé : voir le dépôt GitHub.
 *
 * QuPath 0.5.x / 0.6.x
 */
import groovy.transform.CompileStatic
import qupath.lib.regions.RegionRequest
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Rectangle
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.awt.image.DataBuffer
import java.awt.image.DataBufferByte
import java.awt.image.Raster
import java.awt.image.WritableRaster
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.zip.Deflater
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.ImageWriter
import javax.imageio.stream.ImageOutputStream
import javax.imageio.stream.MemoryCacheImageOutputStream

// Identification du script (reprise dans le rapport et dans les métadonnées du fichier)
def    VERSION_SCRIPT  = "FROG-slide v11.1"
def    DEPOT_SCRIPT    = "https://github.com/TotorAU/FROG-slide"

// ======================= PARAMÈTRES =======================
// Noms des classes (ou noms) d'annotations
def    NOM_HIGH        = "HR"
def    NOM_MEDIUM      = "MR"
def    NOM_EXCL        = "EXCL"   // zones à effacer (étiquette, artefact, autre fragment...)

// Degrés de downsample (1 = pleine résolution, 4 = 1/4, 16 = 1/16...)
double DS_HIGH         = 1
double DS_MEDIUM       = 4
double DS_FOND         = 40

// Fond hors annotations :
//  - aux niveaux de downsample >= DS_FOND_FLOU_MIN : tissu visible (flou si DS < DS_FOND)
//  - aux niveaux plus fins : vide uniforme (tuiles identiques, stockées une seule fois)
// 1 = fond flou à tous les niveaux (fichier lourd), DS_FOND = fond vide dès qu'on zoome
double DS_FOND_FLOU_MIN = 16

// Z-stacks : false = une annotation vaut pour tous les plans Z et tous les temps,
//            true  = seulement pour le plan (Z, T) sur lequel elle a été dessinée
boolean ZONES_PAR_PLAN = false

// Nombre de tuiles calculées en parallèle (0 = autant que de cœurs du processeur)
int    NB_THREADS      = 0

// Cadres des images RGB : couleur en hexadécimal (null pour ne pas dessiner de cadre)
def    COULEUR_HIGH    = "#E3001B"   // rouge
def    COULEUR_MEDIUM  = "#0072CE"   // bleu
// Cadres des images de fluorescence : intensité maximale dans tous les canaux.
// Mettre false si l'image doit être analysée (seuillage, détection de cellules).
// Pas de cadre pour les images en virgule flottante.
boolean CADRES_FLUO    = true
int    EPAISSEUR_CADRE = 6           // épaisseur en pixels à l'écran, identique à chaque niveau
boolean CADRE_RECTANGLE = false      // false = suit le contour de l'annotation, true = rectangle englobant

// Grossissement de l'objectif enregistré dans le fichier (affiché par QuPath) :
// null = repris de la lame ; mettre par ex. 20 ou 40 si la lame d'origine ne l'indique pas
def    GROSSISSEMENT   = null

// Horodatage ajouté au nom (jour-heure-minutes-secondes)
// Éviter les points : certains logiciels (dont Cytomine) lisent mal les noms à points multiples
def    FORMAT_HORODATAGE = "dd-HH-mm-ss"   // ex. "yyyy-MM-dd_HH-mm-ss" pour la date complète

// Format du fichier :
//  "TIFF" = TIFF pyramidal classique (.tif), niveaux chaînés : s'ouvre dans Cytomine,
//           QuPath, OpenSlide, libvips. Réservé aux images RGB à un seul plan (pas de Z / T) ;
//           pour les autres images, le script passe automatiquement en "OME".
//           Le grossissement n'y est pas enregistré (la taille de pixel, si).
//  "OME"  = OME-TIFF pyramidal (.ome.tif, niveaux en SubIFD) : grossissement, canaux,
//           Z-stacks et séries temporelles décrits dans les métadonnées OME.
def    FORMAT_SORTIE   = "TIFF"

// Pyramide de sortie
// 1024 = 4 fois moins de tuiles : export un peu plus rapide et fichier plus léger
// (moins de pointeurs de tuiles), affichage légèrement moins fluide dans certains visualiseurs
int    TAILLE_TUILE    = 512
double FACTEUR_NIVEAUX = 4           // écart entre deux niveaux (2 ou 4)
// Compression des images RGB : "JPEG" (léger) ou "ZLIB" (sans perte, beaucoup plus lourd).
// La fluorescence est toujours en ZLIB, sans perte, pour ne pas fausser les intensités.
def    COMPRESSION_RGB = "JPEG"
float  QUALITE_JPEG    = 0.85        // 0 à 1 : plus haut = plus fidèle mais plus lourd
// ==========================================================

// Downsample à partir duquel le tissu hors annotations est visible
double dsFondVisible = Math.min(DS_FOND, DS_FOND_FLOU_MIN)

def imageData = getCurrentImageData()
if (imageData == null) { println "Aucune image ouverte."; return }
def server = imageData.getServer()

// Type d'image : valeur des zones vides et des cadres, canal par canal
boolean rgb = server.isRGB()
int nCanaux = rgb ? 3 : server.nChannels()
String typePixel = server.getPixelType().name()
double[] valeursVides = new double[nCanaux]
Arrays.fill(valeursVides, rgb ? 255d : 0d)
Double maxType = [UINT8: 255d, INT8: 127d, UINT16: 65535d, INT16: 32767d][typePixel]
def valeursCadre = { String hex ->
    if (rgb) {
        if (!hex) return null
        def c = Color.decode(hex)
        return [c.getRed(), c.getGreen(), c.getBlue()] as double[]
    }
    if (!CADRES_FLUO || maxType == null) return null
    double[] v = new double[nCanaux]
    Arrays.fill(v, maxType)
    return v
}

def annotationsPour = { String nom ->
    getAnnotationObjects().findAll {
        it.getPathClass()?.toString()?.equalsIgnoreCase(nom) ||
        it.getName()?.equalsIgnoreCase(nom)
    }
}
def annotHigh   = annotationsPour(NOM_HIGH)
def annotMedium = annotationsPour(NOM_MEDIUM)
def roisHigh    = annotHigh.collect { it.getROI() }
def roisMedium  = annotMedium.collect { it.getROI() }
def formesHigh   = roisHigh.collect { it.getShape() }
def formesMedium = roisMedium.collect { it.getShape() }
def annotExcl   = annotationsPour(NOM_EXCL)
def roisExcl    = annotExcl.collect { it.getROI() }
def formesExcl  = roisExcl.collect { it.getShape() }
if (formesHigh.isEmpty() && formesMedium.isEmpty()) {
    println "Aucune annotation '${NOM_HIGH}' ni '${NOM_MEDIUM}' trouvée (classe ou nom)."
    return
}

// Ordre important : Medium d'abord, High ensuite (High recouvre Medium)
def niveaux = [
    new Niveau("Medium", roisMedium, DS_MEDIUM, valeursCadre(COULEUR_MEDIUM)),
    new Niveau("High",   roisHigh,   DS_HIGH,   valeursCadre(COULEUR_HIGH))
].findAll { !it.formes.isEmpty() }
// Zones à effacer (null s'il n'y en a pas)
def exclusion = roisExcl.isEmpty() ? null : new Niveau("Exclusion", roisExcl, 1, null)

// ---------- Nom et chemin de sortie ----------
def fmtDs = { double v -> v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v) }
def horodatage = LocalDateTime.now().format(DateTimeFormatter.ofPattern(FORMAT_HORODATAGE))
def nom = GeneralTools.stripExtension(server.getMetadata().getName())
def base = "${nom}_HR_DS${fmtDs(DS_HIGH)}_MR_DS${fmtDs(DS_MEDIUM)}_${horodatage}"
def dossier = getProject() != null ? buildFilePath(PROJECT_BASE_DIR, 'export_OMETIFF')
                                   : System.getProperty('user.home')
mkdirs(dossier)
// Format effectif : TIFF classique seulement pour une image RGB à un seul plan
boolean formatOme = !FORMAT_SORTIE.equalsIgnoreCase("TIFF")
if (!formatOme && (!rgb || server.nZSlices() * server.nTimepoints() > 1)) {
    println "Format TIFF classique impossible pour cette image (fluorescence ou plusieurs plans Z / T) : export en OME-TIFF."
    formatOme = true
}
def sortie = buildFilePath(dossier, base + (formatOme ? ".ome.tif" : ".tif"))
def sortieTxt = buildFilePath(dossier, base + ".txt")

def descriptionImage = rgb ? "RGB (fond clair)" : "fluorescence, ${nCanaux} canal(aux), ${typePixel}"
def descriptionPlans = "Z = ${server.nZSlices()}, T = ${server.nTimepoints()}" +
        (server.nZSlices() * server.nTimepoints() > 1 ? (ZONES_PAR_PLAN ? " (zones limitées à leur plan)" : " (zones appliquées à tous les plans)") : "")

println "Lame FROG (export multi-résolution guidé par annotations) - ${VERSION_SCRIPT}"
println "Lame : ${nom} - ${descriptionImage} - ${descriptionPlans}"
println "Zones High : ${formesHigh.size()} (DS ${fmtDs(DS_HIGH)}) | Medium : ${formesMedium.size()} (DS ${fmtDs(DS_MEDIUM)}) | Fond : DS ${fmtDs(DS_FOND)}, visible dès DS ${fmtDs(dsFondVisible)}"
if (!formesExcl.isEmpty())
    println "Zones EXCL : ${formesExcl.size()} (effacées à tous les niveaux)"
if (!rgb && CADRES_FLUO && maxType == null)
    println "Image en ${typePixel} : pas de cadre dessiné."

// ---------- Export ----------
def tuiles = new TuilesMultiRes(server, niveaux, exclusion, DS_FOND, DS_FOND_FLOU_MIN, EPAISSEUR_CADRE, CADRE_RECTANGLE,
                                ZONES_PAR_PLAN, valeursVides)
boolean enJpeg = rgb && COMPRESSION_RGB.equalsIgnoreCase("JPEG")
def typeOme = [UINT8: 'uint8', INT8: 'int8', UINT16: 'uint16', INT16: 'int16',
               UINT32: 'uint32', INT32: 'int32', FLOAT32: 'float', FLOAT64: 'double'][typePixel]
int octetsParValeur = [UINT8: 1, INT8: 1, UINT16: 2, INT16: 2, UINT32: 4, INT32: 4, FLOAT32: 4, FLOAT64: 8][typePixel] ?: 1
int formatValeur = typePixel.startsWith("FLOAT") ? 3 : (typePixel.startsWith("INT") ? 2 : 1)
if (typeOme == null) { println "Type de pixel non géré : ${typePixel}"; return }

def cal = server.getPixelCalibration()
double pw = cal.getPixelWidthMicrons(), ph = cal.getPixelHeightMicrons()
def canaux = server.getMetadata().getChannels()
String[] nomsCanaux = canaux.collect { it.getName() } as String[]
int[] couleursCanaux = canaux.collect { it.getColor() ?: 0xFFFFFF } as int[]
double grossissement = GROSSISSEMENT != null ? (GROSSISSEMENT as double) : server.getMetadata().getMagnification()
if (Double.isNaN(grossissement))
    println "Grossissement inconnu pour cette lame : renseigner GROSSISSEMENT pour que QuPath l'affiche."
def xmlOme = EcrivainOmeTiff.xmlOme("${VERSION_SCRIPT} (${DEPOT_SCRIPT})".toString(), nom, server.getWidth(), server.getHeight(), nCanaux,
        server.nZSlices(), server.nTimepoints(), rgb, typeOme, pw, ph, cal.getZSpacingMicrons(),
        grossissement, nomsCanaux, couleursCanaux)
// En TIFF classique : description en texte simple (un OME-XML ferait chercher des SubIFD)
def descriptionTiff = "${VERSION_SCRIPT} (${DEPOT_SCRIPT}) - lame FROG ${nom}" +
        (Double.isNaN(pw) ? "" : String.format(Locale.ROOT, " - MPP %.6f", pw)) +
        (Double.isNaN(grossissement) ? "" : " - grossissement ${fmtDs(grossissement)}x")

def ecrivain = new EcrivainOmeTiff()
ecrivain.pyramideSubIfd = formatOme
ecrivain.micronsParPixelX = pw
ecrivain.micronsParPixelY = ph
ecrivain.source = tuiles
ecrivain.largeur = server.getWidth()
ecrivain.hauteur = server.getHeight()
ecrivain.nZ = server.nZSlices()
ecrivain.nT = server.nTimepoints()
ecrivain.nCanaux = nCanaux
ecrivain.rgb = rgb
ecrivain.jpeg = enJpeg
ecrivain.qualiteJpeg = QUALITE_JPEG
ecrivain.octetsParValeur = octetsParValeur
ecrivain.formatValeur = formatValeur
ecrivain.tuile = TAILLE_TUILE
ecrivain.facteur = FACTEUR_NIVEAUX
ecrivain.nbThreads = NB_THREADS > 0 ? NB_THREADS : Runtime.getRuntime().availableProcessors()

// Ordinateur utilisé (pour le rapport)
int nbCoeurs = Runtime.getRuntime().availableProcessors()
def processeur = InfosPC.processeur()
long ramTotale = InfosPC.ramTotale()
long ramQuPath = Runtime.getRuntime().maxMemory()

println "Écriture de ${sortie} (${ecrivain.nbThreads} tâches en parallèle sur ${nbCoeurs} cœurs) ..."
long t0 = System.currentTimeMillis()
try {
    ecrivain.ecrire(sortie, formatOme ? xmlOme : descriptionTiff.toString())
} catch (Exception e) {
    def cause = e.getCause() ?: e
    println "Échec de l'écriture : ${cause}"
    cause.printStackTrace()
    Files.deleteIfExists(Paths.get(sortie))
    return
}
double duree = (System.currentTimeMillis() - t0) / 1000.0
println "${ecrivain.nbTuiles} tuiles, dont ${ecrivain.nbTuilesVides} vides (encodées une seule fois) et " +
        "${ecrivain.nbTuiles - ecrivain.nbTuilesVides} calculées, en ${String.format(Locale.FRANCE, '%.1f', duree)} s"

// ---------- Bilan des tailles ----------
def humain = { long o ->
    if (o < 0) return "inconnue"
    if (o >= 1024L * 1024 * 1024) return String.format(Locale.FRANCE, "%.2f Go", o / (1024.0 * 1024 * 1024))
    if (o >= 1024L * 1024)        return String.format(Locale.FRANCE, "%.1f Mo", o / (1024.0 * 1024))
    return String.format(Locale.FRANCE, "%.1f ko", o / 1024.0)
}
def pct = { long part, long total -> total > 0 ? String.format(Locale.FRANCE, "%.1f %%", 100.0 * part / total) : "-" }

// Taille du fichier original (pour .mrxs : fichier + dossier de données du même nom)
long tailleOriginale = 0
try {
    server.getURIs().each { uri ->
        if (uri.getScheme() != "file") return
        Path p = Paths.get(uri)
        if (Files.isRegularFile(p)) tailleOriginale += Files.size(p)
        if (p.getFileName().toString().toLowerCase().endsWith(".mrxs")) {
            Path d = p.resolveSibling(GeneralTools.stripExtension(p.getFileName().toString()))
            if (Files.isDirectory(d))
                Files.walk(d).withCloseable { s -> s.filter { Files.isRegularFile(it) }.each { tailleOriginale += Files.size(it) } }
        }
    }
} catch (Exception e) {
    tailleOriginale = -1
}
if (tailleOriginale == 0) tailleOriginale = -1
long tailleFinale = Files.size(Paths.get(sortie))

// Répartition des octets par type de tuile, lue dans le TIFF écrit
// (une tuile partagée par dédoublonnage n'est comptée qu'une fois)
def zoneHigh = new Area();   formesHigh.each   { zoneHigh.add(new Area(it)) }
def zoneMedium = new Area(); formesMedium.each { zoneMedium.add(new Area(it)) }
def zoneExcl = new Area();   formesExcl.each   { zoneExcl.add(new Area(it)) }
zoneHigh.subtract(zoneExcl); zoneMedium.subtract(zoneExcl)   // les parties effacées ne comptent plus
def octets = [HR: 0L, MR: 0L, Fond: 0L, Bas: 0L]
def nbTuiles = [HR: 0, MR: 0, Fond: 0, Bas: 0]
def dejaComptees = new HashSet<Long>()
long octetsSansPartage = 0
ecrivain.niveaux.each { nv ->
    double ds = nv.ds
    double cote = TAILLE_TUILE * ds
    for (int i = 0; i < nv.tailles.length; i++) {
        long o = nv.tailles[i]
        octetsSansPartage += o
        if (!dejaComptees.add(nv.offsets[i])) o = 0
        String cle
        if (ds >= DS_FOND * 0.99) {
            cle = "Bas"     // niveaux où toute la lame est à la même résolution
        } else {
            long c = i % nv.colonnes, r = i.intdiv(nv.colonnes)
            def rect = new Rectangle2D.Double(c * cote, r * cote, cote, cote)
            cle = zoneHigh.intersects(rect) ? "HR" : (zoneMedium.intersects(rect) ? "MR" : "Fond")
        }
        octets[cle] += o
        nbTuiles[cle] += 1
    }
}
long totalTuiles = octets.values().sum() as long

// Surfaces annotées (si la calibration est connue)
def surface = { liste ->
    if (Double.isNaN(pw) || Double.isNaN(ph)) return "calibration inconnue"
    double mm2 = liste.collect { it.getROI().getScaledArea(pw, ph) }.sum(0.0) / 1e6
    return String.format(Locale.FRANCE, "%.2f mm²", mm2)
}

def ligneDedup = "  Dédoublonnage        : ${ecrivain.nbTuiles} tuiles dont ${ecrivain.nbStockees} stockées, ${humain(octetsSansPartage)} -> ${humain(tailleFinale)}" +
        "\n  Tuiles vides         : ${ecrivain.nbTuilesVides} (encodées une seule fois, non calculées)"
def descriptionCompression = enJpeg ? "JPEG qualité ${QUALITE_JPEG}" : "ZLIB (sans perte)"

def rapport = """\
Export multi-résolution - ${nom}
Date                 : ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))}
Script               : ${VERSION_SCRIPT} (${DEPOT_SCRIPT}, licence GPL-3.0)
Fichier source       : ${server.getURIs().join(', ')}
Fichier de sortie    : ${sortie}
Durée de l'export    : ${String.format(Locale.FRANCE, "%.1f", duree)} s

Ordinateur
  Processeur           : ${processeur}
  Cœurs                : ${ecrivain.nbThreads} utilisé(s) sur ${nbCoeurs} (processeurs logiques)
  RAM                  : ${humain(ramTotale)} (dont ${humain(ramQuPath)} au maximum pour QuPath)
  Système              : ${System.getProperty("os.name")} ${System.getProperty("os.version")} (${System.getProperty("os.arch")}), Java ${System.getProperty("java.version")}

Image
  Type                 : ${descriptionImage}
  Plans                : ${descriptionPlans}
  Taille de pixel      : ${Double.isNaN(pw) ? "inconnue" : String.format(Locale.FRANCE, "%.4f x %.4f µm", pw, ph)}
  Grossissement        : ${Double.isNaN(grossissement) ? "inconnu" : fmtDs(grossissement) + "x"}

Paramètres
  DS High resolution   : ${fmtDs(DS_HIGH)}  (${formesHigh.size()} zone(s), ${surface(annotHigh)})
  DS Medium resolution : ${fmtDs(DS_MEDIUM)}  (${formesMedium.size()} zone(s), ${surface(annotMedium)})
  Zones EXCL           : ${formesExcl.size()} zone(s), ${surface(annotExcl)} (effacées à tous les niveaux)
  DS fond              : ${fmtDs(DS_FOND)}  (tissu visible aux niveaux de DS >= ${fmtDs(dsFondVisible)}, vide en dessous)
  Format               : ${formatOme ? "OME-TIFF pyramidal (niveaux en SubIFD)" : "TIFF pyramidal classique (compatible Cytomine)"}
  Compression          : ${descriptionCompression}, tuiles ${TAILLE_TUILE} px, facteur entre niveaux ${fmtDs(FACTEUR_NIVEAUX)}

Tailles
  Fichier original     : ${humain(tailleOriginale)}
  Fichier final        : ${humain(tailleFinale)}${tailleOriginale > 0 ? '  (' + pct(tailleFinale, tailleOriginale) + ' de l\'original)' : ''}
${ligneDedup}

Répartition des tuiles du fichier final
  Tuiles HR            : ${humain(octets.HR)}  (${pct(octets.HR, totalTuiles)}, ${nbTuiles.HR} tuiles)
  Tuiles MR            : ${humain(octets.MR)}  (${pct(octets.MR, totalTuiles)}, ${nbTuiles.MR} tuiles)
  Tuiles fond          : ${humain(octets.Fond)}  (${pct(octets.Fond, totalTuiles)}, ${nbTuiles.Fond} tuiles)
  Niveaux basse résol. : ${humain(octets.Bas)}  (${pct(octets.Bas, totalTuiles)}, ${nbTuiles.Bas} tuiles)
  Métadonnées et divers: ${humain(tailleFinale - totalTuiles)}

Notes : une tuile est comptée HR si elle touche une zone High, MR si elle touche
une zone Medium (et aucune zone High), aux niveaux plus fins que le DS du fond.
Les niveaux au DS du fond ou plus grossiers sont comptés à part ("basse résol.").
Une tuile stockée une seule fois et partagée n'est comptée qu'une fois en octets.
La durée de l'export couvre l'écriture complète (lecture de la lame, composition, encodage).
Avec plusieurs canaux ou plans, chaque canal et chaque plan a ses propres tuiles.
"""

println "-------------------------------------------------"
println rapport
new File(sortieTxt).write(rapport, "UTF-8")
println "Rapport enregistré : ${sortieTxt}"

// ---------- Récapitulatif CSV de tous les rapports du dossier ----------
// Une ligne par rapport .txt (anciens compris), une colonne par rubrique "Libellé : valeur".
// Séparateur ";" et encodage UTF-8 avec BOM, pour une ouverture directe dans Excel.
def fichierCsv = buildFilePath(dossier, "recapitulatif_exports.csv")
def colonnes = new LinkedHashSet<String>(["Rapport", "Lame"])
def lignesCsv = []
new File(dossier).listFiles().findAll { it.isFile() && it.getName().toLowerCase().endsWith(".txt") }
        .sort { it.getName() }.each { f ->
    def lignes = f.readLines("UTF-8")
    if (lignes.isEmpty() || !lignes[0].startsWith("Export multi-résolution - ")) return   // pas un rapport
    def valeurs = [Rapport: f.getName(), Lame: lignes[0].substring("Export multi-résolution - ".length()).trim()]
    lignes.drop(1).each { ligne ->
        int i = ligne.indexOf(':')
        if (i <= 0) return
        String cle = ligne.substring(0, i).trim()
        if (cle.isEmpty() || cle.startsWith("Notes")) return
        valeurs[cle] = ligne.substring(i + 1).trim()
    }
    colonnes.addAll(valeurs.keySet())
    lignesCsv << valeurs
}
def champ = { v ->
    String t = v == null ? "" : v.toString()
    return (t.contains(";") || t.contains('"')) ? '"' + t.replace('"', '""') + '"' : t
}
def csv = new StringBuilder("\uFEFF")
csv.append(colonnes.collect { champ(it) }.join(";")).append("\r\n")
lignesCsv.each { v -> csv.append(colonnes.collect { champ(v[it]) }.join(";")).append("\r\n") }
try {
    new File(fichierCsv).write(csv.toString(), "UTF-8")
    println "Récapitulatif CSV (${lignesCsv.size()} rapport(s)) : ${fichierCsv}"
} catch (Exception e) {
    println "Récapitulatif CSV non écrit (fichier ouvert dans Excel ?) : ${e.getMessage()}"
}


// ======================= CLASSES =======================

/** Un type de zone : ses formes (avec leur plan Z / T), son downsample et la valeur de son cadre. */
class Niveau {
    final String nom
    final List<Shape> formes
    final List<Rectangle2D> boites
    final List<Integer> z
    final List<Integer> t
    final double ds
    final double[] valeursCadre   // une valeur par canal, null = pas de cadre

    Niveau(String nom, List rois, double ds, double[] valeursCadre) {
        this.nom = nom
        this.formes = rois.collect { it.getShape() }
        this.boites = formes.collect { it.getBounds2D() }
        this.z = rois.collect { it.getZ() }
        this.t = rois.collect { it.getT() }
        this.ds = ds
        this.valeursCadre = valeursCadre
    }
}

/**
 * Source des tuiles : pour une région à un downsample donné (et un plan Z / T), compose
 * le fond, les zones Medium et High à leur résolution respective, dessine les cadres,
 * puis efface les zones EXCL.
 * Travaille directement sur les valeurs des pixels : RGB comme fluorescence (tout type, tout nombre de canaux).
 */
class TuilesMultiRes implements SourceTuiles {

    private final def source                 // ImageServer de la lame
    private final List<Niveau> niveaux
    private final Niveau exclusion           // zones EXCL (null si aucune)
    private final Map<String, Area> unionsExclusion = new ConcurrentHashMap<String, Area>()
    private final double dsFond
    private final double dsFlouMin
    private final int epaisseur
    private final boolean rectangle
    private final boolean parPlan
    private final boolean rgb
    private final double[] valeursVides
    private volatile BufferedImage modele    // image de référence : type de pixels et canaux (lue une fois)

    TuilesMultiRes(def source, List<Niveau> niveaux, Niveau exclusion, double dsFond, double dsFlouMin, int epaisseur,
                   boolean rectangle, boolean parPlan, double[] valeursVides) {
        this.source = source
        this.niveaux = niveaux
        this.exclusion = exclusion
        this.dsFond = dsFond
        this.dsFlouMin = dsFlouMin
        this.epaisseur = epaisseur
        this.rectangle = rectangle
        this.parPlan = parPlan
        this.rgb = source.isRGB()
        this.valeursVides = valeursVides
    }

    /** Vide = entièrement effacée par des zones EXCL, ou ni fond visible, ni zone ni cadre touchant la région. */
    boolean estVide(double ds, int x, int y, int w, int h, int z, int t) {
        if (effacee(new Rectangle2D.Double(x, y, w, h), z, t)) return true
        if (ds >= Math.min(dsFond, dsFlouMin) * 0.99) return false
        double m = epaisseur * ds
        def elargi = new Rectangle2D.Double(x - m, y - m, w + 2 * m, h + 2 * m)
        for (Niveau n : niveaux)
            for (int i = 0; i < n.boites.size(); i++)
                if (dansPlan(n, i, z, t) && n.boites[i].intersects(elargi)) return false
        return true
    }

    BufferedImage vide(int w, int h) {
        return Compositeur.creer(modeleImage(), w, h, valeursVides)
    }

    BufferedImage lire(double d, int x, int y, int rw, int rh, int z, int t) {
        int w = (int) Math.max(1, Math.round(rw / d))
        int h = (int) Math.max(1, Math.round(rh / d))
        def rect = new Rectangle2D.Double(x, y, rw, rh)

        // Transformation coordonnées pleine résolution -> pixels de la tuile
        def tr = new AffineTransform()
        tr.scale(1.0 / d, 1.0 / d)
        tr.translate(-x, -y)

        // Lecture de la région à une résolution donnée (jamais plus fine que la tuile demandée),
        // agrandie à la taille de la tuile
        Map<Double, BufferedImage> cache = [:]
        def lireA = { double ds ->
            double eff = Math.max(d, ds)
            if (!cache.containsKey(eff)) {
                def r = RegionRequest.createInstance(source.getPath(), eff, x, y, rw, rh, z, t)
                def img = normaliser(source.readRegion(r))
                cache[eff] = img == null ? null : Compositeur.redimensionner(img, w, h)
            }
            return cache[eff]
        }

        def out = Compositeur.creer(modeleImage(), w, h, valeursVides)
        WritableRaster raster = out.getRaster()

        // 1) Fond : tissu (réel ou flou) aux faibles grossissements, vide aux forts grossissements
        if (d >= Math.min(dsFond, dsFlouMin) * 0.99) {
            def img = lireA(dsFond)
            if (img != null) raster.setRect(img.getRaster())
        }

        // 2) Zones Medium puis High, chacune à sa résolution
        for (Niveau n : niveaux) {
            def zone = zoneDans(n, z, t, rect, 0, tr)
            if (zone == null) continue
            def img = lireA(n.ds)
            if (img == null) continue
            Compositeur.copier(raster, img.getRaster(), masque(w, h, zone, 0))
        }

        // 3) Cadres, dessinés à l'extérieur des zones pour ne masquer aucun pixel utile
        double marge = epaisseur * d
        for (Niveau n : niveaux) {
            if (n.valeursCadre == null || epaisseur <= 0) continue
            def zone = zoneDans(n, z, t, rect, marge, tr)
            if (zone == null) continue
            Compositeur.peindre(raster, masque(w, h, zone, 2 * epaisseur), n.valeursCadre)
        }

        // 4) Zones EXCL : effacées (valeur vide), cadres compris, en suivant leur contour exact
        if (exclusion != null) {
            def zone = zoneDans(exclusion, z, t, rect, 0, tr, true)
            if (zone != null) Compositeur.peindre(raster, masque(w, h, zone, 0), valeursVides)
        }
        return out
    }

    /** Vrai si la région est entièrement couverte par des zones EXCL de ce plan. */
    boolean effacee(Rectangle2D rect, int z, int t) {
        if (exclusion == null) return false
        boolean touche = false
        for (int i = 0; i < exclusion.boites.size() && !touche; i++)
            touche = dansPlan(exclusion, i, z, t) && exclusion.boites[i].intersects(rect)
        return touche && unionExclusion(z, t).contains(rect)
    }

    /** Réunion des zones EXCL d'un plan (calculée une fois par plan). */
    Area unionExclusion(int z, int t) {
        String cle = parPlan ? z + ":" + t : "tous"
        Area a = unionsExclusion.get(cle)
        if (a == null) {
            a = new Area()
            for (int i = 0; i < exclusion.formes.size(); i++)
                if (dansPlan(exclusion, i, z, t)) a.add(new Area(exclusion.formes[i]))
            unionsExclusion.put(cle, a)
        }
        return a
    }

    boolean dansPlan(Niveau n, int i, int z, int t) {
        return !parPlan || (n.z[i] == z && n.t[i] == t)
    }

    /** Image de référence (type de pixels, nombre de canaux), lue une seule fois. */
    BufferedImage modeleImage() {
        if (modele == null) {
            if (rgb) {
                modele = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB)
            } else {
                double dsMax = source.getDownsampleForResolution(source.nResolutions() - 1)
                int cote = (int) Math.min(Math.min(source.getWidth(), source.getHeight()), Math.ceil(4 * dsMax))
                modele = source.readRegion(RegionRequest.createInstance(source.getPath(), dsMax, 0, 0, cote, cote, 0, 0))
            }
        }
        return modele
    }

    /** En RGB, ramène toute image lue au type TYPE_INT_RGB (certains lecteurs renvoient de l'ARGB). */
    BufferedImage normaliser(BufferedImage img) {
        if (img == null || !rgb || img.getType() == BufferedImage.TYPE_INT_RGB) return img
        def copie = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB)
        def g = copie.createGraphics()
        g.setColor(Color.WHITE)
        g.fillRect(0, 0, img.getWidth(), img.getHeight())
        g.drawImage(img, 0, 0, null)
        g.dispose()
        return copie
    }

    /** Masque binaire de la tuile (1 octet par pixel) : la zone, ou son cadre extérieur si epaisseurTrait > 0. */
    static byte[] masque(int w, int h, Area zone, double epaisseurTrait) {
        def m = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY)
        def g = m.createGraphics()
        g.setColor(Color.WHITE)
        if (epaisseurTrait <= 0) {
            g.fill(zone)
        } else {
            def exterieur = new Area(new Rectangle(0, 0, w, h))
            exterieur.subtract(zone)
            g.setClip(exterieur)
            g.setStroke(new BasicStroke((float) epaisseurTrait, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER))
            g.draw(zone)
        }
        g.dispose()
        return ((DataBufferByte) m.getRaster().getDataBuffer()).getData()
    }

    /**
     * Réunion des formes d'un niveau touchant la région, en coordonnées de la tuile (null si aucune).
     * contourExact : ignore CADRE_RECTANGLE (utilisé pour les zones EXCL).
     */
    Area zoneDans(Niveau n, int z, int t, Rectangle2D rect, double marge, AffineTransform tr,
                  boolean contourExact = false) {
        def elargi = new Rectangle2D.Double(rect.x - marge, rect.y - marge,
                rect.width + 2 * marge, rect.height + 2 * marge)
        Area zone = null
        for (int i = 0; i < n.formes.size(); i++) {
            if (!dansPlan(n, i, z, t) || !n.boites[i].intersects(elargi)) continue
            Shape s = (rectangle && !contourExact) ? n.boites[i] : n.formes[i]
            if (zone == null) zone = new Area()
            zone.add(new Area(tr.createTransformedShape(s)))
        }
        return zone
    }
}

/** Informations sur l'ordinateur : nom du processeur et RAM physique (Windows, macOS, Linux). */
@CompileStatic
class InfosPC {

    static String processeur() {
        String os = System.getProperty("os.name", "").toLowerCase()
        try {
            if (os.contains("win")) {
                String s = commande(["reg", "query", "HKLM\\HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0",
                                     "/v", "ProcessorNameString"])
                for (String l : s.readLines()) {
                    int i = l.indexOf("REG_SZ")
                    if (i >= 0) return l.substring(i + 6).trim()
                }
            } else if (os.contains("mac")) {
                String s = commande(["sysctl", "-n", "machdep.cpu.brand_string"]).trim()
                if (!s.isEmpty()) return s
            } else {
                File f = new File("/proc/cpuinfo")
                if (f.exists())
                    for (String l : f.readLines())
                        if (l.startsWith("model name")) return l.substring(l.indexOf(":") + 1).trim()
            }
        } catch (Exception ignored) {
        }
        String id = System.getenv("PROCESSOR_IDENTIFIER")
        return id != null ? id : "inconnu (" + System.getProperty("os.arch") + ")"
    }

    /**
     * RAM physique totale en octets (-1 si inconnue).
     * Aucune référence directe aux classes com.sun.* : certaines installations de QuPath
     * n'embarquent pas le module Java correspondant, et le script ne compilerait plus.
     */
    static long ramTotale() {
        // 1) Par Java, si le module jdk.management est présent (recherché à l'exécution)
        try {
            Class<?> fabrique = Class.forName("java.lang.management.ManagementFactory")
            Object bean = fabrique.getMethod("getOperatingSystemMXBean").invoke(null)
            Class<?> iface = Class.forName("com.sun.management.OperatingSystemMXBean")
            if (iface.isInstance(bean)) {
                for (String nom : ["getTotalMemorySize", "getTotalPhysicalMemorySize"]) {
                    try {
                        Object r = iface.getMethod(nom).invoke(bean)
                        if (r instanceof Number && ((Number) r).longValue() > 0) return ((Number) r).longValue()
                    } catch (NoSuchMethodException ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        // 2) Sinon, par le système d'exploitation
        String os = System.getProperty("os.name", "").toLowerCase()
        long v = -1
        if (os.contains("win")) {
            v = premierNombre(commande(["powershell", "-NoProfile", "-NonInteractive", "-Command",
                                        "(Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory"]))
            if (v <= 0) v = premierNombre(commande(["wmic", "computersystem", "get", "TotalPhysicalMemory"]))
        } else if (os.contains("mac")) {
            v = premierNombre(commande(["sysctl", "-n", "hw.memsize"]))
        } else {
            try {
                File f = new File("/proc/meminfo")
                if (f.exists())
                    for (String l : f.readLines())
                        if (l.startsWith("MemTotal:")) { v = premierNombre(l) * 1024L; break }   // valeur en ko
            } catch (Throwable ignored) {
            }
        }
        return v > 0 ? v : -1L
    }

    /** Premier nombre entier trouvé dans un texte (-1 si aucun). */
    static long premierNombre(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(s == null ? "" : s)
        return m.find() ? Long.parseLong(m.group()) : -1L
    }

    /** Sortie d'une commande système ("" si elle n'existe pas ou échoue ; 10 s au plus). */
    private static String commande(List<String> cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start()
            p.getOutputStream().close()
            String s = p.getInputStream().getText("UTF-8")
            p.waitFor(10, TimeUnit.SECONDS)
            return s
        } catch (Throwable ignored) {
            return ""
        }
    }
}

/*
 * Écriture de l'OME-TIFF pyramidal.
 * Les classes ci-dessous sont écrites dans une syntaxe valable à la fois en Groovy
 * et en Java (points-virgules, types explicites), ce qui permet de les tester hors QuPath.
 */

/** Ce dont l'écrivain a besoin : savoir si une région est vide, la lire, et une tuile vide. */
interface SourceTuiles {
    /** Vrai si la région (coordonnées pleine résolution) ne contient que des pixels vides à ce downsample. */
    boolean estVide(double ds, int x, int y, int w, int h, int z, int t);
    /** Région composée à ce downsample (taille environ w/ds x h/ds). */
    BufferedImage lire(double ds, int x, int y, int w, int h, int z, int t) throws Exception;
    /** Image vide (blanche en fond clair, noire en fluorescence) de taille w x h. */
    BufferedImage vide(int w, int h);
}

/** Un niveau d'un plan écrit : dimensions, downsample, et pour chaque tuile sa position et sa taille en octets. */
class NiveauEcrit {
    int plan;
    int niveau;
    double ds;
    int largeur;
    int hauteur;
    int colonnes;
    int lignes;
    long[] offsets;
    long[] tailles;
}

/**
 * Écrit un TIFF pyramidal (BigTIFF), niveaux réduits en SubIFD (OME-TIFF) ou chaînés
 * comme IFD principaux (TIFF pyramidal classique, un seul plan) :
 *  - une tuile vide n'est encodée qu'une fois et partagée par toutes les tuiles vides ;
 *  - les tuiles non vides sont lues et encodées en parallèle ;
 *  - deux tuiles encodées identiques ne sont stockées qu'une fois.
 * RGB : un plan par (Z, T), canaux entrelacés, JPEG ou ZLIB.
 * Autres images : un plan par (C, Z, T), ZLIB (sans perte).
 */
@CompileStatic
class EcrivainOmeTiff {
    SourceTuiles source;
    int largeur;
    int hauteur;
    int nZ;
    int nT;
    int nCanaux;
    boolean rgb;
    boolean jpeg;
    float qualiteJpeg;
    int octetsParValeur;   // 1, 2, 4 ou 8
    int formatValeur;      // 1 = entier non signé, 2 = entier signé, 3 = flottant
    int tuile;
    double facteur;
    int nbThreads;
    boolean pyramideSubIfd = true;           // false : niveaux chaînés (TIFF classique, un seul plan)
    double micronsParPixelX = Double.NaN;    // pour XResolution / YResolution (NaN = non écrites)
    double micronsParPixelY = Double.NaN;

    /** Sous-échantillonnage de la chrominance des tuiles JPEG {horizontal, vertical}, lu dans le flux. */
    int[] sousEchantillonnage = new int[2];

    List<NiveauEcrit> niveaux = new ArrayList<NiveauEcrit>();
    long nbTuiles;
    long nbTuilesVides;
    long nbStockees;

    private FileChannel canal;
    private long position;
    private final Object verrou = new Object();
    private final Map<String, long[]> dejaStockees = new HashMap<String, long[]>();

    int nbPlans() { return rgb ? nZ * nT : nCanaux * nZ * nT; }
    int valeursParPixel() { return rgb ? 3 : 1; }
    /** Index du plan (ordre XYCZT d'OME). */
    int plan(int c, int z, int t) { return rgb ? z + nZ * t : c + nCanaux * (z + nZ * t); }

    /** Downsamples des niveaux : 1, facteur, facteur²... jusqu'à ce que l'image tienne dans une tuile. */
    List<Double> downsamples() {
        List<Double> res = new ArrayList<Double>();
        double ds = 1;
        while (true) {
            res.add(Double.valueOf(ds));
            if (Math.max(dimension(largeur, ds), dimension(hauteur, ds)) <= tuile || res.size() >= 20) break;
            ds *= facteur;
        }
        return res;
    }

    static int dimension(int pleine, double ds) { return (int) Math.max(1, Math.round(pleine / ds)); }

    void ecrire(String chemin, String xmlOme) throws Exception {
        List<Double> dss = downsamples();
        int nPlans = nbPlans();
        int nCanauxEcrits = rgb ? 1 : nCanaux;
        if (!pyramideSubIfd && nPlans > 1)
            throw new IllegalArgumentException("Pyramide chaînée impossible avec plusieurs plans : utiliser le format OME");
        NiveauEcrit[][] tab = new NiveauEcrit[nPlans][dss.size()];
        for (int p = 0; p < nPlans; p++) {
            for (int l = 0; l < dss.size(); l++) {
                NiveauEcrit n = new NiveauEcrit();
                n.plan = p;
                n.niveau = l;
                n.ds = dss.get(l).doubleValue();
                n.largeur = dimension(largeur, n.ds);
                n.hauteur = dimension(hauteur, n.ds);
                n.colonnes = Math.floorDiv(n.largeur + tuile - 1, tuile);
                n.lignes = Math.floorDiv(n.hauteur + tuile - 1, tuile);
                n.offsets = new long[n.colonnes * n.lignes];
                n.tailles = new long[n.colonnes * n.lignes];
                tab[p][l] = n;
                niveaux.add(n);
            }
        }

        RandomAccessFile raf = new RandomAccessFile(chemin, "rw");
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, nbThreads));
        try {
            raf.setLength(0);
            canal = raf.getChannel();
            position = 16;

            // Tuile vide : encodée une seule fois (par canal en fluorescence)
            BufferedImage imgVide = source.vide(tuile, tuile);
            long[][] vides = new long[nCanauxEcrits][];
            for (int c = 0; c < nCanauxEcrits; c++) {
                byte[] encodee = encoder(imgVide, c, tuile, tuile);
                // Toutes les tuiles sortent du même encodeur : on lit son sous-échantillonnage une fois
                if (jpeg && c == 0) sousEchantillonnage = sousEchantillonnageJpeg(encodee);
                vides[c] = stocker(encodee);
            }

            List<Future<Object>> taches = new ArrayList<Future<Object>>();
            for (int t = 0; t < nT; t++) {
                for (int z = 0; z < nZ; z++) {
                    for (int l = 0; l < dss.size(); l++) {
                        NiveauEcrit ref = tab[plan(0, z, t)][l];
                        double ds = ref.ds;
                        for (int ty = 0; ty < ref.lignes; ty++) {
                            for (int tx = 0; tx < ref.colonnes; tx++) {
                                int x0 = (int) Math.round(tx * tuile * ds);
                                int y0 = (int) Math.round(ty * tuile * ds);
                                int x1 = (int) Math.min(largeur, Math.round((tx + 1) * tuile * ds));
                                int y1 = (int) Math.min(hauteur, Math.round((ty + 1) * tuile * ds));
                                int index = ty * ref.colonnes + tx;
                                nbTuiles += nCanauxEcrits;
                                if (x1 <= x0 || y1 <= y0 || source.estVide(ds, x0, y0, x1 - x0, y1 - y0, z, t)) {
                                    for (int c = 0; c < nCanauxEcrits; c++) {
                                        NiveauEcrit n = tab[plan(c, z, t)][l];
                                        n.offsets[index] = vides[c][0];
                                        n.tailles[index] = vides[c][1];
                                    }
                                    nbTuilesVides += nCanauxEcrits;
                                } else {
                                    NiveauEcrit[] cibles = new NiveauEcrit[nCanauxEcrits];
                                    for (int c = 0; c < nCanauxEcrits; c++) cibles[c] = tab[plan(c, z, t)][l];
                                    taches.add(pool.submit(new TacheTuile(this, cibles, index, tx, ty,
                                            ds, x0, y0, x1 - x0, y1 - y0, z, t)));
                                }
                            }
                        }
                    }
                }
            }
            for (Future<Object> f : taches) f.get();
            ecrireIfds(xmlOme, tab, dss.size());
        } finally {
            pool.shutdownNow();
            raf.close();
        }
    }

    /** Lit, encode et stocke une tuile non vide (appelée en parallèle). */
    void traiter(NiveauEcrit[] cibles, int index, int tx, int ty, double ds,
                 int x, int y, int w, int h, int z, int t) throws Exception {
        BufferedImage img = source.lire(ds, x, y, w, h, z, t);
        int pw = Math.min(tuile, cibles[0].largeur - tx * tuile);
        int ph = Math.min(tuile, cibles[0].hauteur - ty * tuile);
        for (int c = 0; c < cibles.length; c++) {
            long[] r = stocker(encoder(img, c, pw, ph));
            cibles[c].offsets[index] = r[0];
            cibles[c].tailles[index] = r[1];
        }
    }

    /** Encode la partie utile (pw x ph) d'une image en tuile complète tuile x tuile. */
    byte[] encoder(BufferedImage img, int c, int pw, int ph) throws Exception {
        int cw = Math.min(pw, img.getWidth());
        int chh = Math.min(ph, img.getHeight());
        if (rgb) {
            int[] pixels = new int[tuile * tuile];
            Arrays.fill(pixels, 0xFFFFFF);
            int[] ligne = img.getRGB(0, 0, cw, chh, null, 0, cw);
            for (int yy = 0; yy < chh; yy++) System.arraycopy(ligne, yy * cw, pixels, yy * tuile, cw);
            if (jpeg) {
                BufferedImage t = new BufferedImage(tuile, tuile, BufferedImage.TYPE_INT_RGB);
                t.setRGB(0, 0, tuile, tuile, pixels, 0, tuile);
                return encoderJpeg(t);
            }
            byte[] b = new byte[tuile * tuile * 3];
            for (int i = 0; i < pixels.length; i++) {
                b[3 * i] = (byte) (pixels[i] >> 16);
                b[3 * i + 1] = (byte) (pixels[i] >> 8);
                b[3 * i + 2] = (byte) pixels[i];
            }
            return deflate(b);
        }
        Raster r = img.getRaster();
        ByteBuffer b = ByteBuffer.allocate(tuile * tuile * octetsParValeur).order(ByteOrder.LITTLE_ENDIAN);
        if (formatValeur == 3) {
            double[] v = r.getSamples(0, 0, cw, chh, c, new double[cw * chh]);
            for (int yy = 0; yy < chh; yy++) {
                b.position(yy * tuile * octetsParValeur);
                for (int xx = 0; xx < cw; xx++) {
                    if (octetsParValeur == 8) b.putDouble(v[yy * cw + xx]);
                    else b.putFloat((float) v[yy * cw + xx]);
                }
            }
        } else {
            int[] v = r.getSamples(0, 0, cw, chh, c, new int[cw * chh]);
            for (int yy = 0; yy < chh; yy++) {
                b.position(yy * tuile * octetsParValeur);
                for (int xx = 0; xx < cw; xx++) {
                    int s = v[yy * cw + xx];
                    if (octetsParValeur == 1) b.put((byte) s);
                    else if (octetsParValeur == 2) b.putShort((short) s);
                    else b.putInt(s);
                }
            }
        }
        return deflate(b.array());
    }

    byte[] encoderJpeg(BufferedImage img) throws IOException {
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            ImageOutputStream ios = new MemoryCacheImageOutputStream(sortie);
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(qualiteJpeg);
            w.setOutput(ios);
            w.write(null, new IIOImage(img, null, null), p);
            ios.close();
            return sortie.toByteArray();
        } finally {
            w.dispose();
        }
    }

    /**
     * Sous-échantillonnage de la chrominance d'un flux JPEG YCbCr {horizontal, vertical},
     * lu dans son en-tête SOF (ex. {2, 2} pour le 4:2:0 de l'encodeur Java par défaut).
     */
    static int[] sousEchantillonnageJpeg(byte[] j) {
        int i = 2;                                    // après SOI (FF D8)
        while (i + 3 < j.length) {
            if ((j[i] & 0xFF) != 0xFF) { i++; continue; }
            int m = j[i + 1] & 0xFF;
            if (m == 0xFF) { i++; continue; }         // octet de bourrage
            if (m == 0x01 || (m >= 0xD0 && m <= 0xD9)) { i += 2; continue; }   // marqueurs sans longueur
            int longueur = ((j[i + 2] & 0xFF) << 8) | (j[i + 3] & 0xFF);
            if (m >= 0xC0 && m <= 0xC2 && i + 9 < j.length) {
                int nComp = j[i + 9] & 0xFF;
                if (nComp == 3 && i + 16 < j.length) {
                    int hvY = j[i + 11] & 0xFF;       // composante 1 (Y)
                    int hvC = j[i + 14] & 0xFF;       // composante 2 (Cb)
                    int[] r = new int[2];
                    // Math.floorDiv : en Groovy, "/" entre entiers donne un décimal
                    r[0] = Math.max(1, Math.floorDiv(hvY >> 4, Math.max(1, hvC >> 4)));
                    r[1] = Math.max(1, Math.floorDiv(hvY & 15, Math.max(1, hvC & 15)));
                    return r;
                }
                break;
            }
            if (m == 0xDA) break;                     // début des données : plus d'en-tête
            i += 2 + longueur;
        }
        throw new IllegalStateException("En-tête JPEG YCbCr introuvable dans la tuile encodée");
    }

    static byte[] deflate(byte[] donnees) {
        Deflater d = new Deflater(Deflater.DEFAULT_COMPRESSION);
        d.setInput(donnees);
        d.finish();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream(Math.max(64, donnees.length >> 2));
        byte[] tampon = new byte[65536];
        while (!d.finished()) {
            int n = d.deflate(tampon);
            sortie.write(tampon, 0, n);
        }
        d.end();
        return sortie.toByteArray();
    }

    /** Stocke des octets dans le fichier, une seule fois par contenu identique. Retourne {position, taille}. */
    long[] stocker(byte[] donnees) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        String cle = Base64.getEncoder().encodeToString(md.digest(donnees)) + ":" + donnees.length;
        long[] res;
        synchronized (verrou) {
            long[] existant = dejaStockees.get(cle);
            if (existant != null) return existant;
            res = new long[2];
            res[0] = position;
            res[1] = donnees.length;
            position += donnees.length;
            dejaStockees.put(cle, res);
            nbStockees++;
        }
        ByteBuffer b = ByteBuffer.wrap(donnees);
        while (b.hasRemaining()) canal.write(b, res[0] + b.position());
        return res;
    }

    // ---------- IFD ----------

    /** Taille en octets d'un élément de v[] pour ce type (RATIONAL = 2 éléments de 4 octets). */
    static int taille(int type) {
        if (type == 3) return 2;
        if (type == 4 || type == 5) return 4;
        if (type == 16 || type == 18) return 8;
        return 1;
    }

    static byte[] valeurs(int type, long[] v) {
        ByteBuffer b = ByteBuffer.allocate(v.length * taille(type)).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < v.length; i++) {
            if (type == 3) b.putShort((short) v[i]);
            else if (type == 4 || type == 5) b.putInt((int) v[i]);
            else b.putLong(v[i]);
        }
        return b.array();
    }

    /** Pixels par centimètre (pour XResolution / YResolution) en rationnel {numérateur, dénominateur}. */
    static long[] parCentimetre(double micronsParPixel, double ds) {
        long[] r = new long[2];
        r[0] = Math.round(10000d / (micronsParPixel * ds) * 1000d);   // "d" : en Groovy, 10000.0 serait un BigDecimal
        r[1] = 1000;
        return r;
    }

    static long[] un(long v) { long[] r = new long[1]; r[0] = v; return r; }

    static long[] tableau(long... v) { return v; }

    static long[] repete(long v, int n) { long[] r = new long[n]; Arrays.fill(r, v); return r; }

    /**
     * Écrit les IFD, puis l'en-tête : un IFD principal par plan et ses niveaux réduits en SubIFD
     * (OME-TIFF), ou tous les niveaux chaînés comme IFD principaux (TIFF pyramidal classique).
     */
    void ecrireIfds(String xmlOme, NiveauEcrit[][] tab, int nNiveaux) throws IOException {
        int spp = valeursParPixel();
        boolean resolution = !Double.isNaN(micronsParPixelX) && micronsParPixelX > 0 &&
                !Double.isNaN(micronsParPixelY) && micronsParPixelY > 0;
        List<List<Object[]>> ifds = new ArrayList<List<Object[]>>();   // entrées {tag, type, count, octets}
        for (int p = 0; p < tab.length; p++) {
            for (int l = 0; l < nNiveaux; l++) {
                NiveauEcrit n = tab[p][l];
                List<Object[]> e = new ArrayList<Object[]>();
                ajouter(e, 254, 4, un(l == 0 ? 0 : 1));
                ajouter(e, 256, 4, un(n.largeur));
                ajouter(e, 257, 4, un(n.hauteur));
                ajouter(e, 258, 3, repete(8L * octetsParValeur, spp));
                ajouter(e, 259, 3, un(jpeg ? 7 : 8));
                // JPEG : les flux de l'encodeur Java sont en YCbCr, il faut le déclarer (6) ;
                // les déclarer RGB (2) fait échouer libtiff, donc Cytomine, OpenSlide...
                ajouter(e, 262, 3, un(rgb ? (jpeg ? 6 : 2) : 1));
                if (p == 0 && l == 0) {
                    byte[] texte = (xmlOme + "\u0000").getBytes("UTF-8");
                    Object[] d = new Object[4];
                    d[0] = Integer.valueOf(270); d[1] = Integer.valueOf(2);
                    d[2] = Long.valueOf(texte.length); d[3] = texte;
                    e.add(d);
                }
                ajouter(e, 277, 3, un(spp));
                if (resolution) {
                    ajouter(e, 282, 5, parCentimetre(micronsParPixelX, n.ds));
                    ajouter(e, 283, 5, parCentimetre(micronsParPixelY, n.ds));
                }
                ajouter(e, 284, 3, un(1));
                if (resolution) ajouter(e, 296, 3, un(3));   // unité : centimètre
                ajouter(e, 322, 4, un(tuile));
                ajouter(e, 323, 4, un(tuile));
                ajouter(e, 324, 16, n.offsets);
                ajouter(e, 325, 16, n.tailles);
                if (pyramideSubIfd && l == 0 && nNiveaux > 1)
                    ajouter(e, 330, 18, new long[nNiveaux - 1]);   // rempli plus bas
                ajouter(e, 339, 3, repete(formatValeur, spp));
                if (rgb && jpeg) {
                    ajouter(e, 530, 3, tableau((long) sousEchantillonnage[0], (long) sousEchantillonnage[1]));
                    ajouter(e, 532, 5, tableau(0L, 1L, 255L, 1L, 128L, 1L, 255L, 1L, 128L, 1L, 255L, 1L));
                }
                ifds.add(e);
            }
        }

        // Placement : chaque IFD suivi de ses valeurs trop longues pour tenir dans l'entrée
        long pos = (position + 7) & ~7L;
        long[] positions = new long[ifds.size()];
        for (int i = 0; i < ifds.size(); i++) {
            positions[i] = pos;
            pos += 8 + ifds.get(i).size() * 20L + 8;
            for (Object[] d : ifds.get(i)) {
                byte[] o = (byte[]) d[3];
                if (o.length > 8) pos += (o.length + 7) & ~7L;
            }
        }
        // Pointeurs SubIFD des IFD principaux
        for (int p = 0; p < tab.length; p++) {
            if (nNiveaux < 2) break;
            long[] subs = new long[nNiveaux - 1];
            for (int l = 1; l < nNiveaux; l++) subs[l - 1] = positions[p * nNiveaux + l];
            for (Object[] d : ifds.get(p * nNiveaux)) if (((Integer) d[0]).intValue() == 330) d[3] = valeurs(18, subs);
        }
        // Écriture
        for (int i = 0; i < ifds.size(); i++) {
            List<Object[]> e = ifds.get(i);
            long externe = positions[i] + 8 + e.size() * 20L + 8;
            ByteBuffer b = ByteBuffer.allocate(16 + e.size() * 20).order(ByteOrder.LITTLE_ENDIAN);
            b.putLong(e.size());
            List<byte[]> blocs = new ArrayList<byte[]>();
            for (Object[] d : e) {
                byte[] o = (byte[]) d[3];
                b.putShort((short) ((Integer) d[0]).intValue());
                b.putShort((short) ((Integer) d[1]).intValue());
                b.putLong(((Long) d[2]).longValue());
                if (o.length > 8) {
                    b.putLong(externe);
                    blocs.add(o);
                    externe += (o.length + 7) & ~7L;
                } else {
                    byte[] champ = new byte[8];
                    System.arraycopy(o, 0, champ, 0, o.length);
                    b.put(champ);
                }
            }
            // IFD suivant : en SubIFD, plan principal suivant (les SubIFD n'ont pas de suivant) ;
            // en pyramide chaînée, simplement le niveau suivant
            if (pyramideSubIfd) {
                int p = Math.floorDiv(i, nNiveaux);
                boolean principal = i % nNiveaux == 0;
                b.putLong(principal && p + 1 < tab.length ? positions[(p + 1) * nNiveaux] : 0);
            } else {
                b.putLong(i + 1 < ifds.size() ? positions[i + 1] : 0);
            }
            b.flip();
            ecrireA(b, positions[i]);
            long q = positions[i] + 8 + e.size() * 20L + 8;
            for (byte[] o : blocs) {
                ecrireA(ByteBuffer.wrap(o), q);
                q += (o.length + 7) & ~7L;
            }
        }
        // En-tête BigTIFF
        ByteBuffer h = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
        h.put((byte) 0x49); h.put((byte) 0x49);
        h.putShort((short) 43); h.putShort((short) 8); h.putShort((short) 0);
        h.putLong(positions[0]);
        h.flip();
        ecrireA(h, 0);
        canal.truncate(pos);
    }

    private void ecrireA(ByteBuffer b, long pos) throws IOException {
        while (b.hasRemaining()) canal.write(b, pos + b.position());
    }

    private static void ajouter(List<Object[]> e, int tag, int type, long[] v) {
        Object[] d = new Object[4];
        d[0] = Integer.valueOf(tag);
        d[1] = Integer.valueOf(type);
        d[2] = Long.valueOf(type == 5 ? Math.floorDiv(v.length, 2) : v.length);   // RATIONAL : paires num/dén
        d[3] = valeurs(type, v);
        e.add(d);
    }

    // ---------- OME-XML ----------

    static String echapper(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /**
     * OME-XML décrivant l'image. createur : nom et version du script ; typeOme : uint8, uint16, float... ; tailles de pixel en µm (NaN si inconnues) ;
     * grossissement de l'objectif (NaN si inconnu) ; nomsCanaux / couleursCanaux (0xRRGGBB) ignorés en RGB.
     */
    static String xmlOme(String createur, String nom, int largeur, int hauteur, int nCanaux, int nZ, int nT, boolean rgb,
                         String typeOme, double pw, double ph, double pz, double grossissement,
                         String[] nomsCanaux, int[] couleursCanaux) {
        boolean avecObjectif = !Double.isNaN(grossissement) && grossissement > 0;
        StringBuilder x = new StringBuilder();
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        x.append("<OME xmlns=\"http://www.openmicroscopy.org/Schemas/OME/2016-06\"");
        x.append(" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"");
        x.append(" xsi:schemaLocation=\"http://www.openmicroscopy.org/Schemas/OME/2016-06 http://www.openmicroscopy.org/Schemas/OME/2016-06/ome.xsd\"");
        x.append(" Creator=\"").append(echapper(createur)).append("\">");
        // Grossissement : objectif de l'instrument, référencé par l'image (c'est là que QuPath le lit)
        if (avecObjectif)
            x.append("<Instrument ID=\"Instrument:0\"><Objective ID=\"Objective:0:0\" NominalMagnification=\"")
             .append(grossissement).append("\"/></Instrument>");
        x.append("<Image ID=\"Image:0\" Name=\"").append(echapper(nom)).append("\">");
        if (avecObjectif)
            x.append("<InstrumentRef ID=\"Instrument:0\"/><ObjectiveSettings ID=\"Objective:0:0\"/>");
        x.append("<Pixels ID=\"Pixels:0\" DimensionOrder=\"XYCZT\" Type=\"").append(typeOme).append("\"");
        x.append(" SizeX=\"").append(largeur).append("\" SizeY=\"").append(hauteur).append("\"");
        x.append(" SizeC=\"").append(rgb ? 3 : nCanaux).append("\" SizeZ=\"").append(nZ).append("\" SizeT=\"").append(nT).append("\"");
        if (!Double.isNaN(pw) && pw > 0) x.append(" PhysicalSizeX=\"").append(pw).append("\"");
        if (!Double.isNaN(ph) && ph > 0) x.append(" PhysicalSizeY=\"").append(ph).append("\"");
        if (!Double.isNaN(pz) && pz > 0) x.append(" PhysicalSizeZ=\"").append(pz).append("\"");
        x.append(" Interleaved=\"").append(rgb ? "true" : "false").append("\" BigEndian=\"false\">");
        if (rgb) {
            x.append("<Channel ID=\"Channel:0:0\" SamplesPerPixel=\"3\"><LightPath/></Channel>");
        } else {
            for (int c = 0; c < nCanaux; c++) {
                x.append("<Channel ID=\"Channel:0:").append(c).append("\" SamplesPerPixel=\"1\"");
                if (nomsCanaux != null && c < nomsCanaux.length && nomsCanaux[c] != null)
                    x.append(" Name=\"").append(echapper(nomsCanaux[c])).append("\"");
                if (couleursCanaux != null && c < couleursCanaux.length) {
                    int k = couleursCanaux[c];
                    int rgba = (((k >> 16) & 255) << 24) | (((k >> 8) & 255) << 16) | ((k & 255) << 8) | 255;
                    x.append(" Color=\"").append(rgba).append("\"");
                }
                x.append("><LightPath/></Channel>");
            }
        }
        int nPlans = (rgb ? 1 : nCanaux) * nZ * nT;
        x.append("<TiffData IFD=\"0\" PlaneCount=\"").append(nPlans).append("\"/>");
        x.append("</Pixels></Image></OME>");
        return x.toString();
    }
}

/** Tâche parallèle : une tuile non vide. */
@CompileStatic
class TacheTuile implements Callable<Object> {
    EcrivainOmeTiff ecrivain;
    NiveauEcrit[] cibles;
    int index;
    int tx;
    int ty;
    double ds;
    int x;
    int y;
    int w;
    int h;
    int z;
    int t;

    TacheTuile(EcrivainOmeTiff ecrivain, NiveauEcrit[] cibles, int index, int tx, int ty,
               double ds, int x, int y, int w, int h, int z, int t) {
        this.ecrivain = ecrivain;
        this.cibles = cibles;
        this.index = index;
        this.tx = tx;
        this.ty = ty;
        this.ds = ds;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.z = z;
        this.t = t;
    }

    public Object call() throws Exception {
        ecrivain.traiter(cibles, index, tx, ty, ds, x, y, w, h, z, t);
        return null;
    }
}

/**
 * Opérations sur les pixels, pour tout type d'image (RGB, 8 / 16 bits, flottant, n canaux).
 * Compilée statiquement : ces boucles parcourent chaque pixel de chaque tuile.
 */
@CompileStatic
class Compositeur {

    /** Nouvelle image de même structure que le modèle, remplie avec une valeur par canal. */
    static BufferedImage creer(BufferedImage modele, int w, int h, double[] valeurs) {
        WritableRaster r = modele.getRaster().createCompatibleWritableRaster(w, h);
        int nb = r.getNumBands();
        double[] ligne = new double[w * nb];
        for (int x = 0; x < w; x++)
            for (int b = 0; b < nb; b++)
                ligne[x * nb + b] = valeurs[Math.min(b, valeurs.length - 1)];
        r.setPixels(0, 0, w, 1, ligne);
        Object premiere = r.getDataElements(0, 0, w, 1, null);
        for (int y = 1; y < h; y++) r.setDataElements(0, y, w, 1, premiere);
        return new BufferedImage(modele.getColorModel(), r, modele.isAlphaPremultiplied(), null);
    }

    /** Agrandit (ou réduit) une image à w x h par interpolation bilinéaire, canal par canal. */
    static BufferedImage redimensionner(BufferedImage src, int w, int h) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        if (sw == w && sh == h) return src;
        Raster rs = src.getRaster();
        WritableRaster rd = rs.createCompatibleWritableRaster(w, h);
        int type = rs.getDataBuffer().getDataType();
        boolean entier = type != DataBuffer.TYPE_FLOAT && type != DataBuffer.TYPE_DOUBLE;
        int[] x0 = new int[w];
        int[] x1 = new int[w];
        double[] ax = new double[w];
        positions((double) sw / (double) w, sw, x0, x1, ax);
        int[] y0 = new int[h];
        int[] y1 = new int[h];
        double[] ay = new double[h];
        positions((double) sh / (double) h, sh, y0, y1, ay);
        double[] bande = new double[sw * sh];
        double[] res = new double[w * h];
        for (int b = 0; b < rs.getNumBands(); b++) {
            rs.getSamples(0, 0, sw, sh, b, bande);
            for (int y = 0; y < h; y++) {
                int l0 = y0[y] * sw;
                int l1 = y1[y] * sw;
                double a = ay[y];
                for (int x = 0; x < w; x++) {
                    double v0 = bande[l0 + x0[x]] * (1 - ax[x]) + bande[l0 + x1[x]] * ax[x];
                    double v1 = bande[l1 + x0[x]] * (1 - ax[x]) + bande[l1 + x1[x]] * ax[x];
                    double v = v0 * (1 - a) + v1 * a;
                    res[y * w + x] = entier ? Math.rint(v) : v;
                }
            }
            rd.setSamples(0, 0, w, h, b, res);
        }
        return new BufferedImage(src.getColorModel(), rd, src.isAlphaPremultiplied(), null);
    }

    /** Pour chaque pixel de destination : les deux pixels source voisins et le poids du second. */
    private static void positions(double echelle, int taille, int[] i0, int[] i1, double[] poids) {
        for (int i = 0; i < i0.length; i++) {
            double s = (i + 0.5) * echelle - 0.5;
            if (s < 0) s = 0;
            if (s > taille - 1) s = taille - 1;
            int p = (int) Math.floor(s);
            i0[i] = p;
            i1[i] = Math.min(p + 1, taille - 1);
            poids[i] = s - p;
        }
    }

    /** Copie dans dst les pixels de src (même taille, même type) là où le masque est non nul. */
    static void copier(WritableRaster dst, Raster src, byte[] masque) {
        int w = dst.getWidth();
        int h = dst.getHeight();
        for (int y = 0; y < h; y++) {
            int base = y * w;
            int x = 0;
            while (x < w) {
                while (x < w && masque[base + x] == 0) x++;
                int debut = x;
                while (x < w && masque[base + x] != 0) x++;
                if (x > debut)
                    dst.setDataElements(debut, y, x - debut, 1, src.getDataElements(debut, y, x - debut, 1, null));
            }
        }
    }

    /** Donne aux pixels du masque une valeur fixe par canal (cadres). */
    static void peindre(WritableRaster dst, byte[] masque, double[] valeurs) {
        int w = dst.getWidth();
        int h = dst.getHeight();
        int nb = dst.getNumBands();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (masque[y * w + x] != 0)
                    for (int b = 0; b < nb; b++)
                        dst.setSample(x, y, b, valeurs[Math.min(b, valeurs.length - 1)]);
    }
}
