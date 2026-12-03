package com.emsi.voyageplanner.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.emsi.voyageplanner.model.Etape;
import com.emsi.voyageplanner.model.Voyage;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistance SQLite : tables "voyages" et "etapes" (relation 1-N, suppression en cascade).
 * CRUD complet pour les deux entités. À appeler depuis un thread secondaire.
 */
public class DbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "voyageplanner.db";
    private static final int DB_VERSION = 1;

    public static final String T_VOYAGES = "voyages";
    public static final String T_ETAPES = "etapes";

    // Ordres de tri autorisés (constantes : jamais de saisie utilisateur dans la requête)
    public static final String SORT_DATE = "date_debut ASC";
    public static final String SORT_BUDGET = "budget DESC";
    public static final String SORT_DESTINATION = "destination COLLATE NOCASE ASC";

    private static DbHelper instance;

    public static synchronized DbHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DbHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_VOYAGES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "destination TEXT NOT NULL, "
                + "date_debut TEXT NOT NULL, "
                + "date_fin TEXT NOT NULL, "
                + "budget REAL NOT NULL DEFAULT 0, "
                + "transport TEXT, "
                + "type TEXT, "
                + "notes TEXT, "
                + "confirme INTEGER NOT NULL DEFAULT 0, "
                + "rappel INTEGER NOT NULL DEFAULT 0, "
                + "photo_path TEXT)");
        db.execSQL("CREATE TABLE " + T_ETAPES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "voyage_id INTEGER NOT NULL, "
                + "titre TEXT NOT NULL, "
                + "lieu TEXT, "
                + "categorie TEXT, "
                + "date TEXT NOT NULL, "
                + "heure TEXT, "
                + "description TEXT, "
                + "FOREIGN KEY(voyage_id) REFERENCES " + T_VOYAGES + "(id) ON DELETE CASCADE)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + T_ETAPES);
        db.execSQL("DROP TABLE IF EXISTS " + T_VOYAGES);
        onCreate(db);
    }

    // ------------------------------------------------------------------ VOYAGES

    public long insertVoyage(Voyage v) {
        return getWritableDatabase().insert(T_VOYAGES, null, valuesOf(v));
    }

    public int updateVoyage(Voyage v) {
        return getWritableDatabase().update(T_VOYAGES, valuesOf(v), "id = ?",
                new String[]{String.valueOf(v.getId())});
    }

    public int deleteVoyage(long id) {
        return getWritableDatabase().delete(T_VOYAGES, "id = ?", new String[]{String.valueOf(id)});
    }

    public Voyage getVoyage(long id) {
        try (Cursor c = getReadableDatabase().query(T_VOYAGES, null, "id = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? voyageFrom(c) : null;
        }
    }

    public List<Voyage> getVoyages(String orderBy) {
        List<Voyage> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(T_VOYAGES, null, null, null, null, null, orderBy)) {
            while (c.moveToNext()) {
                list.add(voyageFrom(c));
            }
        }
        return list;
    }

    private ContentValues valuesOf(Voyage v) {
        ContentValues cv = new ContentValues();
        cv.put("destination", v.getDestination());
        cv.put("date_debut", v.getDateDebut());
        cv.put("date_fin", v.getDateFin());
        cv.put("budget", v.getBudget());
        cv.put("transport", v.getTransport());
        cv.put("type", v.getType());
        cv.put("notes", v.getNotes());
        cv.put("confirme", v.isConfirme() ? 1 : 0);
        cv.put("rappel", v.isRappel() ? 1 : 0);
        cv.put("photo_path", v.getPhotoPath());
        return cv;
    }

    private Voyage voyageFrom(Cursor c) {
        Voyage v = new Voyage();
        v.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        v.setDestination(c.getString(c.getColumnIndexOrThrow("destination")));
        v.setDateDebut(c.getString(c.getColumnIndexOrThrow("date_debut")));
        v.setDateFin(c.getString(c.getColumnIndexOrThrow("date_fin")));
        v.setBudget(c.getDouble(c.getColumnIndexOrThrow("budget")));
        v.setTransport(c.getString(c.getColumnIndexOrThrow("transport")));
        v.setType(c.getString(c.getColumnIndexOrThrow("type")));
        v.setNotes(c.getString(c.getColumnIndexOrThrow("notes")));
        v.setConfirme(c.getInt(c.getColumnIndexOrThrow("confirme")) == 1);
        v.setRappel(c.getInt(c.getColumnIndexOrThrow("rappel")) == 1);
        v.setPhotoPath(c.getString(c.getColumnIndexOrThrow("photo_path")));
        return v;
    }

    // ------------------------------------------------------------------ ÉTAPES

    public long insertEtape(Etape e) {
        return getWritableDatabase().insert(T_ETAPES, null, valuesOf(e));
    }

    public int updateEtape(Etape e) {
        return getWritableDatabase().update(T_ETAPES, valuesOf(e), "id = ?",
                new String[]{String.valueOf(e.getId())});
    }

    public int deleteEtape(long id) {
        return getWritableDatabase().delete(T_ETAPES, "id = ?", new String[]{String.valueOf(id)});
    }

    public Etape getEtape(long id) {
        try (Cursor c = getReadableDatabase().query(T_ETAPES, null, "id = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? etapeFrom(c) : null;
        }
    }

    /** Étapes d'un voyage, triées chronologiquement (date puis heure). */
    public List<Etape> getEtapes(long voyageId) {
        List<Etape> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(T_ETAPES, null, "voyage_id = ?",
                new String[]{String.valueOf(voyageId)}, null, null, "date ASC, heure ASC, id ASC")) {
            while (c.moveToNext()) {
                list.add(etapeFrom(c));
            }
        }
        return list;
    }

    private ContentValues valuesOf(Etape e) {
        ContentValues cv = new ContentValues();
        cv.put("voyage_id", e.getVoyageId());
        cv.put("titre", e.getTitre());
        cv.put("lieu", e.getLieu());
        cv.put("categorie", e.getCategorie());
        cv.put("date", e.getDate());
        cv.put("heure", e.getHeure());
        cv.put("description", e.getDescription());
        return cv;
    }

    private Etape etapeFrom(Cursor c) {
        Etape e = new Etape();
        e.setId(c.getLong(c.getColumnIndexOrThrow("id")));
        e.setVoyageId(c.getLong(c.getColumnIndexOrThrow("voyage_id")));
        e.setTitre(c.getString(c.getColumnIndexOrThrow("titre")));
        e.setLieu(c.getString(c.getColumnIndexOrThrow("lieu")));
        e.setCategorie(c.getString(c.getColumnIndexOrThrow("categorie")));
        e.setDate(c.getString(c.getColumnIndexOrThrow("date")));
        e.setHeure(c.getString(c.getColumnIndexOrThrow("heure")));
        e.setDescription(c.getString(c.getColumnIndexOrThrow("description")));
        return e;
    }
}
