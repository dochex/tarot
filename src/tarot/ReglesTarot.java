package tarot;

import java.util.ArrayList;
import java.util.List;

public class ReglesTarot {
	
	public enum TypePoignee {
        SIMPLE(13, 20, "Simple Poignée"),
        DOUBLE(15, 30, "Double Poignée"),
        TRIPLE(18, 40, "Triple Poignée");

        private final int nbCartes;
        private final int prime;
        private final String nom;

        TypePoignee(int nbCartes, int prime, String nom) {
            this.nbCartes = nbCartes;
            this.prime = prime;
            this.nom = nom;
        }

        public int getNbCartes() { return nbCartes; }
        public int getPrime() { return prime; }
        public String getNom() { return nom; }
    }

    public static List<TypePoignee> getPoigneesPossibles3Joueurs(List<Carte> main) {
        int nbAtouts = (int) main.stream().filter(c -> c.getCouleur() == Couleur.ATOUT).count();
        boolean aExcuse = main.stream().anyMatch(c -> c.getCouleur() == Couleur.EXCUSE);

        List<TypePoignee> possibles = new ArrayList<>();
        for (TypePoignee t : TypePoignee.values()) {
            if (nbAtouts >= t.nbCartes || (aExcuse && nbAtouts == t.nbCartes - 1)) {
                possibles.add(t);
            }
        }
        return possibles;
    }

    public static List<Carte> selectionnerCartesPoignee(List<Carte> main, TypePoignee type) {
        List<Carte> atouts = main.stream()
                .filter(c -> c.getCouleur() == Couleur.ATOUT)
                .sorted()
                .toList();

        List<Carte> selection = new ArrayList<>();
        if (atouts.size() >= type.nbCartes) {
            // S'il y a des atouts en surplus, on montre les plus petits pour cacher les plus gros
            selection.addAll(atouts.subList(0, type.nbCartes));
        } else {
            selection.addAll(atouts);
            main.stream().filter(c -> c.getCouleur() == Couleur.EXCUSE).findFirst().ifPresent(selection::add);
        }
        return selection;
    }

    public static int calculerScorePreneur(Contrat contrat, int nbBoutsPreneur, int demiPointsPreneur,
                                           Boolean petitAuBoutPourPreneur, int nbJoueurs) {
        return calculerScorePreneur(contrat, nbBoutsPreneur, demiPointsPreneur, petitAuBoutPourPreneur, nbJoueurs, 0);
    }

    public static int calculerScorePreneur(Contrat contrat, int nbBoutsPreneur, int demiPointsPreneur,
                                           Boolean petitAuBoutPourPreneur, int nbJoueurs, int primePoignees) {
        int cibleDemiPoints = switch (nbBoutsPreneur) {
            case 0 -> 112;
            case 1 -> 102;
            case 2 -> 82;
            case 3 -> 72;
            default -> throw new IllegalArgumentException("Nombre de bouts invalide");
        };

        boolean contratGagne = demiPointsPreneur >= cibleDemiPoints;
        int demiPointsArrondis = demiPointsPreneur;
        if (demiPointsArrondis % 2 != 0) {
            demiPointsArrondis += contratGagne ? 1 : -1;
        }

        int ecart = Math.abs(demiPointsArrondis - cibleDemiPoints) / 2;
        int scoreDonne = (25 + ecart) * contrat.getMultiplicateur();
        if (!contratGagne) {
            scoreDonne = -scoreDonne;
        }

        if (petitAuBoutPourPreneur != null) {
            int prime = 10 * contrat.getMultiplicateur();
            scoreDonne += petitAuBoutPourPreneur ? prime : -prime;
        }

        // Prime de Poignée : non multipliable, acquise au camp vainqueur de la donne
        if (primePoignees > 0) {
            scoreDonne += contratGagne ? primePoignees : -primePoignees;
        }

        return scoreDonne * (nbJoueurs - 1);
    }

    public static List<Carte> getCartesJouables(List<Carte> main, List<Carte> pliEnCours) {
        // 1. Si c'est la première carte du pli (ou si seule l'Excuse a été jouée avant)
        Couleur couleurDemandee = null;
        int maxAtoutSurTable = 0;

        for (Carte c : pliEnCours) {
            if (c.getCouleur() != Couleur.EXCUSE && couleurDemandee == null) {
                couleurDemandee = c.getCouleur();
            }
            if (c.getCouleur() == Couleur.ATOUT && c.getValeur() > maxAtoutSurTable) {
                maxAtoutSurTable = c.getValeur();
            }
        }
        // Si le pli est vide ou ne contient que l'Excuse, tout est jouable
        if (couleurDemandee == null) {
            return new ArrayList<>(main);
        }
        List<Carte> jouables = new ArrayList<>();
        Carte excuse = main.stream()
                .filter(c -> c.getCouleur() == Couleur.EXCUSE)
                .findFirst().orElse(null);
        // 2. Si la couleur demandée n'est PAS de l'atout
        if (couleurDemandee != Couleur.ATOUT) {
            Couleur finaleCouleur = couleurDemandee;
            List<Carte> memeCouleur = main.stream()
                    .filter(c -> c.getCouleur() == finaleCouleur)
                    .toList();

            if (!memeCouleur.isEmpty()) {
                jouables.addAll(memeCouleur);
            } else {
                // Pas de couleur demandée -> il faut couper (et monter si possible)
                jouables.addAll(filtrerAtoutsJouables(main, maxAtoutSurTable));
            }
        } 
        // 3. Si la couleur demandée EST de l'atout
        else {
            jouables.addAll(filtrerAtoutsJouables(main, maxAtoutSurTable));
        }

        // Si le joueur n'avait ni la couleur ni d'atout, il se défausse de ce qu'il veut
        if (jouables.isEmpty()) {
            jouables.addAll(main);
        } else if (excuse != null && !jouables.contains(excuse)) {
            // L'Excuse est toujours jouable à la place d'une autre carte
            jouables.add(excuse);
        }

        return jouables;
    }

    private static List<Carte> filtrerAtoutsJouables(List<Carte> main, int maxAtoutSurTable) {
        List<Carte> tousLesAtouts = main.stream()
                .filter(c -> c.getCouleur() == Couleur.ATOUT)
                .toList();

        if (tousLesAtouts.isEmpty()) {
            return List.of();
        }

        // Doit monter à l'atout si possible
        List<Carte> atoutsSuperieurs = tousLesAtouts.stream()
                .filter(c -> c.getValeur() > maxAtoutSurTable)
                .toList();

        return atoutsSuperieurs.isEmpty() ? tousLesAtouts : atoutsSuperieurs;
    }
    
 // Vérifie si un joueur a le "Petit sec" (annule la donne)
    public static boolean aPetitSec(List<Carte> main) {
        long nbAtouts = main.stream().filter(c -> c.getCouleur() == Couleur.ATOUT).count();
        boolean aPetit = main.stream().anyMatch(c -> c.getCouleur() == Couleur.ATOUT && c.getValeur() == 1);
        boolean aExcuse = main.stream().anyMatch(c -> c.getCouleur() == Couleur.EXCUSE);
        return nbAtouts == 1 && aPetit && !aExcuse;
    }

    // Vérifie si une carte peut être mise à l'écart (Rois et Bouts interdits, Atouts en dernier recours)
    public static boolean estCarteEcartable(Carte carte, List<Carte> main) {
        if (carte.estBout()) return false;
        if (carte.getCouleur() != Couleur.ATOUT && carte.getValeur() == 14) return false; // Roi

        if (carte.getCouleur() == Couleur.ATOUT) {
            // On ne peut écarter un atout que s'il n'y a plus aucune carte de couleur écartable
            boolean aCouleurEcartable = main.stream()
                    .anyMatch(c -> c.getCouleur() != Couleur.ATOUT && c.getCouleur() != Couleur.EXCUSE && c.getValeur() != 14);
            return !aCouleurEcartable;
        }
        return true;
    }

    // Retourne l'index (0 à 3) dans le pli de la carte gagnante
    public static int determinerIndexGagnantPli(List<Carte> pli) {
        Couleur couleurDemandee = null;
        for (Carte c : pli) {
            if (c.getCouleur() != Couleur.EXCUSE) {
                couleurDemandee = c.getCouleur();
                break;
            }
        }

        int indexGagnant = -1;
        Carte meilleureCarte = null;

        for (int i = 0; i < pli.size(); i++) {
            Carte c = pli.get(i);
            if (c.getCouleur() == Couleur.EXCUSE) continue; // L'Excuse ne gagne jamais un pli normal

            if (indexGagnant == -1) {
                indexGagnant = i;
                meilleureCarte = c;
            } else if (c.getCouleur() == Couleur.ATOUT) {
                if (meilleureCarte.getCouleur() != Couleur.ATOUT || c.getValeur() > meilleureCarte.getValeur()) {
                    indexGagnant = i;
                    meilleureCarte = c;
                }
            } else if (c.getCouleur() == couleurDemandee && meilleureCarte.getCouleur() != Couleur.ATOUT) {
                if (c.getValeur() > meilleureCarte.getValeur()) {
                    indexGagnant = i;
                    meilleureCarte = c;
                }
            }
        }
        return indexGagnant;
    }

    // Calcul du score selon les règles FFT (gère les demi-points et le Petit au bout)
 // Remplacez l'ancienne méthode calculerScorePreneur par celle-ci :
   /* public static int calculerScorePreneur(Contrat contrat, int nbBoutsPreneur, int demiPointsPreneur,
                                           Boolean petitAuBoutPourPreneur, int nbJoueurs) {
        int cibleDemiPoints = switch (nbBoutsPreneur) {
            case 0 -> 112;
            case 1 -> 102;
            case 2 -> 82;
            case 3 -> 72;
            default -> throw new IllegalArgumentException("Nombre de bouts invalide");
        };

        boolean contratGagne = demiPointsPreneur >= cibleDemiPoints;

        int demiPointsArrondis = demiPointsPreneur;
        if (demiPointsArrondis % 2 != 0) {
            demiPointsArrondis += contratGagne ? 1 : -1;
        }

        int ecart = Math.abs(demiPointsArrondis - cibleDemiPoints) / 2;
        int scoreDonne = (25 + ecart) * contrat.getMultiplicateur();
        if (!contratGagne) {
            scoreDonne = -scoreDonne;
        }

        if (petitAuBoutPourPreneur != null) {
            int prime = 10 * contrat.getMultiplicateur();
            scoreDonne += petitAuBoutPourPreneur ? prime : -prime;
        }

        // À 3 joueurs -> * 2 ; à 4 joueurs -> * 3
        return scoreDonne * (nbJoueurs - 1);
    }*/
}
