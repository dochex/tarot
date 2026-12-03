package tarot;

import java.util.List;

import java.util.List;

public record SnapshotPartie(
        int moiIdx,
        int preneurIdx,
        Contrat contrat,
        List<Carte> maMain,
        int[] taillesMains,
        int[] pliIds,
        int[] pliPlayers,
        boolean[] dejaJouee,
        boolean[][] coupe,
        int[] maxAtoutPossible,
        boolean[][] connueChezJoueur,
        List<Carte> ecartConnu,
        int numPli,
        int demiPtsPreneurPublic,
        int boutsPreneurPublic,
        int ajustementExcusePreneur,
        int nbPlisPreneur,
        int nbPlisDefense,
        int primePoignee
) {}
