package com.emsi.voyageplanner;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.emsi.voyageplanner.db.DbHelper;
import com.emsi.voyageplanner.model.Etape;
import com.emsi.voyageplanner.model.Voyage;
import com.emsi.voyageplanner.util.DateUtils;

import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran 4 : création / modification d'une étape de l'itinéraire. */
public class EtapeFormActivity extends AppCompatActivity {

    private EditText etTitre, etLieu, etDateEtape, etHeure, etDescription;
    private Spinner spCategorie;
    private Button btnEnregistrer, btnAnnuler;
    private ProgressBar progressSave;
    private ArrayAdapter<CharSequence> categorieAdapter;

    private long voyageId;
    private long etapeId = -1;
    private String voyageDebut;  // bornes du voyage, pour valider la date de l'étape
    private String voyageFin;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_etape_form);

        voyageId = getIntent().getLongExtra(Constants.EXTRA_VOYAGE_ID, -1);
        etapeId = getIntent().getLongExtra(Constants.EXTRA_ETAPE_ID, -1);
        if (voyageId < 0) {
            finish();
            return;
        }

        etTitre = findViewById(R.id.etTitre);
        etLieu = findViewById(R.id.etLieu);
        etDateEtape = findViewById(R.id.etDateEtape);
        etHeure = findViewById(R.id.etHeure);
        etDescription = findViewById(R.id.etDescription);
        spCategorie = findViewById(R.id.spCategorie);
        btnEnregistrer = findViewById(R.id.btnEnregistrerEtape);
        btnAnnuler = findViewById(R.id.btnAnnulerEtape);
        progressSave = findViewById(R.id.progressSaveEtape);

        categorieAdapter = ArrayAdapter.createFromResource(this, R.array.categories,
                android.R.layout.simple_spinner_item);
        categorieAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCategorie.setAdapter(categorieAdapter);

        setTitle(etapeId >= 0 ? R.string.modifier_etape : R.string.nouvelle_etape);

        etDateEtape.setOnClickListener(v -> choisirDate());
        etHeure.setOnClickListener(v -> choisirHeure());
        btnAnnuler.setOnClickListener(v -> finish());
        btnEnregistrer.setOnClickListener(v -> enregistrer());

        charger(savedInstanceState == null);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    /** Lit le voyage (bornes de dates) et, en modification, l'étape à éditer. */
    private void charger(final boolean remplirChamps) {
        executor.execute(() -> {
            DbHelper db = DbHelper.getInstance(getApplicationContext());
            final Voyage v = db.getVoyage(voyageId);
            final Etape e = etapeId >= 0 ? db.getEtape(etapeId) : null;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (v != null) {
                    voyageDebut = v.getDateDebut();
                    voyageFin = v.getDateFin();
                }
                if (!remplirChamps) {
                    return; // après rotation : les EditText se restaurent seuls
                }
                if (e != null) {
                    etTitre.setText(e.getTitre());
                    etLieu.setText(e.getLieu());
                    etDateEtape.setText(DateUtils.isoToDisplay(e.getDate()));
                    etHeure.setText(e.getHeure());
                    etDescription.setText(e.getDescription());
                    for (int i = 0; i < categorieAdapter.getCount(); i++) {
                        if (String.valueOf(categorieAdapter.getItem(i)).equals(e.getCategorie())) {
                            spCategorie.setSelection(i);
                            break;
                        }
                    }
                } else if (v != null) {
                    etDateEtape.setText(DateUtils.isoToDisplay(v.getDateDebut())); // valeur par défaut
                }
            });
        });
    }

    private void choisirDate() {
        Calendar c = DateUtils.isoToCalendar(DateUtils.displayToIso(etDateEtape.getText().toString()));
        new DatePickerDialog(this, (picker, year, month, day) -> {
            etDateEtape.setText(DateUtils.isoToDisplay(DateUtils.toIso(year, month, day)));
            etDateEtape.setError(null);
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void choisirHeure() {
        int h = 9;
        int m = 0;
        String actuelle = etHeure.getText().toString();
        if (actuelle.matches("\\d{2}:\\d{2}")) {
            h = Integer.parseInt(actuelle.substring(0, 2));
            m = Integer.parseInt(actuelle.substring(3, 5));
        }
        new TimePickerDialog(this, (picker, hour, minute) ->
                etHeure.setText(String.format(Locale.US, "%02d:%02d", hour, minute)), h, m, true).show();
    }

    private void erreur(EditText champ, int messageRes) {
        champ.setError(getString(messageRes));
        champ.requestFocus();
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
    }

    private void enregistrer() {
        String titre = etTitre.getText().toString().trim();
        if (titre.isEmpty()) {
            erreur(etTitre, R.string.erreur_titre);
            return;
        }
        String date = DateUtils.displayToIso(etDateEtape.getText().toString());
        if (date == null) {
            erreur(etDateEtape, R.string.erreur_date_etape);
            return;
        }
        if (voyageDebut != null && voyageFin != null && !DateUtils.isBetween(date, voyageDebut, voyageFin)) {
            erreur(etDateEtape, R.string.erreur_date_hors_voyage);
            return;
        }

        final Etape e = new Etape();
        e.setId(etapeId);
        e.setVoyageId(voyageId);
        e.setTitre(titre);
        e.setLieu(etLieu.getText().toString().trim());
        e.setCategorie(String.valueOf(spCategorie.getSelectedItem()));
        e.setDate(date);
        e.setHeure(etHeure.getText().toString().trim());
        e.setDescription(etDescription.getText().toString().trim());

        progressSave.setVisibility(View.VISIBLE);
        btnEnregistrer.setEnabled(false);
        btnAnnuler.setEnabled(false);
        executor.execute(() -> {
            Context app = getApplicationContext();
            DbHelper db = DbHelper.getInstance(app);
            if (e.getId() < 0) {
                db.insertEtape(e);
            } else {
                db.updateEtape(e);
            }
            runOnUiThread(() -> {
                Toast.makeText(EtapeFormActivity.this, R.string.etape_enregistree, Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }
}
