package tarot;

import javafx.animation.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class TarotFXApp extends Application {

    private enum Phase { DISTRIBUTION, ENCHERES, CHIEN, ECART, POIGNEE, JEU, FIN_DONNE }

    private final boolean[] aVerifiePoignee = new boolean[3];
    private int primePoignee = 0;
    private List<Carte> cartesPoigneeAffichee = List.of();
    private String titrePoigneeAffichee = "";
    private record EtapeDistribution(int cibleIndex, List<Carte> cartes) {}

    // Modèle et état de la partie
    private final List<Joueur> joueurs = List.of(
            new Joueur("Vous", true),
            new Joueur("IA Est", false),
            new Joueur("IA Ouest", false)
    );
    private final MemoirePartie memoire = new MemoirePartie(joueurs);
    private final int[] scoresTotaux = new int[3];
    private int numeroPartie = 0;
    private int donneurIndex = 0;
    private int joueurCourantIndex = 0;
    private int idDonneActuelle = 0;

    private Phase phase;
    private int toursEncheresRestants;
    private Contrat contratMax;
    private Joueur preneur;

    private final List<Carte> chien = new ArrayList<>();
    private final List<Carte> ecartSelectionne = new ArrayList<>();
    private final List<Carte> pliEnCours = new ArrayList<>();
    private final List<Joueur> ordreJoueursPli = new ArrayList<>();
    private final Map<Joueur, Carte> cartesSurTapis = new HashMap<>();

    private int numPli, entameurIndex, ajustementExcusePreneur, nbPlisPreneur, nbPlisDefense;
    private Boolean petitAuBoutPourPreneur;
    private boolean verrouInteraction = false;
    private boolean afficherDernierPliEnFin = false;

    // Interface graphique
    private final Pane coucheAnimation = new Pane();
    private final Label labelEntete = new Label();
    private final Label labelInfo = new Label();
    private final Label labelOuest = new Label();
    private final Label labelEst = new Label();

    private final HBox barreAvanceePrise = new HBox(12);
    private final Label labelAvanceePrise = new Label();
    private final ProgressBar barreProgressionPrise = new ProgressBar(0);

    private final HBox zoneDistribution = new HBox(50);
    private final StackPane tasPioche = new StackPane();
    private final StackPane tasChienVisuel = new StackPane();
    private final Label labelChienDistrib = new Label("Chien : 0/6");
    private Timeline timelineDistribution;

    private final VBox zoneTapisJeu = new VBox(12);
    private final StackPane slotOuest = new StackPane();
    private final StackPane slotEst = new StackPane();
    private final StackPane slotSud = new StackPane();

    private final VBox zoneChien = new VBox(14);
    private final Label lblTitreChien = new Label("CONTENU DU CHIEN");
    private final HBox cartesChienBox = new HBox(12);

    private final HBox zoneActions = new HBox(10);
    private final HBox zoneMainJoueur = new HBox();

    private final Label[][] cellulesTableau = new Label[10][3];
    private final Label[] cellulesTotal = new Label[3];
    private final Label labelTitreTableau = new Label("Feuille de marque");
    private final Map<Joueur, Carte> dernierPli = new HashMap<>();
    private Joueur gagnantDernierPli;
    private int numDernierPli = 0;
    private boolean affichageDernierPliActif = false;

    @Override
    public void start(Stage stage) {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #1b4d2e;");
        root.setPadding(new Insets(10));

        root.setTop(construireZoneHaute());
        root.setCenter(construireZoneCentrale());
        root.setRight(construirePanneauScores());
        root.setBottom(construireZoneMain());

        coucheAnimation.setMouseTransparent(true);
        coucheAnimation.setPickOnBounds(false);

        Scene scene = new Scene(new StackPane(root, coucheAnimation), 1200, 740);
        stage.setTitle("Tarot Français à 3 joueurs - JavaFX");
        stage.setScene(scene);
        stage.show();

        Platform.runLater(this::demarrerNouvelleDonne);
    }

    // =========================================================================
    // 1. CONSTRUCTION INITIALE DES PANNEAUX
    // =========================================================================
    private VBox construireZoneHaute() {
        labelEntete.setTextFill(Color.GOLD);
        labelEntete.setFont(Font.font("System", FontWeight.BOLD, 14));

        labelInfo.setTextFill(Color.WHITE);
        labelInfo.setFont(Font.font("System", FontWeight.BOLD, 15));

        labelAvanceePrise.setTextFill(Color.web("#eafaf1"));
        labelAvanceePrise.setFont(Font.font("System", FontWeight.BOLD, 13));
        barreProgressionPrise.setPrefSize(170, 14);
        barreAvanceePrise.getChildren().addAll(labelAvanceePrise, barreProgressionPrise);
        barreAvanceePrise.setAlignment(Pos.CENTER);
        barreAvanceePrise.setMaxWidth(Region.USE_PREF_SIZE);
        barreAvanceePrise.setStyle("-fx-background-color: rgba(0,0,0,0.35); -fx-padding: 5 16; -fx-background-radius: 10;");

        for (Label lbl : new Label[]{labelOuest, labelEst}) {
            lbl.setTextFill(Color.WHITE);
            lbl.setFont(Font.font("System", FontWeight.BOLD, 13));
            lbl.setStyle("-fx-background-color: rgba(0,0,0,0.35); -fx-padding: 6 14; -fx-background-radius: 12;");
        }
        HBox barreAdversaires = new HBox(300, labelOuest, labelEst);
        barreAdversaires.setAlignment(Pos.CENTER);

        VBox topBox = new VBox(6, labelEntete, labelInfo, barreAvanceePrise, barreAdversaires);
        topBox.setAlignment(Pos.CENTER);
        return topBox;
    }

    private VBox construireZoneCentrale() {
        tasPioche.getChildren().add(VisuelCarteTarot.creerDos(VisuelCarteTarot.LARGEUR, VisuelCarteTarot.HAUTEUR));
        tasChienVisuel.setPrefSize(VisuelCarteTarot.LARGEUR, VisuelCarteTarot.HAUTEUR);
        tasChienVisuel.setStyle("-fx-border-color: rgba(255,255,255,0.3); -fx-border-radius: 6; -fx-border-style: dashed;");
        labelChienDistrib.setTextFill(Color.GOLD);

        zoneDistribution.getChildren().addAll(
                envelopperAvecLabel(tasPioche, new Label("Pioche"), Color.LIGHTGRAY),
                envelopperAvecLabel(tasChienVisuel, labelChienDistrib, Color.GOLD)
        );
        zoneDistribution.setAlignment(Pos.CENTER);

        HBox tapisAdversaires = new HBox(160,
                creerSlotAvecNom("IA Ouest", slotOuest),
                creerSlotAvecNom("IA Est", slotEst));
        tapisAdversaires.setAlignment(Pos.CENTER);
        zoneTapisJeu.getChildren().addAll(tapisAdversaires, creerSlotAvecNom("Votre carte", slotSud));
        zoneTapisJeu.setAlignment(Pos.CENTER);

        lblTitreChien.setTextFill(Color.GOLD);
        lblTitreChien.setFont(Font.font("System", FontWeight.BOLD, 14));
        cartesChienBox.setAlignment(Pos.CENTER);
        zoneChien.getChildren().addAll(lblTitreChien, cartesChienBox);
        zoneChien.setAlignment(Pos.CENTER);
        zoneChien.setMaxWidth(Region.USE_PREF_SIZE);
        zoneChien.setStyle("-fx-background-color: rgba(0,0,0,0.28); -fx-padding: 16; -fx-background-radius: 12;");

        zoneActions.setAlignment(Pos.CENTER);
        VBox centre = new VBox(14, zoneDistribution, zoneTapisJeu, zoneChien, zoneActions);
        centre.setAlignment(Pos.CENTER);
        return centre;
    }

    private HBox construireZoneMain() {
        zoneMainJoueur.setAlignment(Pos.CENTER);
        zoneMainJoueur.setPadding(new Insets(18, 10, 8, 10));
        zoneMainJoueur.setMinHeight(155);
        return zoneMainJoueur;
    }

    private VBox construirePanneauScores() {
        labelTitreTableau.setTextFill(Color.GOLD);
        labelTitreTableau.setFont(Font.font("System", FontWeight.BOLD, 14));

        GridPane grille = new GridPane();
        grille.setHgap(4);
        grille.setVgap(3);
        grille.setAlignment(Pos.CENTER);

        String[] entetes = {"#", "Sud", "Est", "Ouest"};
        double[] largeurs = {30, 68, 68, 68};
        for (int col = 0; col < 4; col++) {
            grille.getColumnConstraints().add(new ColumnConstraints(largeurs[col]));
            Label h = creerCelluleTableau(entetes[col], Color.GOLD, true,
                    "-fx-border-color: rgba(255,215,0,0.4); -fx-border-width: 0 0 1 0; -fx-padding: 0 0 4 0;");
            grille.add(h, col, 0);
        }

        for (int row = 0; row < 10; row++) {
            grille.add(creerCelluleTableau(String.valueOf(row + 1), Color.LIGHTGRAY, true, ""), 0, row + 1);
            for (int col = 0; col < 3; col++) {
                Label cell = creerCelluleTableau("-", Color.web("#bdc3c7"), false,
                        "-fx-background-color: rgba(255,255,255,0.05); -fx-padding: 3 4; -fx-background-radius: 3;");
                cellulesTableau[row][col] = cell;
                grille.add(cell, col + 1, row + 1);
            }
        }

        String styleTotal = "-fx-border-color: rgba(255,215,0,0.5); -fx-border-width: 1 0 0 0; -fx-padding: 5 0 0 0;";
        grille.add(creerCelluleTableau("TOT", Color.GOLD, true, styleTotal), 0, 11);
        for (int col = 0; col < 3; col++) {
            Label cellTot = creerCelluleTableau("0", Color.WHITE, true, styleTotal);
            cellulesTotal[col] = cellTot;
            grille.add(cellTot, col + 1, 11);
        }

        VBox box = new VBox(10, labelTitreTableau, grille);
        box.setAlignment(Pos.TOP_CENTER);
        box.setMaxHeight(Region.USE_PREF_SIZE);
        box.setStyle("-fx-background-color: rgba(0,0,0,0.38); -fx-padding: 12; -fx-background-radius: 10; "
                + "-fx-border-color: rgba(255,215,0,0.25); -fx-border-radius: 10;");
        BorderPane.setMargin(box, new Insets(10, 0, 10, 14));
        return box;
    }

    // =========================================================================
    // 2. DÉROULEMENT D'UNE DONNE : DISTRIBUTION -> ENCHÈRES -> CHIEN/ÉCART -> JEU
    // =========================================================================
    private void demarrerNouvelleDonne() {
        final int idDonne = ++idDonneActuelle;
        if (timelineDistribution != null) timelineDistribution.stop();
        coucheAnimation.getChildren().clear();

        List<EtapeDistribution> etapes = new ArrayList<>();
        boolean donneValide;
        do {
            for (Joueur j : joueurs) j.reinitialiserPourNouvelleDonne();
            chien.clear();
            etapes.clear();

            Paquet paquet = new Paquet();
            paquet.melanger();
            List<Carte> pioche = paquet.getCartes();

            List<List<Carte>> mainsSimulees = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            int idx = 0;
            for (int tour = 0; tour < 8; tour++) {
                for (int p = 1; p <= 3; p++) {
                    int receveurIdx = (donneurIndex + p) % 3;
                    List<Carte> paquet3 = new ArrayList<>(pioche.subList(idx, idx + 3));
                    mainsSimulees.get(receveurIdx).addAll(paquet3);
                    etapes.add(new EtapeDistribution(receveurIdx, paquet3));
                    idx += 3;

                    if (p == 1 && tour >= 1 && tour <= 6) {
                        etapes.add(new EtapeDistribution(-1, List.of(pioche.get(idx++))));
                    }
                }
            }
            donneValide = mainsSimulees.stream().noneMatch(ReglesTarot::aPetitSec);
        } while (!donneValide);

        phase = Phase.DISTRIBUTION;
        contratMax = Contrat.PASSE;
        preneur = null;
        toursEncheresRestants = 3;
        joueurCourantIndex = (donneurIndex + 1) % 3;
        cartesSurTapis.clear();
        dernierPli.clear();
        gagnantDernierPli = null;
        numDernierPli = 0;
        affichageDernierPliActif = false;
        ecartSelectionne.clear();
        memoire.reinitialiser();
        tasChienVisuel.getChildren().clear();
        labelChienDistrib.setText("Chien : 0/6");
        afficherDernierPliEnFin = false;
        verrouInteraction = true;
        primePoignee = 0;
        labelInfo.setText("Distribution des cartes...");

        rafraichirUI();
        pauseSurDonne(60, idDonne, () -> lancerAnimationDistribution(etapes, idDonne));
    }

    private void lancerAnimationDistribution(List<EtapeDistribution> etapes, int idDonne) {
        boolean[] etapeAppliquee = new boolean[etapes.size()];

        Runnable terminerDistribution = () -> {
            if (idDonne != idDonneActuelle || phase != Phase.DISTRIBUTION) return;
            if (timelineDistribution != null) timelineDistribution.stop();
            coucheAnimation.getChildren().clear();

            for (int i = 0; i < etapes.size(); i++) {
                if (!etapeAppliquee[i]) {
                    etapeAppliquee[i] = true;
                    appliquerEtapeDistribution(etapes.get(i));
                }
            }
            phase = Phase.ENCHERES;
            rafraichirUI();
            traiterTourEnchere();
        };

        zoneActions.getChildren().setAll(creerBouton("Passer l'animation", "#ecf0f1", terminerDistribution));

        timelineDistribution = new Timeline();
        for (int i = 0; i < etapes.size(); i++) {
            final int index = i;
            EtapeDistribution etape = etapes.get(i);
            timelineDistribution.getKeyFrames().add(new KeyFrame(Duration.millis(i * 75L), e -> {
                if (idDonne != idDonneActuelle || phase != Phase.DISTRIBUTION) return;
                Node cible = switch (etape.cibleIndex()) {
                    case 0 -> zoneMainJoueur;
                    case 1 -> labelEst;
                    case 2 -> labelOuest;
                    default -> tasChienVisuel;
                };
                animerPaquetDistribution(cible, etape.cibleIndex(), etape.cartes().size(), () -> {
                    if (idDonne == idDonneActuelle && phase == Phase.DISTRIBUTION && !etapeAppliquee[index]) {
                        etapeAppliquee[index] = true;
                        appliquerEtapeDistribution(etape);
                        rafraichirMainEtAdversaires();
                    }
                });
            }));
        }
        timelineDistribution.getKeyFrames().add(
                new KeyFrame(Duration.millis(etapes.size() * 75L + 260L), e -> terminerDistribution.run()));
        timelineDistribution.play();
    }

    private void appliquerEtapeDistribution(EtapeDistribution etape) {
        if (etape.cibleIndex() == -1) {
            chien.addAll(etape.cartes());
            tasChienVisuel.getChildren().setAll(VisuelCarteTarot.creerDos(VisuelCarteTarot.LARGEUR, VisuelCarteTarot.HAUTEUR));
            labelChienDistrib.setText("Chien : " + chien.size() + "/6");
        } else {
            joueurs.get(etape.cibleIndex()).ajouterCartesMain(etape.cartes());
        }
    }

    private void traiterTourEnchere() {
        final int idDonne = idDonneActuelle;
        if (toursEncheresRestants == 0) {
            if (preneur == null) {
                labelInfo.setText("Tout le monde a passé ! Redistribution...");
                verrouInteraction = true;
                rafraichirUI();
                pauseSurDonne(1400, idDonne, () -> {
                    donneurIndex = (donneurIndex + 1) % 3;
                    demarrerNouvelleDonne();
                });
            } else {
                gererPhaseChien();
            }
            return;
        }

        Joueur j = joueurs.get(joueurCourantIndex);
        if (j.estHumain()) {
            verrouInteraction = false;
            labelInfo.setText("À vous d'enchérir (Contrat actuel : " + contratMax.getNom() + ")");
            rafraichirUI();
        } else {
            verrouInteraction = true;
            labelInfo.setText(j.getNom() + " réfléchit à son enchère...");
            rafraichirUI();
            pauseSurDonne(600, idDonne, () -> {
                Contrat enchere = TarotIA.choisirContrat(j.getMain(), contratMax);
                if (enchere.ordinal() > contratMax.ordinal()) {
                    contratMax = enchere;
                    preneur = j;
                }
                labelInfo.setText(j.getNom() + " annonce : " + enchere.getNom());
                toursEncheresRestants--;
                joueurCourantIndex = (joueurCourantIndex + 1) % 3;
                pauseSurDonne(550, idDonne, this::traiterTourEnchere);
            });
        }
    }

    private void gererPhaseChien() {
        final int idDonne = idDonneActuelle;
        if (contratMax == Contrat.PRISE || contratMax == Contrat.GARDE) {
            phase = Phase.CHIEN;
            verrouInteraction = false;
            labelInfo.setText(preneur.getNom() + " prend (" + contratMax.getNom() + "). Voici le Chien :");
            rafraichirUI();
        } else {
            memoire.enregistrerContratEtChien(preneur, contratMax, chien);
            if (contratMax == Contrat.GARDE_SANS) preneur.ajouterCartesGagnees(chien);
            labelInfo.setText(preneur.getNom() + " joue une " + contratMax.getNom() + " (le Chien reste caché) !");
            verrouInteraction = true;
            rafraichirUI();
            pauseSurDonne(1500, idDonne, this::demarrerPhaseJeu);
        }
    }

    private void demarrerPhaseJeu() {
        phase = Phase.JEU;
        numPli = 1;
        entameurIndex = (donneurIndex + 1) % 3;
        ajustementExcusePreneur = 0;
        petitAuBoutPourPreneur = null;
        nbPlisPreneur = 0;
        nbPlisDefense = 0;
        Arrays.fill(aVerifiePoignee, false);
        cartesPoigneeAffichee = List.of();
        titrePoigneeAffichee = "";
        demarrerPli();
    }

    private void demarrerPli() {
        pliEnCours.clear();
        ordreJoueursPli.clear();
        cartesSurTapis.clear();
        joueurCourantIndex = entameurIndex;
        traiterTourJeu();
    }

    private void traiterTourJeu() {
        if (pliEnCours.size() == 3) {
            resoudrePli();
            return;
        }
        Joueur j = joueurs.get(joueurCourantIndex);
        if (j.estHumain()) {
            verrouInteraction = false;
            labelInfo.setText("Pli " + numPli + "/24 — À vous de jouer ! (Preneur : " + preneur.getNom() + " - " + contratMax.getNom() + ")");
            rafraichirUI();
        } else {
        	if (numPli == 1 && !aVerifiePoignee[joueurCourantIndex] && primePoignee == 0) {
                aVerifiePoignee[joueurCourantIndex] = true;
                ReglesTarot.TypePoignee type = TarotIA.choisirPoignee(j.getMain(), j == preneur, contratMax);
                if (type != null) {
                    List<Carte> montrees = ReglesTarot.selectionnerCartesPoignee(j.getMain(), type);
                    primePoignee = type.getPrime();
                    memoire.enregistrerPoignee(j, montrees, primePoignee);
                    cartesPoigneeAffichee = montrees;
                    titrePoigneeAffichee = "POIGNÉE DE " + j.getNom().toUpperCase() + " — " + type.getNom() + " (+" + primePoignee + " pts)";
                    phase = Phase.POIGNEE;
                    verrouInteraction = false;
                    labelInfo.setText(j.getNom() + " annonce une " + type.getNom() + " (+" + primePoignee + " pts au vainqueur) !");
                    rafraichirUI();
                    return;
                }
            }
            verrouInteraction = true;
            labelInfo.setText("Pli " + numPli + "/24 — " + j.getNom() + " réfléchit...");
            rafraichirUI();

            final int idDonne = idDonneActuelle;
            final int idxIA = joueurCourantIndex;
            long debutMs = System.currentTimeMillis();
            SnapshotPartie snapshot = memoire.creerSnapshot(j, pliEnCours, ordreJoueursPli);
            CompletableFuture.supplyAsync(() -> TarotIA.choisirCarte(snapshot))
                    .thenAccept(jouee -> {
                        int attente = (int) Math.max(50, 350 - (System.currentTimeMillis() - debutMs));
                        Platform.runLater(() -> pauseSurDonne(attente, idDonne, () -> {
                            if (phase != Phase.JEU) return;
                            Node depart = (idxIA == 1) ? labelEst : labelOuest;
                            StackPane cible = (idxIA == 1) ? slotEst : slotOuest;
                            animerCarteVersTapis(depart, cible, jouee, false, () -> {
                                if (idDonne != idDonneActuelle || phase != Phase.JEU) return;
                                j.getMain().remove(jouee);
                                enregistrerCarteJouee(j, jouee);
                                traiterTourJeu();
                            });
                        }));
                    });
        }
    }

    private void enregistrerCarteJouee(Joueur j, Carte c) {
        memoire.enregistrerCoup(j, c, pliEnCours);
        pliEnCours.add(c);
        ordreJoueursPli.add(j);
        cartesSurTapis.put(j, c);
        joueurCourantIndex = (joueurCourantIndex + 1) % 3;
    }

    private void resoudrePli() {
        verrouInteraction = true;
        final int idDonne = idDonneActuelle;
        Joueur gagnant = ordreJoueursPli.get(ReglesTarot.determinerIndexGagnantPli(pliEnCours));
        Joueur joueurExcuse = null;
        for (int i = 0; i < pliEnCours.size(); i++) {
            if (pliEnCours.get(i).getCouleur() == Couleur.EXCUSE) joueurExcuse = ordreJoueursPli.get(i);
        }
        if (numPli == 24 && joueurExcuse != null) {
            boolean chelem = (joueurExcuse == preneur && nbPlisDefense == 0)
                    || (joueurExcuse != preneur && nbPlisPreneur == 0);
            if (chelem) gagnant = joueurExcuse;
        }
        boolean gagnantEstPreneur = (gagnant == preneur);
        if (gagnantEstPreneur) nbPlisPreneur++; else nbPlisDefense++;
        for (Carte c : pliEnCours) {
            if (c.getCouleur() == Couleur.EXCUSE && numPli < 24) {
                boolean excuseChezPreneur = (joueurExcuse == preneur);
                if (excuseChezPreneur) preneur.ajouterCartesGagnees(List.of(c));
                if (excuseChezPreneur != gagnantEstPreneur) ajustementExcusePreneur += excuseChezPreneur ? -1 : 1;
            } else if (gagnantEstPreneur) {
                preneur.ajouterCartesGagnees(List.of(c));
            }
        }

        if (numPli == 24 && pliEnCours.stream().anyMatch(c -> c.getCouleur() == Couleur.ATOUT && c.getValeur() == 1)) {
            petitAuBoutPourPreneur = gagnantEstPreneur;
        }

        memoire.enregistrerFinPli(pliEnCours, ordreJoueursPli, gagnant, joueurExcuse, ajustementExcusePreneur, gagnantEstPreneur);

        dernierPli.clear();
        for (int i = 0; i < 3; i++) {
            dernierPli.put(ordreJoueursPli.get(i), pliEnCours.get(i));
        }
        gagnantDernierPli = gagnant;
        numDernierPli = numPli;
        affichageDernierPliActif = false;

        labelInfo.setText("Pli " + numPli + "/24 remporté par " + gagnant.getNom() + " !");
        rafraichirUI();

        Joueur gagnantFinal = gagnant;
        pauseSurDonne(950, idDonne, () -> animerRamassagePli(gagnantFinal, idDonne, () -> {
            if (numPli < 24) {
                numPli++;
                entameurIndex = joueurs.indexOf(gagnantFinal);
                demarrerPli();
            } else {
                terminerDonne();
            }
        }));
    }

    private void terminerDonne() {
        phase = Phase.FIN_DONNE;
        verrouInteraction = false;
        afficherDernierPliEnFin = false;

        int nbBouts = preneur.compterBoutsGagnes();
        int demiPointsPreneur = preneur.calculerDemiPointsGagnes() + ajustementExcusePreneur;
        int scorePreneur = ReglesTarot.calculerScorePreneur(
                contratMax, nbBouts, demiPointsPreneur, petitAuBoutPourPreneur, 3, primePoignee);
        int scoreDefenseur = -scorePreneur / 2;

        int[] deltas = new int[3];
        for (int i = 0; i < 3; i++) {
            deltas[i] = (joueurs.get(i) == preneur) ? scorePreneur : scoreDefenseur;
            scoresTotaux[i] += deltas[i];
        }
        if (numeroPartie < 10) {
            mettreAJourLigneTableau(numeroPartie++, deltas, joueurs.indexOf(preneur));
        }

        String verdict = scorePreneur >= 0 ? "CONTRAT RÉUSSI !" : "CONTRAT CHUTÉ !";
        String petitMsg = (petitAuBoutPourPreneur == null) ? "" : " (Petit au bout !)";
        String poigneeMsg = (primePoignee > 0) ? " [Poignée +" + primePoignee + " pts]" : "";

        if (numeroPartie >= 10) {
            labelInfo.setText(String.format("FIN DES 10 PARTIES ! %s  |  Dernière donne : %s%s (%+d pts)",
                    determinerVainqueurSerie(), verdict, poigneeMsg, scorePreneur));
        } else {
            labelInfo.setText(String.format("%s %s (%s) fait %.1f pts avec %d bout(s)%s%s -> %+d pts",
                    verdict, preneur.getNom(), contratMax.getNom(), demiPointsPreneur / 2.0,
                    nbBouts, petitMsg, poigneeMsg, scorePreneur));
        }
        rafraichirUI();
    }

    // =========================================================================
    // 3. MISE À JOUR DE L'INTERFACE
    // =========================================================================
    private void rafraichirUI() {
        int numDonneAff = (phase == Phase.FIN_DONNE) ? numeroPartie : Math.min(10, numeroPartie + 1);
        labelEntete.setText("Donne " + numDonneAff + "/10  —  Donneur : " + joueurs.get(donneurIndex).getNom());
        labelTitreTableau.setText("Feuille de marque (" + numDonneAff + "/10)");

        rafraichirAvanceePrise();
        rafraichirContenuCentral();
        if (phase != Phase.DISTRIBUTION) rafraichirZoneActions();
        rafraichirMainEtAdversaires();
    }

    private void rafraichirContenuCentral() {
        boolean chienCache = (contratMax == Contrat.GARDE_SANS || contratMax == Contrat.GARDE_CONTRE);
        boolean voirDistrib = (phase == Phase.DISTRIBUTION);
        boolean voirDernierPliJeu = (phase == Phase.JEU && affichageDernierPliActif);
        boolean voirTapis = (phase == Phase.JEU && !affichageDernierPliActif)
                || (phase == Phase.FIN_DONNE && (!chienCache || afficherDernierPliEnFin));
        boolean voirPoignee = (phase == Phase.POIGNEE);
        boolean voirChien = (phase == Phase.CHIEN) || (phase == Phase.FIN_DONNE && chienCache && !afficherDernierPliEnFin);

        definirVisible(zoneChien, voirChien || voirDernierPliJeu || voirPoignee);
        definirVisible(zoneDistribution, voirDistrib);
        definirVisible(zoneTapisJeu, voirTapis);
        
        if (voirPoignee) {
            lblTitreChien.setText(titrePoigneeAffichee);
            cartesChienBox.setSpacing(-28); // Chevauchement propre pour 13 à 18 atouts
            cartesChienBox.getChildren().clear();
            cartesPoigneeAffichee.forEach(c -> cartesChienBox.getChildren().add(VisuelCarteTarot.creer(c, false, false, false)));
        } else if (voirDernierPliJeu) {
            lblTitreChien.setText(String.format("DERNIER PLI (%d/24) — Remporté par %s",
                    numDernierPli, gagnantDernierPli.getNom()));
            cartesChienBox.getChildren().clear();
            for (Joueur j : new Joueur[]{joueurs.get(2), joueurs.get(0), joueurs.get(1)}) {
                Carte c = dernierPli.get(j);
                if (c != null) {
                    Label lbl = new Label(j.getNom() + (j == gagnantDernierPli ? " ★" : ""));
                    cartesChienBox.getChildren().add(envelopperAvecLabel(
                            VisuelCarteTarot.creer(c, false, false, false),
                            lbl, j == gagnantDernierPli ? Color.GOLD : Color.LIGHTGRAY));
                }
            }
        } else if (voirChien) {
            if (phase == Phase.FIN_DONNE) {
                int demiPts = chien.stream().mapToInt(Carte::getDemiPoints).sum();
                long bouts = chien.stream().filter(Carte::estBout).count();
                String dest = (contratMax == Contrat.GARDE_SANS) ? "au Preneur" : "à la Défense";
                lblTitreChien.setText(String.format("CHIEN RÉVÉLÉ — Revient %s : %.1f pts, %d bout(s)",
                        dest, demiPts / 2.0, bouts));
            } else {
                lblTitreChien.setText("CONTENU DU CHIEN");
            }
            cartesChienBox.getChildren().clear();
            chien.stream().sorted().forEach(c -> cartesChienBox.getChildren().add(VisuelCarteTarot.creer(c, false, false, false)));
        }

        if (voirTapis) {
            Map<Joueur, Carte> source = (phase == Phase.FIN_DONNE) ? dernierPli : cartesSurTapis;
            afficherCarteSlot(slotSud, source.get(joueurs.get(0)));
            afficherCarteSlot(slotEst, source.get(joueurs.get(1)));
            afficherCarteSlot(slotOuest, source.get(joueurs.get(2)));
        }
    }

    private void rafraichirZoneActions() {
        zoneActions.getChildren().clear();

        if (phase == Phase.ENCHERES && !verrouInteraction && joueurs.get(joueurCourantIndex).estHumain()) {
            for (Contrat c : Contrat.values()) {
                if (c == Contrat.PASSE || c.ordinal() > contratMax.ordinal()) {
                    zoneActions.getChildren().add(creerBouton(c.getNom(), "#ecf0f1", () -> {
                        verrouInteraction = true;
                        if (c.ordinal() > contratMax.ordinal()) { contratMax = c; preneur = joueurs.get(0); }
                        toursEncheresRestants--;
                        joueurCourantIndex = (joueurCourantIndex + 1) % 3;
                        traiterTourEnchere();
                    }));
                }
            }
        } else if (phase == Phase.CHIEN) {
            String txt = preneur.estHumain() ? "Ramasser le Chien et faire mon écart" : "Continuer (l'IA prend le Chien et écarte)";
            zoneActions.getChildren().add(creerBouton(txt, "#f1c40f", () -> {
                memoire.enregistrerContratEtChien(preneur, contratMax, chien);
                preneur.ajouterCartesMain(chien);
                if (preneur.estHumain()) {
                    phase = Phase.ECART;
                    ecartSelectionne.clear();
                    labelInfo.setText("Sélectionnez 6 cartes à écarter (Rois et Bouts interdits).");
                    rafraichirUI();
                } else {
                    List<Carte> ecart = TarotIA.faireEcart(preneur.getMain());
                    memoire.enregistrerEcartPreneur(ecart);
                    preneur.ajouterCartesGagnees(ecart);
                    demarrerPhaseJeu();
                }
            }));
        } else if (phase == Phase.ECART) {
            Button btnValider = creerBouton("Valider l'écart (" + ecartSelectionne.size() + "/6)", "#f1c40f", () -> {
                memoire.enregistrerEcartPreneur(ecartSelectionne);
                joueurs.get(0).getMain().removeAll(ecartSelectionne);
                joueurs.get(0).ajouterCartesGagnees(ecartSelectionne);
                ecartSelectionne.clear();
                demarrerPhaseJeu();
            });
            btnValider.setDisable(ecartSelectionne.size() != 6);
            zoneActions.getChildren().add(btnValider);
        } else if (phase == Phase.POIGNEE) {
            zoneActions.getChildren().add(creerBouton("Continuer", "#f1c40f", () -> {
                phase = Phase.JEU;
                traiterTourJeu();
            }));
        } else if (phase == Phase.JEU) {
            if (numPli == 1 && !verrouInteraction && !aVerifiePoignee[0] && primePoignee == 0
                    && !affichageDernierPliActif && joueurs.get(joueurCourantIndex).estHumain()) {
                for (ReglesTarot.TypePoignee type : ReglesTarot.getPoigneesPossibles3Joueurs(joueurs.get(0).getMain())) {
                    zoneActions.getChildren().add(creerBouton(
                            "Annoncer " + type.getNom() + " (+" + type.getPrime() + ")", "#5dade2", () -> {
                                aVerifiePoignee[0] = true;
                                List<Carte> montrees = ReglesTarot.selectionnerCartesPoignee(joueurs.get(0).getMain(), type);
                                primePoignee = type.getPrime();
                                memoire.enregistrerPoignee(joueurs.get(0), montrees, primePoignee);
                                cartesPoigneeAffichee = montrees;
                                titrePoigneeAffichee = "VOTRE " + type.getNom().toUpperCase() + " (+" + primePoignee + " pts)";
                                phase = Phase.POIGNEE;
                                labelInfo.setText("Vous présentez une " + type.getNom() + " !");
                                rafraichirUI();
                            }));
                }
            }
            if (numDernierPli > 0) {
                String txt = affichageDernierPliActif ? "Revenir au pli en cours" : "Voir le dernier pli (" + numDernierPli + ")";
                Button btnDernier = creerBouton(txt, affichageDernierPliActif ? "#f1c40f" : "#ecf0f1", () -> {
                    affichageDernierPliActif = !affichageDernierPliActif;
                    rafraichirUI();
                });
                btnDernier.setDisable(verrouInteraction);
                zoneActions.getChildren().add(btnDernier);
            }
        } else if (phase == Phase.FIN_DONNE) {
            if (contratMax == Contrat.GARDE_SANS || contratMax == Contrat.GARDE_CONTRE) {
                zoneActions.getChildren().add(creerBouton(
                        afficherDernierPliEnFin ? "Voir le Chien" : "Voir le dernier pli", "#ecf0f1",
                        () -> { afficherDernierPliEnFin = !afficherDernierPliEnFin; rafraichirUI(); }));
            }
            boolean finSerie = (numeroPartie >= 10);
            zoneActions.getChildren().add(creerBouton(
                    finSerie ? "Nouvelle série (10 parties)" : "Donne suivante (" + (numeroPartie + 1) + "/10)", "#f1c40f",
                    () -> {
                        if (finSerie) reinitialiserTableauScores();
                        donneurIndex = (donneurIndex + 1) % 3;
                        demarrerNouvelleDonne();
                    }));
        }
    }

    private void rafraichirMainEtAdversaires() {
        labelEst.setText(formatInfoAdversaire(joueurs.get(1)));
        labelOuest.setText(formatInfoAdversaire(joueurs.get(2)));

        zoneMainJoueur.getChildren().clear();
        List<Carte> main = joueurs.get(0).getMain();
        zoneMainJoueur.setSpacing(main.size() > 24 ? -37 : -28);

        boolean tourJeu = (phase == Phase.JEU && !verrouInteraction && !affichageDernierPliActif
                && joueurs.get(joueurCourantIndex).estHumain());
        boolean modeInteractif = tourJeu || (phase == Phase.ECART);
        List<Carte> jouables = tourJeu ? ReglesTarot.getCartesJouables(main, pliEnCours) : List.of();
        List<Carte> mainRestanteEcart = new ArrayList<>(main);
        mainRestanteEcart.removeAll(ecartSelectionne);

        Couleur couleurPrec = null;
        for (Carte c : main) {
            boolean sel = ecartSelectionne.contains(c);
            boolean active = (tourJeu && jouables.contains(c))
                    || (phase == Phase.ECART && (sel || (ecartSelectionne.size() < 6 && ReglesTarot.estCarteEcartable(c, mainRestanteEcart))));

            StackPane node = VisuelCarteTarot.creer(c, active, sel, modeInteractif);
            if (couleurPrec != null && c.getCouleur() != couleurPrec) {
                HBox.setMargin(node, new Insets(0, 0, 0, main.size() > 24 ? 12 : 18));
            }
            couleurPrec = c.getCouleur();

            if (active) node.setOnMouseClicked(e -> gererClicCarteHumain(c, node));
            zoneMainJoueur.getChildren().add(node);
        }
    }

    private void rafraichirAvanceePrise() {
        boolean afficher = (phase == Phase.ECART || phase == Phase.JEU || phase == Phase.FIN_DONNE) && preneur != null;
        definirVisible(barreAvanceePrise, afficher);
        if (!afficher) return;

        if (phase == Phase.ECART) {
            int pts = ecartSelectionne.stream().mapToInt(Carte::getDemiPoints).sum();
            labelAvanceePrise.setText(String.format("Votre écart en cours : %.1f pts sécurisés (%d/6 cartes)",
                    pts / 2.0, ecartSelectionne.size()));
            barreProgressionPrise.setProgress(Math.min(1.0, pts / 112.0));
            barreProgressionPrise.setStyle("-fx-accent: #f1c40f;");
            return;
        }

        boolean estFin = (phase == Phase.FIN_DONNE);
        int bouts = estFin ? preneur.compterBoutsGagnes() : memoire.getBoutsPreneurPublic();
        int ecartVis = (!estFin && preneur.estHumain() && (contratMax == Contrat.PRISE || contratMax == Contrat.GARDE))
                ? memoire.getDemiPtsEcartPreneur() : 0;
        int demiPts = (estFin ? preneur.calculerDemiPointsGagnes() : memoire.getDemiPtsPreneurPublic() + ecartVis)
                + ajustementExcusePreneur;
        int cibleDemi = switch (bouts) { case 0 -> 112; case 1 -> 102; case 2 -> 82; default -> 72; };
        int diff = demiPts - cibleDemi;

        String cacheInfo = "";
        if (!estFin) {
            if (!preneur.estHumain() && (contratMax == Contrat.PRISE || contratMax == Contrat.GARDE)) cacheInfo = " (+ écart caché)";
            else if (contratMax == Contrat.GARDE_SANS) cacheInfo = " (+ Chien caché)";
            else if (ecartVis > 0) cacheInfo = String.format(" (dont %.1f d'écart)", ecartVis / 2.0);
        }

        String titre = estFin ? "Total final (" + preneur.getNom() + ")"
                : (preneur.estHumain() ? "Votre prise" : "Prise de " + preneur.getNom()) + " (" + contratMax.getNom() + ")";
        String statut = (diff >= 0) ? String.format("Objectif atteint (+%.1f pts) !", diff / 2.0)
                : String.format(estFin ? "Chute de %.1f pts" : "Reste %.1f pts", (-diff) / 2.0);

        String poigneeInfo = (primePoignee > 0) ? "  |  Poignée : +" + primePoignee + " pts" : "";

        labelAvanceePrise.setText(String.format("%s : %.1f / %.0f pts%s  |  %d bout(s)  |  %s%s",
                titre, demiPts / 2.0, cibleDemi / 2.0, cacheInfo, bouts, statut, poigneeInfo));
        barreProgressionPrise.setProgress(Math.min(1.0, (double) demiPts / cibleDemi));
        barreProgressionPrise.setStyle("-fx-accent: " + (diff >= 0 ? "#2ecc71" : (estFin ? "#e74c3c" : "#f39c12")) + ";");
    }

    private void gererClicCarteHumain(Carte c, StackPane carteNode) {
        if (verrouInteraction) return;
        if (phase == Phase.ECART) {
            if (ecartSelectionne.contains(c)) {
                ecartSelectionne.remove(c);
                if (c.getCouleur() != Couleur.ATOUT) ecartSelectionne.removeIf(card -> card.getCouleur() == Couleur.ATOUT);
            } else if (ecartSelectionne.size() < 6) {
                ecartSelectionne.add(c);
            }
            rafraichirUI();
        } else if (phase == Phase.JEU && joueurs.get(joueurCourantIndex).estHumain()) {
            verrouInteraction = true;
            aVerifiePoignee[0] = true;
            final int idDonne = idDonneActuelle;
            animerCarteVersTapis(carteNode, slotSud, c, true, () -> {
                if (idDonne != idDonneActuelle || phase != Phase.JEU) return;
                joueurs.get(0).getMain().remove(c);
                enregistrerCarteJouee(joueurs.get(0), c);
                traiterTourJeu();
            });
        }
    }

    // =========================================================================
    // 4. ANIMATIONS & UTILITAIRES
    // =========================================================================
    private void animerPaquetDistribution(Node arrivee, int cibleIndex, int nbCartes, Runnable auRendu) {
        Point2D pDep = centreDansCoucheAnimation(tasPioche);
        Point2D pArr = centreDansCoucheAnimation(arrivee);

        StackPane paquet = new StackPane();
        double w = VisuelCarteTarot.LARGEUR * 0.85, h = VisuelCarteTarot.HAUTEUR * 0.85;
        for (int k = 0; k < nbCartes; k++) {
            StackPane dos = VisuelCarteTarot.creerDos(w, h);
            dos.setTranslateX((k - (nbCartes - 1) / 2.0) * 5);
            dos.setRotate((k - (nbCartes - 1) / 2.0) * 6);
            paquet.getChildren().add(dos);
        }
        paquet.setLayoutX(pDep.getX() - w / 2.0);
        paquet.setLayoutY(pDep.getY() - h / 2.0);
        coucheAnimation.getChildren().add(paquet);

        TranslateTransition tt = new TranslateTransition(Duration.millis(220), paquet);
        tt.setToX(pArr.getX() - pDep.getX());
        tt.setToY(pArr.getY() - pDep.getY());
        tt.setInterpolator(Interpolator.EASE_OUT);

        RotateTransition rt = new RotateTransition(Duration.millis(220), paquet);
        rt.setToAngle(cibleIndex == 1 ? 18 : (cibleIndex == 2 ? -18 : 0));

        ScaleTransition st = new ScaleTransition(Duration.millis(220), paquet);
        double scale = (cibleIndex == 1 || cibleIndex == 2) ? 0.65 : 1.0;
        st.setToX(scale);
        st.setToY(scale);

        ParallelTransition pt = new ParallelTransition(tt, rt, st);
        pt.setOnFinished(e -> { coucheAnimation.getChildren().remove(paquet); auRendu.run(); });
        pt.play();
    }

    private void animerCarteVersTapis(Node source, StackPane slotCible, Carte carte, boolean masquerSource, Runnable apresArrivee) {
        Point2D pDep = centreDansCoucheAnimation(source);
        Point2D pArr = centreDansCoucheAnimation(slotCible);

        if (masquerSource) {
            source.setOpacity(0);
            source.setMouseTransparent(true);
        }

        StackPane volante = VisuelCarteTarot.creer(carte, false, false, false);
        volante.setLayoutX(pDep.getX() - VisuelCarteTarot.LARGEUR / 2.0);
        volante.setLayoutY(pDep.getY() - VisuelCarteTarot.HAUTEUR / 2.0);
        coucheAnimation.getChildren().add(volante);

        TranslateTransition tt = new TranslateTransition(Duration.millis(220), volante);
        tt.setToX(pArr.getX() - pDep.getX());
        tt.setToY(pArr.getY() - pDep.getY());
        tt.setInterpolator(Interpolator.EASE_OUT);
        tt.setOnFinished(e -> { coucheAnimation.getChildren().remove(volante); apresArrivee.run(); });
        tt.play();
    }

    private Point2D centreDansCoucheAnimation(Node node) {
        Bounds b = node.localToScene(node.getBoundsInLocal());
        return coucheAnimation.sceneToLocal(b.getMinX() + b.getWidth() / 2.0, b.getMinY() + b.getHeight() / 2.0);
    }
    
    private void animerRamassagePli(Joueur gagnant, int idDonne, Runnable apresRamassage) {
        Node cible = (gagnant == joueurs.get(0)) ? zoneMainJoueur
                : ((gagnant == joueurs.get(1)) ? labelEst : labelOuest);
        Point2D pArr = centreDansCoucheAnimation(cible);

        StackPane[] slots = {slotSud, slotEst, slotOuest};
        ParallelTransition pt = new ParallelTransition();

        for (int i = 0; i < 3; i++) {
            Carte c = cartesSurTapis.get(joueurs.get(i));
            if (c == null) continue;

            Point2D pDep = centreDansCoucheAnimation(slots[i]);
            StackPane volante = VisuelCarteTarot.creer(c, false, false, false);
            volante.setLayoutX(pDep.getX() - VisuelCarteTarot.LARGEUR / 2.0);
            volante.setLayoutY(pDep.getY() - VisuelCarteTarot.HAUTEUR / 2.0);
            coucheAnimation.getChildren().add(volante);

            TranslateTransition tt = new TranslateTransition(Duration.millis(260), volante);
            tt.setToX(pArr.getX() - pDep.getX());
            tt.setToY(pArr.getY() - pDep.getY());
            tt.setInterpolator(Interpolator.EASE_IN);

            ScaleTransition st = new ScaleTransition(Duration.millis(260), volante);
            st.setToX(0.55);
            st.setToY(0.55);

            FadeTransition ft = new FadeTransition(Duration.millis(260), volante);
            ft.setToValue(0.2);

            pt.getChildren().add(new ParallelTransition(tt, st, ft));
        }

        cartesSurTapis.clear();
        for (StackPane s : slots) s.getChildren().clear();

        pt.setOnFinished(e -> {
            coucheAnimation.getChildren().clear();
            if (idDonne == idDonneActuelle) apresRamassage.run();
        });
        pt.play();
    }

    private void mettreAJourLigneTableau(int ligne, int[] deltas, int preneurIdx) {
        for (int col = 0; col < 3; col++) {
            int val = deltas[col];
            Label cell = cellulesTableau[ligne][col];
            cell.setText(String.format("%+d%s", val, (col == preneurIdx) ? "*" : ""));
            cell.setTextFill(couleurScore(val));
            cell.setFont(Font.font("System", col == preneurIdx ? FontWeight.BOLD : FontWeight.NORMAL, 12));
            String fond = (col == preneurIdx) ? "rgba(241,196,15,0.16)" : "rgba(255,255,255,0.07)";
            cell.setStyle("-fx-background-color: " + fond + "; -fx-padding: 3 4; -fx-background-radius: 3;");

            int tot = scoresTotaux[col];
            cellulesTotal[col].setText(tot == 0 ? "0" : String.format("%+d", tot));
            cellulesTotal[col].setTextFill(couleurScore(tot));
        }
    }

    private void reinitialiserTableauScores() {
        numeroPartie = 0;
        Arrays.fill(scoresTotaux, 0);
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 3; col++) {
                Label cell = cellulesTableau[row][col];
                cell.setText("-");
                cell.setTextFill(Color.web("#bdc3c7"));
                cell.setFont(Font.font("System", 12));
                cell.setStyle("-fx-background-color: rgba(255,255,255,0.05); -fx-padding: 3 4; -fx-background-radius: 3;");
            }
        }
        for (Label tot : cellulesTotal) { tot.setText("0"); tot.setTextFill(Color.WHITE); }
    }

    private String determinerVainqueurSerie() {
        String[] noms = {"Sud (Vous)", "Est (IA)", "Ouest (IA)"};
        int max = Math.max(scoresTotaux[0], Math.max(scoresTotaux[1], scoresTotaux[2]));
        List<String> gagnants = new ArrayList<>();
        for (int i = 0; i < 3; i++) if (scoresTotaux[i] == max) gagnants.add(noms[i]);
        return "Vainqueur : " + String.join(" & ", gagnants) + " (" + String.format("%+d", max) + " pts)";
    }

    private void afficherCarteSlot(StackPane slot, Carte c) {
        slot.getChildren().clear();
        if (c != null) slot.getChildren().add(VisuelCarteTarot.creer(c, false, false, false));
    }

    private VBox creerSlotAvecNom(String nom, StackPane slot) {
        slot.setPrefSize(VisuelCarteTarot.LARGEUR + 6, VisuelCarteTarot.HAUTEUR + 6);
        slot.setStyle("-fx-border-color: rgba(255,255,255,0.25); -fx-border-radius: 8; -fx-border-style: dashed;");
        return envelopperAvecLabel(slot, new Label(nom), Color.LIGHTGRAY);
    }

    private VBox envelopperAvecLabel(Node n, Label lbl, Color couleur) {
        lbl.setTextFill(couleur);
        lbl.setFont(Font.font(12));
        VBox box = new VBox(4, n, lbl);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private Label creerCelluleTableau(String texte, Color couleur, boolean gras, String style) {
        Label l = new Label(texte);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER);
        l.setTextFill(couleur);
        l.setFont(Font.font("System", gras ? FontWeight.BOLD : FontWeight.NORMAL, 12));
        if (!style.isEmpty()) l.setStyle(style);
        return l;
    }

    private Button creerBouton(String texte, String couleurFond, Runnable action) {
        Button btn = new Button(texte);
        btn.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-background-color: " + couleurFond
                + "; -fx-padding: 8 16; -fx-cursor: hand;");
        btn.setOnAction(e -> action.run());
        return btn;
    }

    private void definirVisible(Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
    }

    private Color couleurScore(int val) {
        return val > 0 ? Color.web("#2ecc71") : (val < 0 ? Color.web("#ec7063") : Color.WHITE);
    }

    private String formatInfoAdversaire(Joueur j) {
        return j.getNom() + (j == preneur ? " [PRENEUR]" : "") + " — " + j.getMain().size() + " cartes";
    }

    private void pauseSurDonne(int millis, int idDonne, Runnable action) {
        PauseTransition pause = new PauseTransition(Duration.millis(millis));
        pause.setOnFinished(e -> { if (idDonne == idDonneActuelle) action.run(); });
        pause.play();
    }

    public static void main(String[] args) {
        launch(args);
    }
}