package com.emsi.voyageplanner;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.emsi.voyageplanner.db.DbHelper;
import com.emsi.voyageplanner.model.Voyage;
import com.emsi.voyageplanner.util.DateUtils;
import com.emsi.voyageplanner.util.ImageUtils;
import com.emsi.voyageplanner.util.ReminderScheduler;

import java.io.File;
import java.util.Calendar;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran 2 : création / modification d'un voyage (CRUD : Create + Update), avec validation des saisies. */
public class VoyageFormActivity extends AppCompatActivity {

    private static final String STATE_PHOTO = "photo_path";
    private static final String STATE_PENDING = "pending_photo";

    private EditText etDestination, etDateDebut, etDateFin, etBudget, etNotes;
    private Spinner spTransport;
    private RadioGroup rgType;
    private CheckBox cbConfirme;
    private SwitchCompat swRappel;
    private ImageView imgPhoto;
    private Button btnPhoto, btnEnregistrer, btnAnnuler;
    private ProgressBar progressSave;
    private ArrayAdapter<CharSequence> transportAdapter;

    private long voyageId = -1;
    private String photoPath;          // photo actuellement choisie
    private String originalPhotoPath;  // photo déjà enregistrée en base (mode modification)
    private File pendingPhoto;         // fichier en cours de capture par l'appareil photo

    private ActivityResultLauncher<Uri> takePicture;
    private ActivityResultLauncher<String> notifPermission;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voyage_form);

        etDestination = findViewById(R.id.etDestination);
        etDateDebut = findViewById(R.id.etDateDebut);
        etDateFin = findViewById(R.id.etDateFin);
        etBudget = findViewById(R.id.etBudget);
        etNotes = findViewById(R.id.etNotes);
        spTransport = findViewById(R.id.spTransport);
        rgType = findViewById(R.id.rgType);
        cbConfirme = findViewById(R.id.cbConfirme);
        swRappel = findViewById(R.id.swRappel);
        imgPhoto = findViewById(R.id.imgPhoto);
        btnPhoto = findViewById(R.id.btnPhoto);
        btnEnregistrer = findViewById(R.id.btnEnregistrer);
        btnAnnuler = findViewById(R.id.btnAnnuler);
        progressSave = findViewById(R.id.progressSave);

        // Spinner alimenté par un ArrayAdapter (tableau de chaînes dans strings.xml)
        transportAdapter = ArrayAdapter.createFromResource(this, R.array.transports,
                android.R.layout.simple_spinner_item);
        transportAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTransport.setAdapter(transportAdapter);

        // API caméra (Intent implicite via le contrat TakePicture) : fichier privé partagé par FileProvider
        takePicture = registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            if (success && pendingPhoto != null) {
                if (photoPath != null && !photoPath.equals(originalPhotoPath)) {
                    ImageUtils.deleteQuietly(photoPath); // remplace une photo non enregistrée
                }
                photoPath = pendingPhoto.getAbsolutePath();
                afficherPhoto();
            } else if (pendingPhoto != null) {
                ImageUtils.deleteQuietly(pendingPhoto.getAbsolutePath());
            }
            pendingPhoto = null;
        });

        // Permission runtime pour les notifications (Android 13+)
        notifPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (!granted) {
                Toast.makeText(this, R.string.notif_permission_refusee, Toast.LENGTH_LONG).show();
            }
        });
        swRappel.setOnCheckedChangeListener((button, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= 33
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });

        etDateDebut.setOnClickListener(v -> choisirDate(etDateDebut, true));
        etDateFin.setOnClickListener(v -> choisirDate(etDateFin, false));
        btnPhoto.setOnClickListener(v -> prendrePhoto());
        btnAnnuler.setOnClickListener(v -> annuler());
        btnEnregistrer.setOnClickListener(v -> enregistrer());

        voyageId = getIntent().getLongExtra(Constants.EXTRA_VOYAGE_ID, -1);
        if (voyageId >= 0) {
            setTitle(R.string.modifier_voyage);
            if (savedInstanceState == null) {
                chargerVoyage();
            }
        } else {
            setTitle(R.string.nouveau_voyage);
        }

        if (savedInstanceState != null) {
            photoPath = savedInstanceState.getString(STATE_PHOTO);
            String pending = savedInstanceState.getString(STATE_PENDING);
            if (pending != null) {
                pendingPhoto = new File(pending);
            }
            if (voyageId >= 0) {
                chargerVoyageSansChamps();
            }
            afficherPhoto();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PHOTO, photoPath);
        if (pendingPhoto != null) {
            outState.putString(STATE_PENDING, pendingPhoto.getAbsolutePath());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    // ------------------------------------------------------------------ chargement (mode modification)

    private void chargerVoyage() {
        executor.execute(() -> {
            final Voyage v = DbHelper.getInstance(getApplicationContext()).getVoyage(voyageId);
            runOnUiThread(() -> {
                if (v == null || isFinishing() || isDestroyed()) {
                    return;
                }
                etDestination.setText(v.getDestination());
                etDateDebut.setText(DateUtils.isoToDisplay(v.getDateDebut()));
                etDateFin.setText(DateUtils.isoToDisplay(v.getDateFin()));
                etBudget.setText(v.getBudget() == Math.floor(v.getBudget())
                        ? String.valueOf((long) v.getBudget()) : String.valueOf(v.getBudget()));
                etNotes.setText(v.getNotes());
                cbConfirme.setChecked(v.isConfirme());
                swRappel.setChecked(v.isRappel());
                selectionnerTransport(v.getTransport());
                selectionnerType(v.getType());
                originalPhotoPath = v.getPhotoPath();
                photoPath = v.getPhotoPath();
                afficherPhoto();
            });
        });
    }

    /** Après une rotation d'écran, les EditText se restaurent seuls ; on récupère juste la photo d'origine. */
    private void chargerVoyageSansChamps() {
        executor.execute(() -> {
            final Voyage v = DbHelper.getInstance(getApplicationContext()).getVoyage(voyageId);
            if (v != null) {
                originalPhotoPath = v.getPhotoPath();
            }
        });
    }

    private void selectionnerTransport(String transport) {
        for (int i = 0; i < transportAdapter.getCount(); i++) {
            if (String.valueOf(transportAdapter.getItem(i)).equals(transport)) {
                spTransport.setSelection(i);
                return;
            }
        }
    }

    private void selectionnerType(String type) {
        if (getString(R.string.type_affaires).equals(type)) {
            rgType.check(R.id.rbAffaires);
        } else if (getString(R.string.type_famille).equals(type)) {
            rgType.check(R.id.rbFamille);
        } else {
            rgType.check(R.id.rbLoisir);
        }
    }

    private String typeChoisi() {
        int id = rgType.getCheckedRadioButtonId();
        if (id == R.id.rbAffaires) {
            return getString(R.string.type_affaires);
        } else if (id == R.id.rbFamille) {
            return getString(R.string.type_famille);
        }
        return getString(R.string.type_loisir);
    }

    // ------------------------------------------------------------------ dates et photo

    private void choisirDate(final EditText cible, final boolean estDepart) {
        String iso = DateUtils.displayToIso(cible.getText().toString());
        Calendar c = DateUtils.isoToCalendar(iso);
        new DatePickerDialog(this, (picker, year, month, day) -> {
            String choisie = DateUtils.isoToDisplay(DateUtils.toIso(year, month, day));
            cible.setText(choisie);
            cible.setError(null);
            if (estDepart) {
                // Si le retour est vide ou avant le départ, on le cale sur le départ
                String retour = DateUtils.displayToIso(etDateFin.getText().toString());
                String depart = DateUtils.toIso(year, month, day);
                if (retour == null || retour.compareTo(depart) < 0) {
                    etDateFin.setText(choisie);
                }
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void prendrePhoto() {
        File dir = new File(getFilesDir(), "photos");
        if (!dir.exists() && !dir.mkdirs()) {
            Toast.makeText(this, R.string.photo_indisponible, Toast.LENGTH_SHORT).show();
            return;
        }
        pendingPhoto = new File(dir, "voyage_" + System.currentTimeMillis() + ".jpg");
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", pendingPhoto);
        try {
            takePicture.launch(uri);
        } catch (ActivityNotFoundException e) {
            pendingPhoto = null;
            Toast.makeText(this, R.string.photo_indisponible, Toast.LENGTH_LONG).show();
        }
    }

    private void afficherPhoto() {
        if (photoPath == null) {
            imgPhoto.setVisibility(View.GONE);
            return;
        }
        final String path = photoPath;
        executor.execute(() -> {
            final Bitmap bmp = ImageUtils.decodeSampled(path, 900);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (bmp != null) {
                    imgPhoto.setImageBitmap(bmp);
                    imgPhoto.setVisibility(View.VISIBLE);
                } else {
                    imgPhoto.setVisibility(View.GONE);
                }
            });
        });
    }

    // ------------------------------------------------------------------ validation + enregistrement

    private void annuler() {
        if (photoPath != null && !photoPath.equals(originalPhotoPath)) {
            ImageUtils.deleteQuietly(photoPath); // photo prise mais jamais enregistrée
        }
        finish();
    }

    private void erreur(EditText champ, int messageRes) {
        champ.setError(getString(messageRes));
        champ.requestFocus();
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
    }

    private void enregistrer() {
        String destination = etDestination.getText().toString().trim();
        if (destination.length() < 2) {
            erreur(etDestination, R.string.erreur_destination);
            return;
        }
        String debut = DateUtils.displayToIso(etDateDebut.getText().toString());
        if (debut == null) {
            erreur(etDateDebut, R.string.erreur_date_debut);
            return;
        }
        String fin = DateUtils.displayToIso(etDateFin.getText().toString());
        if (fin == null) {
            erreur(etDateFin, R.string.erreur_date_fin);
            return;
        }
        if (!DateUtils.isValidRange(debut, fin)) {
            erreur(etDateFin, R.string.erreur_dates);
            return;
        }
        double budget = 0;
        String budgetTexte = etBudget.getText().toString().trim();
        if (!budgetTexte.isEmpty()) {
            try {
                budget = Double.parseDouble(budgetTexte);
            } catch (NumberFormatException e) {
                erreur(etBudget, R.string.erreur_budget);
                return;
            }
            if (budget < 0) {
                erreur(etBudget, R.string.erreur_budget);
                return;
            }
        }

        final Voyage v = new Voyage();
        v.setId(voyageId);
        v.setDestination(destination);
        v.setDateDebut(debut);
        v.setDateFin(fin);
        v.setBudget(budget);
        v.setTransport(String.valueOf(spTransport.getSelectedItem()));
        v.setType(typeChoisi());
        v.setNotes(etNotes.getText().toString().trim());
        v.setConfirme(cbConfirme.isChecked());
        v.setRappel(swRappel.isChecked());
        v.setPhotoPath(photoPath);

        setEnregistrement(true);
        executor.execute(() -> {
            Context app = getApplicationContext();
            DbHelper db = DbHelper.getInstance(app);
            if (v.getId() < 0) {
                v.setId(db.insertVoyage(v));
            } else {
                db.updateVoyage(v);
                // l'ancienne photo n'est plus utilisée si elle a été remplacée
                if (originalPhotoPath != null && !originalPhotoPath.equals(v.getPhotoPath())) {
                    ImageUtils.deleteQuietly(originalPhotoPath);
                }
            }
            ReminderScheduler.schedule(app, v); // (re)programme ou annule le rappel
            runOnUiThread(() -> {
                Toast.makeText(VoyageFormActivity.this, R.string.voyage_enregistre, Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private void setEnregistrement(boolean enCours) {
        progressSave.setVisibility(enCours ? View.VISIBLE : View.GONE);
        btnEnregistrer.setEnabled(!enCours);
        btnAnnuler.setEnabled(!enCours);
    }
}
