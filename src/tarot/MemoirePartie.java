package tarot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MemoirePartie {
    private final List<Joueur> joueurs;
    private int preneurIdx = -1;
    private Contrat contrat = Contrat.PASSE;

    private final boolean[] dejaJouee = new boolean[78];
    private final boolean[][] coupe = new boolean[3][5];
    private final int[] maxAtoutPossible = new int[3];
    private final boolean[] connueChezPreneur = new boolean[78];
    private final List<Carte> ecartPreneur = new ArrayList<>();

    private int numPli = 1;
    private int demiPtsPreneurPublic = 0;
    private int boutsPreneurPublic = 0;
    private int ajustementExcusePreneur = 0;
    private int nbPlisPreneur = 0;
    private int nbPlisDefense = 0;
    private final boolean[][] connueChezJoueur = new boolean[3][78];
    private int primePoignee = 0;

    public MemoirePartie(List<Joueur> joueurs) {
        this.joueurs = joueurs;
        reinitialiser();
    }

    public void reinitialiser() {
        preneurIdx = -1;
        contrat = Contrat.PASSE;
        Arrays.fill(dejaJouee, false);
        for (boolean[] row : coupe) Arrays.fill(row, false);
        Arrays.fill(maxAtoutPossible, 21);
        Arrays.fill(connueChezPreneur, false);
        ecartPreneur.clear();
        numPli = 1;
        demiPtsPreneurPublic = 0;
        boutsPreneurPublic = 0;
        ajustementExcusePreneur = 0;
        nbPlisPreneur = 0;
        nbPlisDefense = 0;
        for (boolean[] row : connueChezJoueur) Arrays.fill(row, false);
        primePoignee = 0;
    }

    public int getDemiPtsPreneurPublic() { return demiPtsPreneurPublic; }
    public int getBoutsPreneurPublic() { return boutsPreneurPublic; }
    public int getDemiPtsEcartPreneur() { return ecartPreneur.stream().mapToInt(Carte::getDemiPoints).sum(); }

    public void enregistrerContratEtChien(Joueur preneur, Contrat contrat, List<Carte> chienPublic) {
        this.preneurIdx = joueurs.indexOf(preneur);
        this.contrat = contrat;
        if (contrat == Contrat.PRISE || contrat == Contrat.GARDE) {
            for (Carte c : chienPublic) {
                if (c.estBout() || (c.getCouleur() != Couleur.ATOUT && c.getValeur() == 14)) {
                	connueChezJoueur[preneurIdx][TarotIA.toId(c)] = true;
                }
            }
        }
    }

    public void enregistrerEcartPreneur(List<Carte> ecart) {
        ecartPreneur.clear();
        ecartPreneur.addAll(ecart);
    }

    public void enregistrerCoup(Joueur j, Carte carte, List<Carte> pliAvant) {
        int pIdx = joueurs.indexOf(j);
        int id = TarotIA.toId(carte);
        dejaJouee[id] = true;
        for (int p = 0; p < 3; p++) connueChezJoueur[p][id] = false;

        int colDem = -1, maxAtout = 0;
        for (Carte c : pliAvant) {
            int cid = TarotIA.toId(c);
            if (TarotIA.CARD_COL[cid] != 5 && colDem == -1) colDem = TarotIA.CARD_COL[cid];
            if (TarotIA.CARD_COL[cid] == 4 && TarotIA.CARD_VAL[cid] > maxAtout) maxAtout = TarotIA.CARD_VAL[cid];
        }

        int colJouee = TarotIA.CARD_COL[id];
        if (colDem == -1 || colJouee == 5) return;

        if (colDem < 4 && colJouee != colDem) {
            coupe[pIdx][colDem] = true;
        }
        if (colDem == 4 || colJouee != colDem) {
            if (colJouee != 4) {
                coupe[pIdx][4] = true;
                maxAtoutPossible[pIdx] = 0;
            } else if (TarotIA.CARD_VAL[id] < maxAtout) {
                maxAtoutPossible[pIdx] = Math.min(maxAtoutPossible[pIdx], maxAtout - 1);
            }
        }
    }
    
    public void enregistrerPoignee(Joueur j, List<Carte> cartesMontrees, int prime) {
        int pIdx = joueurs.indexOf(j);
        for (Carte c : cartesMontrees) {
            connueChezJoueur[pIdx][TarotIA.toId(c)] = true;
        }
        this.primePoignee += prime;
    }

    public void enregistrerFinPli(List<Carte> pli, List<Joueur> ordre, Joueur gagnant,
                                  Joueur joueurExcuse, int ajustExcuse, boolean gagnantEstPreneur) {
        if (gagnantEstPreneur) nbPlisPreneur++; else nbPlisDefense++;
        this.ajustementExcusePreneur = ajustExcuse;

        for (Carte c : pli) {
            if (c.getCouleur() == Couleur.EXCUSE && numPli < 24) {
                if (joueurExcuse == joueurs.get(preneurIdx)) {
                    demiPtsPreneurPublic += c.getDemiPoints();
                    boutsPreneurPublic++;
                }
            } else if (gagnantEstPreneur) {
                demiPtsPreneurPublic += c.getDemiPoints();
                if (c.estBout()) boutsPreneurPublic++;
            }
        }
        numPli++;
    }

    public SnapshotPartie creerSnapshot(Joueur moi, List<Carte> pliEnCours, List<Joueur> ordrePli) {
        int moiIdx = joueurs.indexOf(moi);
        int[] taillesMains = new int[3];
        for (int i = 0; i < 3; i++) taillesMains[i] = joueurs.get(i).getMain().size();

        int[] pliIds = new int[pliEnCours.size()];
        int[] pliPlayers = new int[pliEnCours.size()];
        for (int i = 0; i < pliEnCours.size(); i++) {
            pliIds[i] = TarotIA.toId(pliEnCours.get(i));
            pliPlayers[i] = joueurs.indexOf(ordrePli.get(i));
        }

        return new SnapshotPartie(
                moiIdx, preneurIdx, contrat, new ArrayList<>(moi.getMain()),
                taillesMains, pliIds, pliPlayers, dejaJouee.clone(),
                new boolean[][]{coupe[0].clone(), coupe[1].clone(), coupe[2].clone()},
                maxAtoutPossible.clone(), 
                new boolean[][]{connueChezJoueur[0].clone(), connueChezJoueur[1].clone(), connueChezJoueur[2].clone()},
                (moiIdx == preneurIdx) ? new ArrayList<>(ecartPreneur) : List.of(),
                numPli, demiPtsPreneurPublic, boutsPreneurPublic,
                ajustementExcusePreneur, nbPlisPreneur, nbPlisDefense, primePoignee
        );
    }
}