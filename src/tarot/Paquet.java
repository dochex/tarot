package tarot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Paquet {
    private final List<Carte> cartes = new ArrayList<>();

    public Paquet() {
        // 4 couleurs classiques (14 cartes chacune)
        for (Couleur c : new Couleur[]{Couleur.TREFLE, Couleur.CARREAU, Couleur.COEUR, Couleur.PIQUE}) {
            for (int v = 1; v <= 14; v++) {
                cartes.add(new Carte(c, v));
            }
        }
        // 21 Atouts
        for (int v = 1; v <= 21; v++) {
            cartes.add(new Carte(Couleur.ATOUT, v));
        }
        // L'Excuse
        cartes.add(new Carte(Couleur.EXCUSE, 0));
    }

    public void melanger() {
        Collections.shuffle(cartes);
    }

    public List<Carte> getCartes() {
        return cartes;
    }
}