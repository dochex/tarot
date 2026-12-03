package tarot;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class VisuelCarteTarot {

    public static final double LARGEUR = 68;
    public static final double HAUTEUR = 124;

    private static final Map<String, Image> CACHE_IMAGES = new HashMap<>();

    public static StackPane creer(Carte c, boolean active, boolean selectionnee, boolean modeInteractif) {
        StackPane root = new StackPane();
        root.setPrefSize(LARGEUR, HAUTEUR);
        root.setMinSize(LARGEUR, HAUTEUR);
        root.setMaxSize(LARGEUR, HAUTEUR);

        // 1. Si l'utilisateur a mis de vraies images dans un dossier "cartes/", on les utilise
     // Dans la méthode creer(...) : remplacez le bloc if (imgReelle != null) par :
        Image imgReelle = chargerImageLocale(c);
        if (imgReelle != null) {
            ImageView iv = new ImageView(imgReelle);
            iv.setFitWidth(LARGEUR - 4);
            iv.setFitHeight(HAUTEUR - 4);
            iv.setPreserveRatio(true);
            iv.setSmooth(true);

            Rectangle clip = new Rectangle(LARGEUR - 4, HAUTEUR - 4);
            clip.setArcWidth(8);
            clip.setArcHeight(8);
            iv.setClip(clip);

            String bordure = selectionnee ? "#f1c40f" : "#2c3e50";
            root.setStyle(String.format(
                    "-fx-background-color: white; -fx-background-radius: 6; -fx-border-color: %s; -fx-border-radius: 6; -fx-border-width: %d;",
                    bordure, selectionnee ? 3 : 1));
            root.getChildren().add(iv);
        } else {
            // 2. Sinon, rendu vectoriel style "Tarot Nouveau"
            //construireRenduTarot(root, c, selectionnee);
        }

        // Gestion du survol et de la sélection
        if (selectionnee) {
            root.setTranslateY(-20);
        }
        if (modeInteractif && !active) {
            root.setOpacity(0.55);
        } else if (active) {
            root.setStyle(root.getStyle() + "-fx-cursor: hand;");
            root.setOnMouseEntered(e -> root.setTranslateY(selectionnee ? -24 : -14));
            root.setOnMouseExited(e -> root.setTranslateY(selectionnee ? -20 : 0));
        }

        return root;
    }
    
    public static StackPane creerDos(double largeur, double hauteur) {
        StackPane root = new StackPane();
        root.setPrefSize(largeur, hauteur);
        root.setMinSize(largeur, hauteur);
        root.setMaxSize(largeur, hauteur);
        Image imgDos = chargerImageDos();
        if (imgDos != null) {
            ImageView iv = new ImageView(imgDos);
            iv.setFitWidth(largeur - 4);
            iv.setFitHeight(hauteur - 4);
            iv.setPreserveRatio(true);
            iv.setSmooth(true);
            Rectangle clip = new Rectangle(largeur - 4, hauteur - 4);
            clip.setArcWidth(8);
            clip.setArcHeight(8);
            iv.setClip(clip);
            root.setStyle("-fx-background-color: white; -fx-background-radius: 6; -fx-border-color: #2c3e50; -fx-border-radius: 6; -fx-border-width: 1;");
            root.getChildren().add(iv);
        } else {
            root.setStyle("-fx-background-color: #1b3b5f; -fx-background-radius: 6; -fx-border-color: #f4f6f7; -fx-border-radius: 6; -fx-border-width: 2;");
            Region motif = new Region();
            motif.setMaxSize(largeur - 12, hauteur - 12);
            motif.setStyle("-fx-border-color: #d4ac0d; -fx-border-width: 1; -fx-border-radius: 3; "
                    + "-fx-background-color: repeating-linear-gradient(45deg, rgba(212,172,13,0.18) 0px, rgba(212,172,13,0.18) 4px, transparent 4px, transparent 8px);");
            root.getChildren().add(motif);
        }
        return root;
    }

    private static Image chargerImageDos() {
        if (CACHE_IMAGES.containsKey("DOS")) {
            return CACHE_IMAGES.get("DOS");
        }
        for (String base : new String[]{"dos", "dos"}) {
            for (String ext : new String[]{".png", ".jpg", ".jpeg"}) {
                var res = VisuelCarteTarot.class.getResource("/cartes/" + base + ext);
                if (res != null) {
                    Image img = new Image(res.toExternalForm());
                    CACHE_IMAGES.put("DOS", img);
                    return img;
                }
                File f = new File("cartes", base + ext);
                if (f.exists()) {
                	Image img = new Image(f.toURI().toString());
                    return img;
                }
            }
        }
        CACHE_IMAGES.put("DOS", null);
        return null;
    }

   /* private static void construireRenduTarot(StackPane root, Carte c, boolean selectionnee) {
        String fond;
        String bordure = selectionnee ? "#f1c40f" : (c.estBout() ? "#d4ac0d" : "#7f8c8d");
        int epaisseur = selectionnee ? 3 : (c.estBout() ? 2 : 1);
        if (c.getCouleur() == Couleur.EXCUSE) {
            fond = "#f4ecf7";
        } else if (c.getCouleur() == Couleur.ATOUT) {
            fond = c.estBout() ? "#fef5e7" : "#eaf2f8";
        } else {
            fond = "#fdfefe";
        }
        root.setStyle(String.format(
                "-fx-background-color: %s; -fx-background-radius: 6; -fx-border-color: %s; -fx-border-radius: 6; -fx-border-width: %d;",
                fond, bordure, epaisseur));
        String couleurHex = determinerCouleurHex(c);
        String symbole = determinerSymbole(c);
        String indice = determinerIndice(c);
        // Coins haut-gauche et bas-droit (inversé à 180°)
        VBox coinHaut = creerCoin(indice, symbole, couleurHex, false);
        VBox coinBas = creerCoin(indice, symbole, couleurHex, true);
        StackPane.setAlignment(coinHaut, Pos.TOP_LEFT);
        StackPane.setAlignment(coinBas, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(coinHaut, new Insets(3, 0, 0, 3));
        StackPane.setMargin(coinBas, new Insets(0, 3, 3, 0));
        // Contenu central
        Node centre = creerCentre(c, couleurHex, symbole);
        StackPane.setAlignment(centre, Pos.CENTER);

        root.getChildren().addAll(centre, coinHaut, coinBas);
    }*/

   /* private static VBox creerCoin(String indice, String symbole, String couleurHex, boolean inverse) {
        VBox box = new VBox(-2);
        box.setAlignment(Pos.CENTER);
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        box.setMouseTransparent(true);
        Label lblVal = new Label(indice);
        lblVal.setTextFill(Color.web(couleurHex));
        lblVal.setFont(Font.font("System", FontWeight.BOLD, 11));
        Label lblSym = new Label(symbole);
        lblSym.setTextFill(Color.web(couleurHex));
        lblSym.setFont(Font.font("System", FontWeight.BOLD, 10));
        box.getChildren().addAll(lblVal, lblSym);
        if (inverse) box.setRotate(180);
        return box;
    }

    private static Node creerCentre(Carte c, String couleurHex, String symbole) {
        // 1. L'Excuse
        if (c.getCouleur() == Couleur.EXCUSE) {
            VBox box = creerCadreCentral("#8e44ad", "#f9ebea");
            Label icon = new Label("★");
            icon.setTextFill(Color.web("#8e44ad"));
            icon.setFont(Font.font(22));
            Label txt = new Label("EXCUSE");
            txt.setTextFill(Color.web("#6c3483"));
            txt.setFont(Font.font("System", FontWeight.BOLD, 8));
            box.getChildren().addAll(icon, txt);
            return box;
        }

        // 2. Les 21 Atouts
        if (c.getCouleur() == Couleur.ATOUT) {
            String bord = c.estBout() ? "#b7950b" : "#2471a3";
            String fond = c.estBout() ? "#fcf3cf" : "#d4e6f1";
            VBox box = creerCadreCentral(bord, fond);

            Label num = new Label(String.valueOf(c.getValeur()));
            num.setTextFill(Color.web(c.estBout() ? "#7d6608" : "#154360"));
            num.setFont(Font.font("Serif", FontWeight.BOLD, 20));

            String sousTitre = (c.getValeur() == 1) ? "PETIT" : (c.getValeur() == 21 ? "MONDE" : "ATOUT");
            Label lbl = new Label(sousTitre);
            lbl.setTextFill(Color.web(c.estBout() ? "#7d6608" : "#1f618d"));
            lbl.setFont(Font.font("System", FontWeight.BOLD, 7));

            box.getChildren().addAll(num, lbl);
            return box;
        }

        // 3. Figures (Valet, Cavalier, Dame, Roi)
        if (c.getValeur() >= 11) {
            String fondFig = (c.getCouleur() == Couleur.COEUR || c.getCouleur() == Couleur.CARREAU) ? "#fdedec" : "#ebedef";
            VBox box = creerCadreCentral(couleurHex, fondFig);

            String couronne = switch (c.getValeur()) {
                case 14 -> "♔";
                case 13 -> "♕";
                case 12 -> "♘";
                default -> "♗";
            };
            String nom = switch (c.getValeur()) {
                case 14 -> "ROI";
                case 13 -> "DAME";
                case 12 -> "CAVAL.";
                default -> "VALET";
            };

            Label lblIcon = new Label(couronne);
            lblIcon.setTextFill(Color.web(couleurHex));
            lblIcon.setFont(Font.font(20));

            Label lblNom = new Label(nom);
            lblNom.setTextFill(Color.web(couleurHex));
            lblNom.setFont(Font.font("System", FontWeight.BOLD, 7.5));

            box.getChildren().addAll(lblIcon, lblNom);
            return box;
        }

        // 4. Cartes numériques de 1 à 10 : vrais emplacements de points
        return creerMotifPoints(c.getValeur(), symbole, couleurHex);
    }

    private static VBox creerCadreCentral(String couleurBord, String couleurFond) {
        VBox box = new VBox(2);
        box.setPrefSize(40, 72);
        box.setMaxSize(40, 72);
        box.setAlignment(Pos.CENTER);
        box.setMouseTransparent(true);
        box.setStyle(String.format(
                "-fx-background-color: %s; -fx-border-color: %s; -fx-border-width: 1; -fx-background-radius: 4; -fx-border-radius: 4;",
                couleurFond, couleurBord));
        return box;
    }

    private static Pane creerMotifPoints(int valeur, String symbole, String couleurHex) {
        double w = 38, h = 74;
        Pane pane = new Pane();
        pane.setPrefSize(w, h);
        pane.setMaxSize(w, h);
        pane.setMouseTransparent(true);

        if (valeur == 1) {
            Label as = new Label(symbole);
            as.setTextFill(Color.web(couleurHex));
            as.setFont(Font.font(26));
            as.setLayoutX(w / 2 - 11);
            as.setLayoutY(h / 2 - 19);
            pane.getChildren().add(as);
            return pane;
        }

        double[][] coords = switch (valeur) {
            case 2 -> new double[][]{{0.5, 0.16}, {0.5, 0.84}};
            case 3 -> new double[][]{{0.5, 0.15}, {0.5, 0.50}, {0.5, 0.85}};
            case 4 -> new double[][]{{0.22, 0.16}, {0.78, 0.16}, {0.22, 0.84}, {0.78, 0.84}};
            case 5 -> new double[][]{{0.22, 0.16}, {0.78, 0.16}, {0.5, 0.50}, {0.22, 0.84}, {0.78, 0.84}};
            case 6 -> new double[][]{{0.22, 0.15}, {0.78, 0.15}, {0.22, 0.50}, {0.78, 0.50}, {0.22, 0.85}, {0.78, 0.85}};
            case 7 -> new double[][]{{0.22, 0.15}, {0.78, 0.15}, {0.5, 0.32}, {0.22, 0.50}, {0.78, 0.50}, {0.22, 0.85}, {0.78, 0.85}};
            case 8 -> new double[][]{{0.22, 0.15}, {0.78, 0.15}, {0.5, 0.32}, {0.22, 0.50}, {0.78, 0.50}, {0.5, 0.68}, {0.22, 0.85}, {0.78, 0.85}};
            case 9 -> new double[][]{{0.22, 0.12}, {0.78, 0.12}, {0.22, 0.37}, {0.78, 0.37}, {0.5, 0.50}, {0.22, 0.63}, {0.78, 0.63}, {0.22, 0.88}, {0.78, 0.88}};
            case 10 -> new double[][]{{0.22, 0.12}, {0.78, 0.12}, {0.5, 0.24}, {0.22, 0.37}, {0.78, 0.37}, {0.22, 0.63}, {0.78, 0.63}, {0.5, 0.76}, {0.22, 0.88}, {0.78, 0.88}};
            default -> new double[][]{};
        };

        for (double[] pt : coords) {
            Label pip = new Label(symbole);
            pip.setTextFill(Color.web(couleurHex));
            pip.setFont(Font.font(11));
            pip.setLayoutX(pt[0] * w - 4);
            pip.setLayoutY(pt[1] * h - 8);
            if (pt[1] > 0.55) pip.setRotate(180);
            pane.getChildren().add(pip);
        }
        return pane;
    }

    private static String determinerCouleurHex(Carte c) {
        if (c.getCouleur() == Couleur.EXCUSE) return "#6c3483";
        if (c.getCouleur() == Couleur.ATOUT) return c.estBout() ? "#9a7d0a" : "#1a5276";
        return (c.getCouleur() == Couleur.COEUR || c.getCouleur() == Couleur.CARREAU) ? "#c0392b" : "#1c2833";
    }

    private static String determinerSymbole(Carte c) {
        return switch (c.getCouleur()) {
            case TREFLE -> "♣";
            case CARREAU -> "♦";
            case COEUR -> "♥";
            case PIQUE -> "♠";
            case ATOUT -> "◆";
            case EXCUSE -> "★";
        };
    }

    private static String determinerIndice(Carte c) {
        if (c.getCouleur() == Couleur.EXCUSE) return "EX";
        if (c.getCouleur() == Couleur.ATOUT) return String.valueOf(c.getValeur());
        return switch (c.getValeur()) {
            case 11 -> "V";
            case 12 -> "C";
            case 13 -> "D";
            case 14 -> "R";
            default -> String.valueOf(c.getValeur());
        };
    }*/

    private static Image chargerImageLocale(Carte c) {
        String nomJeuxCartes = convertirNomJeuxCartes(c);
        String nomSimple = switch (c.getCouleur()) {
            case EXCUSE -> "excuse";
            case ATOUT -> "atout_" + c.getValeur();
            default -> c.getCouleur().name().toLowerCase() + "_" + c.getValeur();
        };

        if (CACHE_IMAGES.containsKey(nomJeuxCartes)) {
            return CACHE_IMAGES.get(nomJeuxCartes);
        }

        // Cherche d'abord les fichiers CaJ-TaroTv1-*.png, puis le format simple en secours
        for (String base : new String[]{nomJeuxCartes, nomSimple}) {
            for (String ext : new String[]{".png", ".jpg", ".jpeg"}) {
                var res = VisuelCarteTarot.class.getResource("/cartes/" + base + ext);
                if (res != null) {
                    Image img = new Image(res.toExternalForm());
                    CACHE_IMAGES.put(nomJeuxCartes, img);
                    return img;
                }
                File f = new File("cartes", base + ext);
                if (f.exists()) {
                    Image img = new Image(f.toURI().toString());
                    CACHE_IMAGES.put(nomJeuxCartes, img);
                    return img;
                }
            }
        }
        CACHE_IMAGES.put(nomJeuxCartes, null);
        return null;
    }

    private static String convertirNomJeuxCartes(Carte c) {
        if (c.getCouleur() == Couleur.EXCUSE) return "CaJ-TaroTv1-Exc";
        if (c.getCouleur() == Couleur.ATOUT) return "CaJ-TaroTv1-" + c.getValeur() + "AT";

        String lettreCouleur = switch (c.getCouleur()) {
            case TREFLE -> "T";
            case CARREAU -> "K";
            case COEUR -> "C";
            case PIQUE -> "P";
            default -> "";
        };
        String val = switch (c.getValeur()) {
            case 1 -> "A";
            case 11 -> "V";
            case 12 -> "C";
            case 13 -> "D";
            case 14 -> "R";
            default -> String.valueOf(c.getValeur());
        };
        return "CaJ-TaroTv1-" + val + lettreCouleur;
    }
}
