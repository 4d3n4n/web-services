package fr.ynov.capteurs.model;

import jakarta.persistence.*;

@Entity
public class Capteur {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Version private long version;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Site site;
    @Column(nullable = false, length = 200) private String nom;
    @Column(nullable = false, length = 100) private String type;
    @Column(nullable = false) private boolean actif;

    protected Capteur() {}
    public Capteur(Site site, String nom, String type, boolean actif) {
        this.site = site; this.nom = nom; this.type = type; this.actif = actif;
    }
    public Long getId() { return id; }
    public long getVersion() { return version; }
    public Site getSite() { return site; }
    public String getNom() { return nom; }
    public String getType() { return type; }
    public boolean isActif() { return actif; }
    public void modifier(String nom, String type, boolean actif) { this.nom = nom; this.type = type; this.actif = actif; }
}
