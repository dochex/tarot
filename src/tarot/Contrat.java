package tarot;

public enum Contrat {
    PASSE("Passe", 0),
    PRISE("Prise", 1),
    GARDE("Garde", 2),
    GARDE_SANS("Garde sans le chien", 4),
    GARDE_CONTRE("Garde contre le chien", 6);

    private final String nom;
    private final int multiplicateur;

    Contrat(String nom, int multiplicateur) {
        this.nom = nom;
        this.multiplicateur = multiplicateur;
    }

    public String getNom() { return nom; }
    public int getMultiplicateur() { return multiplicateur; }
}
