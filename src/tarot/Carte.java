package tarot;

import java.util.Objects;

public class Carte implements Comparable<Carte> {
    private final Couleur couleur;
    // Pour les couleurs : 1 à 10, 11=Valet, 12=Cavalier, 13=Dame, 14=Roi
    // Pour les atouts : 1 à 21
    // Pour l'Excuse : 0
    private final int valeur;

    public Carte(Couleur couleur, int valeur) {
        this.couleur = couleur;
        this.valeur = valeur;
    }

    public Couleur getCouleur() { return couleur; }
    public int getValeur() { return valeur; }

    public boolean estBout() {
        return couleur == Couleur.EXCUSE ||
               (couleur == Couleur.ATOUT && (valeur == 1 || valeur == 21));
    }

    // Retourne la valeur en DEMI-POINTS (pour travailler avec des entiers exacts)
    public int getDemiPoints() {
        if (estBout()) return 9; // 4.5 points
        if (couleur != Couleur.ATOUT) {
            return switch (valeur) {
                case 14 -> 9; // Roi (4.5)
                case 13 -> 7; // Dame (3.5)
                case 12 -> 5; // Cavalier (2.5)
                case 11 -> 3; // Valet (1.5)
                default -> 1; // 0.5
            };
        }
        return 1; // Atout normal (0.5)
    }

    @Override
    public String toString() {
        if (couleur == Couleur.EXCUSE) return "L'Excuse";
        if (couleur == Couleur.ATOUT) return "Atout " + valeur;
        String nomVal = switch (valeur) {
            case 11 -> "Valet";
            case 12 -> "Cavalier";
            case 13 -> "Dame";
            case 14 -> "Roi";
            default -> String.valueOf(valeur);
        };
        return nomVal + " de " + couleur.getNom();
    }

    @Override
    public int compareTo(Carte autre) {
        if (this.couleur != autre.couleur) {
            return this.couleur.compareTo(autre.couleur);
        }
        return Integer.compare(this.valeur, autre.valeur);
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Carte autre)) return false;
        return valeur == autre.valeur && couleur == autre.couleur;
    }

    @Override
    public int hashCode() {
        return Objects.hash(couleur, valeur);
    }
}
