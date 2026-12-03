package tarot;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class TarotIA {

    static final int EXCUSE_ID = 77;
    static final int EXCUSE_BIT = 1 << 21;
    static final int ALL_ATOUTS_MASK = 0x1FFFFF;
    static final long SUIT_MASK = 0x3FFFL;

    static final int[] CARD_COL = new int[78];
    static final int[] CARD_VAL = new int[78];
    static final int[] CARD_PTS = new int[78];
    static final boolean[] CARD_BOUT = new boolean[78];
    static final Carte[] ID_TO_CARTE = new Carte[78];

    static {
        Couleur[] cols = {Couleur.TREFLE, Couleur.CARREAU, Couleur.COEUR, Couleur.PIQUE};
        for (int s = 0; s < 4; s++) {
            for (int v = 1; v <= 14; v++) {
                enregistrerCarteStatic(s * 14 + (v - 1), new Carte(cols[s], v), s, v);
            }
        }
        for (int v = 1; v <= 21; v++) {
            enregistrerCarteStatic(56 + (v - 1), new Carte(Couleur.ATOUT, v), 4, v);
        }
        enregistrerCarteStatic(EXCUSE_ID, new Carte(Couleur.EXCUSE, 0), 5, 0);
    }

    private static void enregistrerCarteStatic(int id, Carte c, int col, int val) {
        ID_TO_CARTE[id] = c;
        CARD_COL[id] = col;
        CARD_VAL[id] = val;
        CARD_PTS[id] = c.getDemiPoints();
        CARD_BOUT[id] = c.estBout();
    }

    public static int toId(Carte c) {
        if (c.getCouleur() == Couleur.EXCUSE) return EXCUSE_ID;
        if (c.getCouleur() == Couleur.ATOUT) return 56 + (c.getValeur() - 1);
        return c.getCouleur().ordinal() * 14 + (c.getValeur() - 1);
    }

    // =========================================================================
    // 1. ENCHÈRES (CALIBRÉES POUR 3 JOUEURS)
    // =========================================================================
    public static Contrat choisirContrat(List<Carte> main, Contrat enchereActuelle) {
        int nbAtouts = 0, grosAtouts = 0;
        boolean a21 = false, aPetit = false, aExcuse = false;
        int[] nbCouleur = new int[4];
        boolean[] aRoi = new boolean[4], aDame = new boolean[4], aCav = new boolean[4];

        for (Carte c : main) {
            if (c.getCouleur() == Couleur.EXCUSE) {
                aExcuse = true;
            } else if (c.getCouleur() == Couleur.ATOUT) {
                nbAtouts++;
                int v = c.getValeur();
                if (v == 21) a21 = true;
                if (v == 1) aPetit = true;
                if (v >= 16 && v <= 20) grosAtouts++;
            } else {
                int s = c.getCouleur().ordinal();
                nbCouleur[s]++;
                if (c.getValeur() == 14) aRoi[s] = true;
                else if (c.getValeur() == 13) aDame[s] = true;
                else if (c.getValeur() == 12) aCav[s] = true;
            }
        }

        double score = (a21 ? 12 : 0) + (aExcuse ? 10 : 0) + grosAtouts * 2.0;
        if (aPetit) {
            score += (nbAtouts >= 9) ? 12 : (nbAtouts >= 7 ? 8 : (nbAtouts >= 5 ? 3 : -3));
        }
        score += (nbAtouts > 6) ? (nbAtouts - 6) * 3.0 : -(6 - nbAtouts) * 2.5;

        for (int s = 0; s < 4; s++) {
            if (aRoi[s]) {
                score += 7 + (aDame[s] ? 4 : 0) + (nbCouleur[s] >= 5 ? 4 : 0);
            } else if (aDame[s] && nbCouleur[s] >= 3) {
                score += 3;
            }
            if (aCav[s] && nbCouleur[s] >= 3) score += 1.5;
            if (nbAtouts >= 7) {
                if (nbCouleur[s] == 0) score += 9;
                else if (nbCouleur[s] == 1 && !aRoi[s]) score += 5;
            }
        }

        Contrat souhait = Contrat.PASSE;
        if (score >= 92) souhait = Contrat.GARDE_CONTRE;
        else if (score >= 76) souhait = Contrat.GARDE_SANS;
        else if (score >= 58) souhait = Contrat.GARDE;
        else if (score >= 44) souhait = Contrat.PRISE;

        return (souhait.ordinal() > enchereActuelle.ordinal()) ? souhait : Contrat.PASSE;
    }

    // =========================================================================
    // 2. ÉCART OPTIMAL (COUPES FRANCHES + POINTS SÉCURISÉS)
    // =========================================================================
    public static List<Carte> faireEcart(List<Carte> main) {
        List<List<Carte>> ecartables = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        boolean[] aRoi = new boolean[4];
        int[] totalCouleur = new int[4];
        List<Carte> atoutsNonBouts = new ArrayList<>();

        for (Carte c : main) {
            if (c.getCouleur() == Couleur.ATOUT) {
                if (!c.estBout()) atoutsNonBouts.add(c);
            } else if (c.getCouleur() != Couleur.EXCUSE) {
                int s = c.getCouleur().ordinal();
                totalCouleur[s]++;
                if (c.getValeur() == 14) aRoi[s] = true;
                else ecartables.get(s).add(c);
            }
        }

        int totalEcartables = ecartables.stream().mapToInt(List::size).sum();
        if (totalEcartables <= 6) {
            List<Carte> ecart = new ArrayList<>();
            ecartables.forEach(ecart::addAll);
            atoutsNonBouts.sort(Comparator.comparingInt(Carte::getValeur));
            while (ecart.size() < 6 && !atoutsNonBouts.isEmpty()) ecart.add(atoutsNonBouts.remove(0));
            main.removeAll(ecart);
            return ecart;
        }

        Comparator<Carte> ordrePoints = Comparator.comparingInt(Carte::getDemiPoints).reversed().thenComparingInt(Carte::getValeur);
        ecartables.forEach(l -> l.sort(ordrePoints));

        double bestScore = Double.NEGATIVE_INFINITY;
        int[] bestRep = new int[4];

        for (int d0 = 0; d0 <= Math.min(6, ecartables.get(0).size()); d0++) {
            for (int d1 = 0; d1 <= Math.min(6 - d0, ecartables.get(1).size()); d1++) {
                for (int d2 = 0; d2 <= Math.min(6 - d0 - d1, ecartables.get(2).size()); d2++) {
                    int d3 = 6 - d0 - d1 - d2;
                    if (d3 > ecartables.get(3).size()) continue;

                    int[] d = {d0, d1, d2, d3};
                    double score = 0;
                    for (int s = 0; s < 4; s++) {
                        int restantes = totalCouleur[s] - d[s];
                        int ptsSauves = ecartables.get(s).subList(0, d[s]).stream().mapToInt(Carte::getDemiPoints).sum();
                        score += ptsSauves * 1.4;
                        if (restantes == 0) score += 18.0;
                        else if (restantes == 1) score += aRoi[s] ? -4.0 : 8.0;
                        else if (aRoi[s]) score += 5.0;
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        bestRep = d;
                    }
                }
            }
        }

        List<Carte> ecartFinal = new ArrayList<>();
        for (int s = 0; s < 4; s++) ecartFinal.addAll(ecartables.get(s).subList(0, bestRep[s]));
        main.removeAll(ecartFinal);
        return ecartFinal;
    }

    // =========================================================================
    // 3. DÉCISION DE JEU : RÈGLES TACTIQUES + PIMC + ALPHA-BÊTA
    // =========================================================================
    public static Carte choisirCarte(SnapshotPartie snap) {
        List<Carte> pliObj = new ArrayList<>(snap.pliIds().length);
        for (int id : snap.pliIds()) pliObj.add(ID_TO_CARTE[id]);
        List<Carte> jouables = ReglesTarot.getCartesJouables(snap.maMain(), pliObj);
        if (jouables.size() == 1) return jouables.get(0);

        // Ne jamais entamer avec l'Excuse avant le 23e pli (hors cas où il ne reste que Petit + Excuse)
        if (snap.pliIds().length == 0 && snap.numPli() < 23 && jouables.size() > 1) {
            List<Carte> sansExcuse = jouables.stream()
                    .filter(c -> c.getCouleur() != Couleur.EXCUSE)
                    .toList();
            boolean seulementPetit = (sansExcuse.size() == 1
                    && sansExcuse.get(0).getCouleur() == Couleur.ATOUT
                    && sansExcuse.get(0).getValeur() == 1);
            if (!seulementPetit && !sansExcuse.isEmpty()) {
                jouables = sansExcuse;
            }
        }

        // Règles tactiques sur le Petit en défense
        if (snap.moiIdx() != snap.preneurIdx() && snap.numPli() < 24) {
            Carte petit = jouables.stream()
                    .filter(c -> c.getCouleur() == Couleur.ATOUT && c.getValeur() == 1)
                    .findFirst().orElse(null);

            if (petit != null) {
                boolean preneurDejaJoue = Arrays.stream(snap.pliPlayers()).anyMatch(p -> p == snap.preneurIdx());
                boolean preneurSansAtout = snap.coupe()[snap.preneurIdx()][4] || snap.maxAtoutPossible()[snap.preneurIdx()] == 0;
                boolean partnerMaitre = partenaireTientMaitreAbsolu(snap);

                if (partnerMaitre && !preneurSansAtout) {
                    long nbAtouts = snap.maMain().stream().filter(c -> c.getCouleur() == Couleur.ATOUT).count();
                    if (nbAtouts <= 5) return petit;
                } else if (!preneurDejaJoue && !preneurSansAtout && !partnerMaitre && jouables.size() > 1) {
                    jouables = jouables.stream().filter(c -> c != petit).toList();
                }
            }
        }
        
     // Économie des atouts (hors fin de donne Alpha-Bêta) :
        // 1) En 2e position sur un atout faible/moyen du Preneur, Petit déjà sorti et sans coupe à exploiter : monter au plus juste
        // 2) En 3e (dernière) position : inutile de mettre un gros atout si un plus petit atout (>= 2) produit le même résultat
        if (snap.numPli() < 21 && jouables.size() > 1) {
            boolean petitSorti = snap.dejaJouee()[56];
            boolean estSecondSurPetitAtoutPreneur = (snap.moiIdx() != snap.preneurIdx())
                    && snap.pliIds().length == 1
                    && snap.pliPlayers()[0] == snap.preneurIdx()
                    && CARD_COL[snap.pliIds()[0]] == 4
                    && CARD_VAL[snap.pliIds()[0]] <= 12
                    && petitSorti
                    && !aRaisonDePrendreLaMain(snap);

            boolean estDernierAvecAtouts = (snap.pliIds().length == 2)
                    && jouables.stream().anyMatch(c -> c.getCouleur() == Couleur.ATOUT && c.getValeur() >= 2)
                    && jouables.stream().allMatch(c -> c.getCouleur() == Couleur.ATOUT || c.getCouleur() == Couleur.EXCUSE);

            if (estSecondSurPetitAtoutPreneur || estDernierAvecAtouts) {
                Carte plusPetitAtout = jouables.stream()
                        .filter(c -> c.getCouleur() == Couleur.ATOUT && c.getValeur() >= 2)
                        .min(Comparator.comparingInt(Carte::getValeur))
                        .orElse(null);

                if (plusPetitAtout != null) {
                    List<Carte> filtres = new ArrayList<>();
                    filtres.add(plusPetitAtout);
                    for (Carte c : jouables) {
                        if (c.getCouleur() == Couleur.EXCUSE && (estDernierAvecAtouts || plusPetitAtout.getValeur() >= 16)) {
                            filtres.add(c);
                        } else if (c.getCouleur() == Couleur.ATOUT && c.getValeur() == 1) {
                            filtres.add(c);
                        }
                    }
                    jouables = filtres;
                    if (jouables.size() == 1) return jouables.get(0);
                }
            }
        }

        long moiSuits = 0L;
        int moiTrumps = 0;
        for (Carte c : snap.maMain()) {
            int id = toId(c);
            if (id < 56) moiSuits |= (1L << id);
            else moiTrumps |= (1 << (id - 56));
        }

        int[] jouableIds = jouables.stream().mapToInt(TarotIA::toId).toArray();
        boolean endgameExact = (snap.numPli() >= 19);
        int nbMondes = (snap.numPli() >= 21) ? 50 : (snap.numPli() == 20 ? 35 : (snap.numPli() == 19 ? 24 : 80));
        double[] sommeScores = new double[jouableIds.length];

        int[] poolInconnu = construirePoolInconnu(snap);
        Random rng = ThreadLocalRandom.current();
        long deadlineNs = System.nanoTime() + 340_000_000L;
        int mondesSimules = 0;

        for (int w = 0; w < nbMondes; w++) {
            if (endgameExact && w >= 8 && System.nanoTime() > deadlineNs) break;

            EtatMonde monde = genererMondeCoherent(snap, moiSuits, moiTrumps, poolInconnu, rng);
            for (int m = 0; m < jouableIds.length; m++) {
                EtatMonde clone = monde.copier();
                clone.jouerCoup(snap.moiIdx(), jouableIds[m]);

                if (endgameExact) {
                    int val = alphaBeta(clone, Integer.MIN_VALUE + 1, Integer.MAX_VALUE);
                    sommeScores[m] += (snap.moiIdx() == snap.preneurIdx()) ? val : -val;
                } else {
                    simulerFinPartie(clone);
                    sommeScores[m] += clone.evaluerScorePour(snap.moiIdx());
                }
            }
            mondesSimules++;
        }

        int bestIdx = 0;
        double bestVal = Double.NEGATIVE_INFINITY;
        for (int m = 0; m < jouableIds.length; m++) {
            double moy = (sommeScores[m] / mondesSimules) - CARD_VAL[jouableIds[m]] * 0.0005;
            if (moy > bestVal) {
                bestVal = moy;
                bestIdx = m;
            }
        }
        return ID_TO_CARTE[jouableIds[bestIdx]];
    }

    private static boolean partenaireTientMaitreAbsolu(SnapshotPartie snap) {
        if (snap.pliIds().length == 0) return false;
        int[] info = new int[6];
        analyserPli(snap.pliIds(), snap.pliIds().length, info);
        int posGagnant = info[3];
        if (posGagnant == -1) return false;

        int gagnant = snap.pliPlayers()[posGagnant];
        boolean gagnantEstAtout = (info[5] & 1) != 0;
        int maxAtout = info[1];

        if (gagnant == snap.preneurIdx() || gagnant == snap.moiIdx() || !gagnantEstAtout) return false;
        if (maxAtout == 21 || snap.coupe()[snap.preneurIdx()][4] || snap.maxAtoutPossible()[snap.preneurIdx()] <= maxAtout) {
            return true;
        }

        boolean[] mesAtouts = new boolean[22];
        for (Carte c : snap.maMain()) {
            if (c.getCouleur() == Couleur.ATOUT) mesAtouts[c.getValeur()] = true;
        }
        int limite = Math.min(21, snap.maxAtoutPossible()[snap.preneurIdx()]);
        for (int v = maxAtout + 1; v <= limite; v++) {
            if (!snap.dejaJouee()[56 + (v - 1)] && !mesAtouts[v]) return false;
        }
        return true;
    }

    private static boolean aRaisonDePrendreLaMain(SnapshotPartie snap) {
        int preneur = snap.preneurIdx();
        for (Carte c : snap.maMain()) {
            if (c.getCouleur() != Couleur.ATOUT && c.getCouleur() != Couleur.EXCUSE
                    && snap.coupe()[preneur][c.getCouleur().ordinal()]) {
                return true; // Le Preneur coupe cette couleur : prendre la main permet de le raccourcir
            }
        }
        return false;
    }
    // =========================================================================
    // 4. GÉNÉRATION DES MONDES COHÉRENTS (DÉTERMINISATION)
    // =========================================================================
    private static int[] construirePoolInconnu(SnapshotPartie snap) {
        boolean[] connu = snap.dejaJouee().clone();
        for (Carte c : snap.maMain()) connu[toId(c)] = true;
        for (Carte c : snap.ecartConnu()) connu[toId(c)] = true;

        int[] pool = new int[78];
        int n = 0;
        for (int id = 0; id < 78; id++) if (!connu[id]) pool[n++] = id;
        return Arrays.copyOf(pool, n);
    }

    private static EtatMonde genererMondeCoherent(SnapshotPartie snap, long moiSuits, int moiTrumps,
                                                  int[] poolInconnu, Random rng) {
        int opp1 = (snap.moiIdx() + 1) % 3;
        int opp2 = (snap.moiIdx() + 2) % 3;
        int partenaireIdx = (opp1 == snap.preneurIdx()) ? opp2 : opp1;

        boolean ecartCache = (snap.moiIdx() != snap.preneurIdx())
                && (snap.contrat() == Contrat.PRISE || snap.contrat() == Contrat.GARDE);
        boolean chienCache = (snap.contrat() == Contrat.GARDE_SANS || snap.contrat() == Contrat.GARDE_CONTRE);
        int tailleCache = (ecartCache || chienCache) ? 6 : 0;

        int coupeV1 = -1, coupeV2 = -1;
        if (ecartCache && rng.nextDouble() < 0.85) {
            int[] cands = new int[4];
            int n = 0;
            for (int s = 0; s < 4; s++) if (!snap.coupe()[snap.preneurIdx()][s]) cands[n++] = s;
            if (n > 0) coupeV1 = cands[rng.nextInt(n)];
            if (n > 1) coupeV2 = cands[rng.nextInt(n)];
        }

        for (int essai = 0; essai < 8; essai++) {
            long[] suits = new long[3];
            int[] trumps = new int[3];
            suits[snap.moiIdx()] = moiSuits;
            trumps[snap.moiIdx()] = moiTrumps;

            int[] cibles = {0, 0, 0};
            cibles[opp1] = snap.taillesMains()[opp1];
            cibles[opp2] = snap.taillesMains()[opp2];
            int[] comptes = new int[3];

            int[] shuffled = poolInconnu.clone();
            melanger(shuffled, rng);
            boolean[] utilise = new boolean[shuffled.length];

            for (int i = 0; i < shuffled.length; i++) {
                int id = shuffled[i];
                for (int p = 0; p < 3; p++) {
                    if (p != snap.moiIdx() && snap.connueChezJoueur()[p][id] && comptes[p] < cibles[p]) {
                        ajouterCarte(suits, trumps, p, id);
                        comptes[p]++;
                        utilise[i] = true;
                        break;
                    }
                }
            }

            int[] cacheStats = new int[2];
            if (tailleCache > 0) {
                reserverCache(shuffled, utilise, ecartCache, coupeV1, coupeV2, cacheStats);
            }

            for (int i = 0; i < shuffled.length; i++) {
                if (utilise[i]) continue;
                int id = shuffled[i];
                boolean ok1 = estCompatible(snap, opp1, id) && comptes[opp1] < cibles[opp1];
                boolean ok2 = estCompatible(snap, opp2, id) && comptes[opp2] < cibles[opp2];
                if (ok1 != ok2) {
                    int dest = ok1 ? opp1 : opp2;
                    ajouterCarte(suits, trumps, dest, id);
                    comptes[dest]++;
                    utilise[i] = true;
                }
            }

            boolean echec = false;
            for (int i = 0; i < shuffled.length; i++) {
                if (utilise[i]) continue;
                int id = shuffled[i];
                boolean ok1 = estCompatible(snap, opp1, id) && comptes[opp1] < cibles[opp1];
                boolean ok2 = estCompatible(snap, opp2, id) && comptes[opp2] < cibles[opp2];

                if (ok1 && ok2) {
                    int dest;
                    if (coupeV1 != -1 && CARD_COL[id] == coupeV1 && rng.nextDouble() < 0.85) {
                        dest = partenaireIdx;
                    } else if (snap.moiIdx() != snap.preneurIdx() && CARD_COL[id] == 4 && CARD_VAL[id] >= 16 && rng.nextDouble() < 0.72) {
                        dest = snap.preneurIdx();
                    } else {
                        dest = rng.nextBoolean() ? opp1 : opp2;
                    }
                    ajouterCarte(suits, trumps, dest, id);
                    comptes[dest]++;
                    utilise[i] = true;
                } else if (ok1 || ok2) {
                    int dest = ok1 ? opp1 : opp2;
                    ajouterCarte(suits, trumps, dest, id);
                    comptes[dest]++;
                    utilise[i] = true;
                } else if (essai < 7) {
                    echec = true;
                    break;
                }
            }

            if (!echec) {
                for (int i = 0; i < shuffled.length; i++) {
                    if (utilise[i]) continue;
                    int dest = (comptes[opp1] < cibles[opp1]) ? opp1 : opp2;
                    ajouterCarte(suits, trumps, dest, shuffled[i]);
                    comptes[dest]++;
                }
                return construireEtatMonde(snap, suits, trumps, cacheStats[0], cacheStats[1]);
            }
        }
        throw new IllegalStateException("Impossible de générer un monde cohérent.");
    }

    private static void reserverCache(int[] shuffled, boolean[] utilise, boolean ecartCache,
                                      int coupeV1, int coupeV2, int[] outStats) {
        int nb = 0;
        int[] passes = ecartCache ? new int[]{coupeV1, coupeV2, -1, -2} : new int[]{-2};
        for (int passe : passes) {
            for (int i = 0; i < shuffled.length && nb < 6; i++) {
                if (utilise[i]) continue;
                int id = shuffled[i];
                if (ecartCache) {
                    if (CARD_BOUT[id] || (CARD_COL[id] < 4 && CARD_VAL[id] == 14)) continue;
                    if (passe != -2 && CARD_COL[id] == 4) continue;
                    if (passe >= 0 && CARD_COL[id] != passe) continue;
                }
                utilise[i] = true;
                nb++;
                outStats[0] += CARD_PTS[id];
                if (CARD_BOUT[id]) outStats[1]++;
            }
        }
    }

    private static EtatMonde construireEtatMonde(SnapshotPartie snap, long[] suits, int[] trumps,
                                                   int cachePts, int cacheBouts) {
        int pts = snap.demiPtsPreneurPublic();
        int bouts = snap.boutsPreneurPublic();

        if (snap.moiIdx() == snap.preneurIdx() && (snap.contrat() == Contrat.PRISE || snap.contrat() == Contrat.GARDE)) {
            for (Carte c : snap.ecartConnu()) pts += c.getDemiPoints();
        } else if (snap.contrat() == Contrat.PRISE || snap.contrat() == Contrat.GARDE || snap.contrat() == Contrat.GARDE_SANS) {
            pts += cachePts;
            bouts += cacheBouts;
        }

        return new EtatMonde(
                snap.preneurIdx(), snap.contrat().getMultiplicateur(), suits, trumps,
                snap.pliIds(), snap.pliPlayers(), snap.moiIdx(), snap.numPli(),
                pts, bouts, snap.ajustementExcusePreneur(), snap.nbPlisPreneur(), snap.nbPlisDefense(), snap.primePoignee()
        );
    }

    private static boolean estCompatible(SnapshotPartie snap, int pIdx, int id) {
        int col = CARD_COL[id];
        if (col < 4) return !snap.coupe()[pIdx][col];
        if (col == 4) return !snap.coupe()[pIdx][4] && CARD_VAL[id] <= snap.maxAtoutPossible()[pIdx];
        return true;
    }

    private static void ajouterCarte(long[] suits, int[] trumps, int pIdx, int id) {
        if (id < 56) suits[pIdx] |= (1L << id);
        else trumps[pIdx] |= (1 << (id - 56));
    }

    private static void melanger(int[] arr, Random rng) {
        for (int i = arr.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int tmp = arr[i];
            arr[i] = arr[j];
            arr[j] = tmp;
        }
    }

    // =========================================================================
    // 5. ANALYSE DE PLI, ALPHA-BÊTA & SIMULATION HEURISTIQUE
    // =========================================================================
    static void analyserPli(int[] ids, int size, int[] out) {
        int colDem = -1, maxAtout = 0, bestValCol = -1, bestIdx = -1, pts = 0, flags = 0;
        boolean gagnantAtout = false;

        for (int i = 0; i < size; i++) {
            int id = ids[i];
            pts += CARD_PTS[id];
            if (id == 56) flags |= 2;

            int col = CARD_COL[id];
            if (col == 5) continue;
            if (colDem == -1) colDem = col;

            int val = CARD_VAL[id];
            if (bestIdx == -1 || (col == 4 && (!gagnantAtout || val > maxAtout))
                    || (col == colDem && !gagnantAtout && val > bestValCol)) {
                bestIdx = i;
                if (col == 4) { gagnantAtout = true; maxAtout = val; }
                else bestValCol = val;
            }
        }
        if (gagnantAtout) flags |= 1;
        out[0] = colDem; out[1] = maxAtout; out[2] = bestValCol;
        out[3] = bestIdx; out[4] = pts; out[5] = flags;
    }

    private static void getJouablesMask(long suits, int trumps, int colDem, int maxAtout, long[] outMask) {
        if (colDem == -1) { outMask[0] = suits; outMask[1] = trumps; return; }
        int excBit = trumps & EXCUSE_BIT;

        if (colDem < 4) {
            long memeCouleur = suits & (SUIT_MASK << (colDem * 14));
            if (memeCouleur != 0) { outMask[0] = memeCouleur; outMask[1] = excBit; return; }
        }

        int allAtouts = trumps & ALL_ATOUTS_MASK;
        if (allAtouts != 0) {
            int sup = allAtouts & (~0 << maxAtout);
            outMask[0] = 0L;
            outMask[1] = (sup != 0 ? sup : allAtouts) | excBit;
            return;
        }
        outMask[0] = suits;
        outMask[1] = excBit;
    }

    private static int alphaBeta(EtatMonde etat, int alpha, int beta) {
        if (etat.estTermine()) {
            return etat.calculerScorePreneurExact() * 100 + (etat.demiPtsPreneur + etat.ajustExcusePreneur);
        }

        int[] info = new int[6];
        analyserPli(etat.pliIds, etat.pliSize, info);
        long[] mask = new long[2];
        int p = etat.joueurCourant;
        getJouablesMask(etat.suits[p], etat.trumps[p], info[0], info[1], mask);

        int[] coups = new int[24];
        int nbCoups = extraireCoupsOptimises(etat, p, mask[0], (int) mask[1], info, coups);

        boolean max = (p == etat.preneurIdx);
        int meilleur = max ? Integer.MIN_VALUE : Integer.MAX_VALUE;

        for (int i = 0; i < nbCoups; i++) {
            EtatMonde suivant = etat.copier();
            suivant.jouerCoup(p, coups[i]);
            int val = alphaBeta(suivant, alpha, beta);
            if (max) {
                meilleur = Math.max(meilleur, val);
                alpha = Math.max(alpha, meilleur);
            } else {
                meilleur = Math.min(meilleur, val);
                beta = Math.min(beta, meilleur);
            }
            if (beta <= alpha) break;
        }
        return meilleur;
    }

    private static int extraireCoupsOptimises(EtatMonde etat, int p, long sMask, int tMask, int[] info, int[] out) {
        long allSuits = etat.suits[0] | etat.suits[1] | etat.suits[2];
        int allTrumps = (etat.trumps[0] | etat.trumps[1] | etat.trumps[2]) & ALL_ATOUTS_MASK;
        int n = 0;

        // 1. Atouts & Excuse (élagage des atouts 2..20 strictement équivalents)
        int prevTrumpBit = -1;
        for (int m = tMask; m != 0; m &= m - 1) {
            int bit = Integer.numberOfTrailingZeros(m);
            if (bit >= 1 && bit <= 19) {
                if (prevTrumpBit != -1) {
                    int between = ((1 << bit) - 1) & ~((1 << (prevTrumpBit + 1)) - 1);
                    if ((allTrumps & between) == 0) continue;
                }
                prevTrumpBit = bit;
            }
            out[n++] = 56 + bit;
        }

        // 2. Couleurs (élagage des cartes 1..10 strictement équivalentes dans la même couleur)
        int prevCol = -1, prevSuitBit = -1;
        for (long m = sMask; m != 0; m &= m - 1) {
            int bit = Long.numberOfTrailingZeros(m);
            int col = bit / 14;
            int rel = bit % 14;
            if (col != prevCol) {
                prevCol = col;
                prevSuitBit = -1;
            }
            if (rel < 10) {
                if (prevSuitBit != -1) {
                    long between = ((1L << bit) - 1L) & ~((1L << (prevSuitBit + 1)) - 1L);
                    if ((allSuits & between) == 0L) continue;
                }
                prevSuitBit = bit;
            }
            out[n++] = bit;
        }

        // 3. Place le coup heuristique en tête pour déclencher un maximum de coupures Alpha-Bêta
        if (n > 1) {
            int coupHeur = choisirCoupPlayout(etat, p, sMask, tMask, info);
            for (int i = 1; i < n; i++) {
                if (out[i] == coupHeur) {
                    out[i] = out[0];
                    out[0] = coupHeur;
                    break;
                }
            }
        }
        return n;
    }

    private static void simulerFinPartie(EtatMonde etat) {
        long[] mask = new long[2];
        int[] info = new int[6];
        while (!etat.estTermine()) {
            int p = etat.joueurCourant;
            analyserPli(etat.pliIds, etat.pliSize, info);
            getJouablesMask(etat.suits[p], etat.trumps[p], info[0], info[1], mask);
            etat.jouerCoup(p, choisirCoupPlayout(etat, p, mask[0], (int) mask[1], info));
        }
    }

    private static int choisirCoupPlayout(EtatMonde etat, int p, long jSuits, int jTrumps, int[] info) {
        if (jSuits == 0L && Integer.bitCount(jTrumps) == 1) return 56 + Integer.numberOfTrailingZeros(jTrumps);
        if (jTrumps == 0 && Long.bitCount(jSuits) == 1) return Long.numberOfTrailingZeros(jSuits);

        boolean estPreneur = (p == etat.preneurIdx);

        if (etat.numPli == 23 && (jTrumps & EXCUSE_BIT) != 0) {
            boolean chelem = (estPreneur && etat.nbPlisDefense == 0) || (!estPreneur && etat.nbPlisPreneur == 0);
            if (!chelem) return EXCUSE_ID;
        }

        // 1. ENTAME
        if (etat.pliSize == 0) {
            int opp1 = (p + 1) % 3, opp2 = (p + 2) % 3;
            int atoutsAdverses = (etat.trumps[opp1] | etat.trumps[opp2]) & ALL_ATOUTS_MASK;

            if (estPreneur) {
                int mesAtouts = jTrumps & ALL_ATOUTS_MASK;
                if (atoutsAdverses != 0 && Integer.bitCount(mesAtouts) >= 2) {
                    int maxAtout = 32 - Integer.numberOfLeadingZeros(mesAtouts);
                    int maxAdv = 32 - Integer.numberOfLeadingZeros(atoutsAdverses);
                    boolean chassePetit = (atoutsAdverses & 1) != 0 && (maxAtout > maxAdv || maxAtout >= 17);
                    boolean controleMaitre = (maxAtout > maxAdv) && Integer.bitCount(mesAtouts) >= 3;
                    if ((chassePetit || controleMaitre || maxAtout >= 19 || Integer.bitCount(mesAtouts) >= 5) && maxAtout > 1) {
                        return 56 + (maxAtout - 1);
                    }
                }
                if (jSuits != 0L) {
                    for (int s = 0; s < 4; s++) {
                        int m = (int) ((jSuits >>> (s * 14)) & SUIT_MASK);
                        if ((m & (1 << 13)) != 0 && (atoutsAdverses == 0 || Long.bitCount(jSuits) > 2)) return s * 14 + 13;
                    }
                    return plusBasseCouleur(jSuits);
                }
            } else {
                int atoutsPreneur = etat.trumps[etat.preneurIdx] & ALL_ATOUTS_MASK;
                if (jSuits != 0L && atoutsPreneur == 0) {
                    for (int s = 0; s < 4; s++) {
                        int m = (int) ((jSuits >>> (s * 14)) & SUIT_MASK);
                        if ((m & (1 << 13)) != 0) return s * 14 + 13;
                        int mPren = (int) ((etat.suits[etat.preneurIdx] >>> (s * 14)) & SUIT_MASK);
                        if ((m & (1 << 12)) != 0 && (mPren & (1 << 13)) == 0) return s * 14 + 12;
                    }
                }

                // Tactique "Raccourcir le Preneur" : entamer une petite carte dans sa coupe
                if (jSuits != 0L && atoutsPreneur != 0) {
                    int partenaire = ((p + 1) % 3 == etat.preneurIdx) ? (p + 2) % 3 : (p + 1) % 3;
                    int meilleurCoup = -1;
                    int meilleurScore = -1;

                    for (int s = 0; s < 4; s++) {
                        int m = (int) ((jSuits >>> (s * 14)) & SUIT_MASK);
                        if (m == 0) continue;

                        int plusBasse = s * 14 + Integer.numberOfTrailingZeros(m);
                        if (CARD_PTS[plusBasse] > 1) continue; // Ne pas jeter V/C/D/R dans sa coupe

                        int mPren = (int) ((etat.suits[etat.preneurIdx] >>> (s * 14)) & SUIT_MASK);
                        if (mPren == 0) {
                            int mPart = (int) ((etat.suits[partenaire] >>> (s * 14)) & SUIT_MASK);
                            boolean partSansAtout = (etat.trumps[partenaire] & ALL_ATOUTS_MASK) == 0;
                            boolean preneurJusteApres = ((p + 1) % 3 == etat.preneurIdx);
                            if (mPart != 0 || partSansAtout || preneurJusteApres) {
                                int scoreSuit = (mPart != 0 ? 2 : 0) + (preneurJusteApres ? 1 : 0);
                                if (scoreSuit > meilleurScore) {
                                    meilleurScore = scoreSuit;
                                    meilleurCoup = plusBasse;
                                }
                            }
                        }
                    }
                    if (meilleurCoup != -1) return meilleurCoup;
                }
                if (jSuits != 0L) return plusBasseCouleurDeLongue(jSuits);
            }
            int a = jTrumps & ALL_ATOUTS_MASK;
            if (a != 0) return 56 + Integer.numberOfTrailingZeros((a & ~1) != 0 ? (a & ~1) : a);
            return EXCUSE_ID;
        }

        // 2. EN COURS DE PLI
        int colDem = info[0], maxAtout = info[1], bestValCol = info[2], ptsPli = info[4];
        boolean gagnantAtout = (info[5] & 1) != 0;
        boolean petitSurTable = (info[5] & 2) != 0;
        int gagnantProvIdx = (info[3] == -1) ? -1 : etat.pliPlayers[info[3]];
        boolean equipeGagne = (gagnantProvIdx != -1) && ((gagnantProvIdx == etat.preneurIdx) == estPreneur);

        if (etat.pliSize == 1 && equipeGagne && gagnantAtout && maxAtout == 21) {
            int a = jTrumps & ALL_ATOUTS_MASK;
            if ((a & 1) != 0 && etat.numPli < 24 && Integer.bitCount(a) <= 5) return 56;
            return meilleureCartePourCharger(jSuits, jTrumps);
        }

        if (etat.pliSize == 2 && equipeGagne) {
            return meilleureCartePourCharger(jSuits, jTrumps);
        }

        if ((jTrumps & 1) != 0 && (jTrumps & ALL_ATOUTS_MASK) == 1 && jSuits == 0L && (jTrumps & EXCUSE_BIT) != 0) {
            if (!equipeGagne || etat.pliSize == 1) return EXCUSE_ID;
        }

        int gagnanteMin = trouverCarteGagnanteMin(jSuits, jTrumps, colDem, gagnantAtout, maxAtout, bestValCol, etat.numPli == 24);
        if (gagnanteMin != -1 && !equipeGagne) {
            if (petitSurTable || ptsPli >= 4 || etat.pliSize == 2 || (etat.numPli == 24 && (jTrumps & 1) != 0)) {
                if (!(gagnanteMin == 76 && ptsPli <= 2 && !petitSurTable && etat.pliSize == 1)) {
                    return gagnanteMin;
                }
            }
        }

        if (!equipeGagne && etat.numPli < 24 && (jTrumps & EXCUSE_BIT) != 0) {
            int moinsForte = carteMoinsForte(jSuits, jTrumps);
            if (moinsForte == 56 || CARD_PTS[moinsForte] >= 7
                    || (CARD_COL[moinsForte] == 4 && CARD_VAL[moinsForte] >= 16)) {
                return EXCUSE_ID;
            }
        }

        return carteMoinsForte(jSuits, jTrumps);
    }

    private static int trouverCarteGagnanteMin(long jSuits, int jTrumps, int colDem,
                                               boolean gagnantAtout, int maxAtout, int bestValCol, boolean dernierPli) {
        if (colDem >= 0 && colDem < 4 && !gagnantAtout) {
            int m = (int) ((jSuits >>> (colDem * 14)) & SUIT_MASK);
            if (m != 0) {
                int sup = m & (~0 << bestValCol);
                return (sup != 0) ? colDem * 14 + Integer.numberOfTrailingZeros(sup) : -1;
            }
        }
        int a = jTrumps & ALL_ATOUTS_MASK;
        if (a != 0) {
            int sup = a & (~0 << (gagnantAtout ? maxAtout : 0));
            if (sup != 0) {
                if ((sup & ~1) != 0 && !dernierPli) sup &= ~1;
                return 56 + Integer.numberOfTrailingZeros(sup);
            }
        }
        return -1;
    }
    
    public static ReglesTarot.TypePoignee choisirPoignee(List<Carte> main, boolean estPreneur, Contrat contrat) {
        List<ReglesTarot.TypePoignee> possibles = ReglesTarot.getPoigneesPossibles3Joueurs(main);
        if (possibles.isEmpty()) return null;

        ReglesTarot.TypePoignee maxPoignee = possibles.get(possibles.size() - 1);
        if (estPreneur) return maxPoignee;

        // En défense avec >= 13 atouts, l'IA montre sa poignée sauf si le Preneur a fait une Garde Sans/Contre très forte
        boolean aGrosAtout = main.stream().anyMatch(c -> c.getCouleur() == Couleur.ATOUT && c.getValeur() >= 20);
        if (contrat.ordinal() <= Contrat.GARDE.ordinal() || maxPoignee.getNbCartes() >= 15 || aGrosAtout) {
            return maxPoignee;
        }
        return null;
    }

    private static int meilleureCartePourCharger(long jSuits, int jTrumps) {
        int bestId = -1, bestPts = -1;
        for (long s = jSuits; s != 0; s &= s - 1) {
            int id = Long.numberOfTrailingZeros(s);
            if (CARD_PTS[id] > bestPts) { bestPts = CARD_PTS[id]; bestId = id; }
        }
        if (bestId != -1) return bestId;
        int a = jTrumps & ALL_ATOUTS_MASK;
        return (a != 0) ? 56 + Integer.numberOfTrailingZeros(a) : EXCUSE_ID;
    }

    private static int carteMoinsForte(long jSuits, int jTrumps) {
        int bestId = -1, minPts = 99, minVal = 99;
        for (long s = jSuits; s != 0; s &= s - 1) {
            int id = Long.numberOfTrailingZeros(s);
            if (CARD_PTS[id] < minPts || (CARD_PTS[id] == minPts && CARD_VAL[id] < minVal)) {
                minPts = CARD_PTS[id]; minVal = CARD_VAL[id]; bestId = id;
            }
        }
        if (bestId != -1) return bestId;

        int a = jTrumps & ALL_ATOUTS_MASK;
        if (a != 0) {
            if ((a & ~1) != 0) return 56 + Integer.numberOfTrailingZeros(a & ~1);
            return ((jTrumps & EXCUSE_BIT) != 0) ? EXCUSE_ID : 56;
        }
        return EXCUSE_ID;
    }

    private static int plusBasseCouleur(long jSuits) {
        int bestId = -1, minVal = 99;
        for (long s = jSuits; s != 0; s &= s - 1) {
            int id = Long.numberOfTrailingZeros(s);
            if (CARD_VAL[id] < minVal) { minVal = CARD_VAL[id]; bestId = id; }
        }
        return bestId;
    }

    private static int plusBasseCouleurDeLongue(long jSuits) {
        int bestSuit = 0, maxLen = -1;
        for (int s = 0; s < 4; s++) {
            int len = Integer.bitCount((int) ((jSuits >>> (s * 14)) & SUIT_MASK));
            if (len > maxLen) { maxLen = len; bestSuit = s; }
        }
        int m = (int) ((jSuits >>> (bestSuit * 14)) & SUIT_MASK);
        return bestSuit * 14 + Integer.numberOfTrailingZeros(m);
    }
}