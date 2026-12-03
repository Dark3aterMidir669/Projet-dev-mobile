package com.emsi.voyageplanner.model;

/** Une étape de l'itinéraire d'un voyage. Date ISO (yyyy-MM-dd), heure "HH:mm". */
public class Etape {
    private long id;
    private long voyageId;
    private String titre;
    private String lieu;
    private String categorie;
    private String date;
    private String heure;
    private String description;

    public Etape() {
        this.id = -1;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getVoyageId() {
        return voyageId;
    }

    public void setVoyageId(long voyageId) {
        this.voyageId = voyageId;
    }

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public String getLieu() {
        return lieu;
    }

    public void setLieu(String lieu) {
        this.lieu = lieu;
    }

    public String getCategorie() {
        return categorie;
    }

    public void setCategorie(String categorie) {
        this.categorie = categorie;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getHeure() {
        return heure;
    }

    public void setHeure(String heure) {
        this.heure = heure;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
