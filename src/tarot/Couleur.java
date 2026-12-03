package tarot;

public enum Couleur {
    TREFLE("Trèfle"),
    CARREAU("Carreau"),
    COEUR("Cœur"),
    PIQUE("Pique"),
    ATOUT("Atout"),
    EXCUSE("Excuse");

    private final String nom;

    Couleur(String nom) {
        this.nom = nom;
    }

    public String getNom() { return nom; }
}