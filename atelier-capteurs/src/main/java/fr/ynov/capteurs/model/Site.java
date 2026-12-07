package fr.ynov.capteurs.model;

import jakarta.persistence.*;

@Entity
public class Site {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 200) private String nom;
    @Column(nullable = false, length = 200) private String ville;
    @Column(nullable = false, updatable = false) private String proprietaire;

    protected Site() {}
    public Site(String nom, String ville, String proprietaire) {
        this.nom = nom; this.ville = ville; this.proprietaire = proprietaire;
    }
    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getVille() { return ville; }
    public void modifier(String nom, String ville) { this.nom = nom; this.ville = ville; }
}
