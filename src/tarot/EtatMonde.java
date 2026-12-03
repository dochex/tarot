package tarot;

import java.util.Arrays;

public class EtatMonde {
    final int preneurIdx, multiplicateur;
    final long[] suits;
    final int[] trumps;
    final int[] pliIds = new int[3];
    final int[] pliPlayers = new int[3];
    int pliSize, joueurCourant, numPli;
    int demiPtsPreneur, boutsPreneur, ajustExcusePreneur;
    int nbPlisPreneur, nbPlisDefense, petitAuBout = 0;
    final int primePoignee;

    public EtatMonde(int preneurIdx, int multiplicateur, long[] suits, int[] trumps,
                     int[] pliInitIds, int[] pliInitPlayers, int joueurCourant, int numPli,
                     int demiPtsPreneur, int boutsPreneur, int ajustExcusePreneur,
                     int nbPlisPreneur, int nbPlisDefense, int primePoignee) {
        this.preneurIdx = preneurIdx;
        this.multiplicateur = multiplicateur;
        this.suits = suits;
        this.trumps = trumps;
        this.pliSize = pliInitIds.length;
        System.arraycopy(pliInitIds, 0, this.pliIds, 0, this.pliSize);
        System.arraycopy(pliInitPlayers, 0, this.pliPlayers, 0, this.pliSize);
        this.joueurCourant = joueurCourant;
        this.numPli = numPli;
        this.demiPtsPreneur = demiPtsPreneur;
        this.boutsPreneur = boutsPreneur;
        this.ajustExcusePreneur = ajustExcusePreneur;
        this.nbPlisPreneur = nbPlisPreneur;
        this.nbPlisDefense = nbPlisDefense;
        this.primePoignee = primePoignee;
    }

    public EtatMonde copier() {
        EtatMonde e = new EtatMonde(
                preneurIdx, multiplicateur, suits.clone(), trumps.clone(),
                Arrays.copyOf(pliIds, pliSize), Arrays.copyOf(pliPlayers, pliSize),
                joueurCourant, numPli, demiPtsPreneur, boutsPreneur,
                ajustExcusePreneur, nbPlisPreneur, nbPlisDefense, primePoignee
        );
        e.petitAuBout = this.petitAuBout;
        return e;
    }

    public boolean estTermine() {
        return numPli > 24;
    }

    public void jouerCoup(int p, int id) {
        if (id < 56) suits[p] &= ~(1L << id);
        else trumps[p] &= ~(1 << (id - 56));
        pliIds[pliSize] = id;
        pliPlayers[pliSize++] = p;
        if (pliSize < 3) joueurCourant = (p + 1) % 3;
        else resoudrePli();
    }

    private void resoudrePli() {
        int[] info = new int[6];
        TarotIA.analyserPli(pliIds, 3, info);
        int gagnant = pliPlayers[info[3] == -1 ? 0 : info[3]];
        boolean petitDansPli = (info[5] & 2) != 0;

        int joueurExcuse = -1;
        for (int i = 0; i < 3; i++) {
            if (pliIds[i] == TarotIA.EXCUSE_ID) joueurExcuse = pliPlayers[i];
        }

        if (numPli == 24 && joueurExcuse != -1) {
            boolean chelem = (joueurExcuse == preneurIdx && nbPlisDefense == 0)
                    || (joueurExcuse != preneurIdx && nbPlisPreneur == 0);
            if (chelem) gagnant = joueurExcuse;
        }

        boolean gagnantPreneur = (gagnant == preneurIdx);
        if (gagnantPreneur) nbPlisPreneur++; else nbPlisDefense++;

        for (int i = 0; i < 3; i++) {
            int id = pliIds[i];
            if (id == TarotIA.EXCUSE_ID && numPli < 24) {
                boolean excPreneur = (joueurExcuse == preneurIdx);
                if (excPreneur) { demiPtsPreneur += 9; boutsPreneur++; }
                if (excPreneur != gagnantPreneur) ajustExcusePreneur += excPreneur ? -1 : 1;
            } else if (gagnantPreneur) {
                demiPtsPreneur += TarotIA.CARD_PTS[id];
                if (TarotIA.CARD_BOUT[id]) boutsPreneur++;
            }
        }

        if (numPli == 24 && petitDansPli) petitAuBout = gagnantPreneur ? 1 : -1;
        numPli++;
        pliSize = 0;
        joueurCourant = gagnant;
    }

    public int calculerScorePreneurExact() {
        int total = demiPtsPreneur + ajustExcusePreneur;
        int cible = switch (boutsPreneur) { case 0 -> 112; case 1 -> 102; case 2 -> 82; default -> 72; };
        boolean gagne = total >= cible;
        if (total % 2 != 0) total += gagne ? 1 : -1;
        int marque = (25 + Math.abs(total - cible) / 2) * multiplicateur;
        if (!gagne) marque = -marque;
        if (petitAuBout != 0) marque += petitAuBout * 10 * multiplicateur;
        if (primePoignee > 0) marque += gagne ? primePoignee : -primePoignee;
        return marque * 2;
    }

    public double evaluerScorePour(int moiIdx) {
        double val = calculerScorePreneurExact() + 0.05 * (demiPtsPreneur + ajustExcusePreneur);
        return (moiIdx == preneurIdx) ? val : -val;
    }
}
