package tarot;

import java.util.*;

public class Joueur {
    private final String nom;
    private final boolean estHumain;
    private final List<Carte> main = new ArrayList<>();
    private final List<Carte> cartesGagnees = new ArrayList<>();
    private final Random random = new Random();

    public Joueur(String nom, boolean estHumain) {
        this.nom = nom;
        this.estHumain = estHumain;
    }

    public String getNom() { return nom; }
    public boolean estHumain() { return estHumain; }
    public List<Carte> getMain() { return main; }
    public List<Carte> getCartesGagnees() { return cartesGagnees; }

    public void reinitialiserPourNouvelleDonne() {
        main.clear();
        cartesGagnees.clear();
    }

    public void ajouterCartesMain(List<Carte> cartes) {
        main.addAll(cartes);
        Collections.sort(main);
    }

    public void ajouterCartesGagnees(List<Carte> cartes) {
        cartesGagnees.addAll(cartes);
    }

    public int compterBoutsGagnes() {
        return (int) cartesGagnees.stream().filter(Carte::estBout).count();
    }

    public int calculerDemiPointsGagnes() {
        return cartesGagnees.stream().mapToInt(Carte::getDemiPoints).sum();
    }

    // --- IA basique pour les enchères ---
    public Contrat choisirContratIA(Contrat enchereActuelle) {
        int scoreMain = 0;
        for (Carte c : main) {
            if (c.estBout()) scoreMain += 15;
            else if (c.getCouleur() == Couleur.ATOUT) {
                scoreMain += (c.getValeur() >= 15) ? 3 : 1;
            } else if (c.getValeur() == 14) { // Roi
                scoreMain += 6;
            } else if (c.getValeur() == 13) { // Dame
                scoreMain += 3;
            }
        }

        Contrat souhait = Contrat.PASSE;
        if (scoreMain >= 70) souhait = Contrat.GARDE_SANS;
        else if (scoreMain >= 52) souhait = Contrat.GARDE;
        else if (scoreMain >= 38) souhait = Contrat.PRISE;

        return (souhait.ordinal() > enchereActuelle.ordinal()) ? souhait : Contrat.PASSE;
    }

    // --- IA basique pour l'écart (choisit les cartes les plus faibles autorisées) ---
    public List<Carte> faireEcartIA() {
        List<Carte> ecart = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Carte choix = main.stream()
                    .filter(c -> ReglesTarot.estCarteEcartable(c, main))
                    .min(Comparator.comparingInt((Carte c) -> c.getCouleur() == Couleur.ATOUT ? 1 : 0)
                            .thenComparingInt(Carte::getDemiPoints)
                            .thenComparingInt(Carte::getValeur))
                    .orElseThrow();
            main.remove(choix);
            ecart.add(choix);
        }
        return ecart;
    }

    // --- IA basique pour jouer un coup (aléatoire parmi les coups légaux) ---
    public Carte choisirCarteIA(List<Carte> pliEnCours) {
        List<Carte> jouables = ReglesTarot.getCartesJouables(main, pliEnCours);
        Carte choisie = jouables.get(random.nextInt(jouables.size()));
        main.remove(choisie);
        return choisie;
    }
}
