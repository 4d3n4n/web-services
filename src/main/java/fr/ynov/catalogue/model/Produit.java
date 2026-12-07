package fr.ynov.catalogue.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class Produit {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String nom;
    @Column(nullable = false, unique = true)
    private String reference;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal prixUnitaire;
    @Column(precision = 12, scale = 2)
    private BigDecimal prixAchat;
    private int stock;
    @Column(nullable = false)
    private String categorie;
    @Column(nullable = false, updatable = false)
    private Instant dateCreation;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutProduit statut;

    protected Produit() {}
    public Produit(String nom, String reference, BigDecimal prixUnitaire, BigDecimal prixAchat,
                   int stock, String categorie, StatutProduit statut) {
        this.nom = nom; this.reference = reference; this.prixUnitaire = prixUnitaire;
        this.prixAchat = prixAchat; this.stock = stock; this.categorie = categorie;
        this.statut = statut; this.dateCreation = Instant.now();
    }
    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getReference() { return reference; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
    public BigDecimal getPrixAchat() { return prixAchat; }
    public int getStock() { return stock; }
    public String getCategorie() { return categorie; }
    public Instant getDateCreation() { return dateCreation; }
    public StatutProduit getStatut() { return statut; }
    public void modifier(String nom, String reference, BigDecimal prixUnitaire, int stock,
                         String categorie, StatutProduit statut) {
        this.nom = nom; this.reference = reference; this.prixUnitaire = prixUnitaire;
        this.stock = stock; this.categorie = categorie; this.statut = statut;
    }
    public void decrementerStock(int quantite) { this.stock -= quantite; }
}
