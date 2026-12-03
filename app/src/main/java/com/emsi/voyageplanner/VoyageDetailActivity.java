package com.emsi.voyageplanner;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.emsi.voyageplanner.db.DbHelper;
import com.emsi.voyageplanner.model.Etape;
import com.emsi.voyageplanner.model.Voyage;
import com.emsi.voyageplanner.net.WeatherService;
import com.emsi.voyageplanner.util.DateUtils;
import com.emsi.voyageplanner.util.ImageUtils;
import com.emsi.voyageplanner.util.ReminderScheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Écran 3 : détail d'un voyage, itinéraire (liste des étapes), météo (API REST),
 * partage (Intent implicite), carte (Intent implicite), notification de test.
 */
public class VoyageDetailActivity extends AppCompatActivity {

    private static final int MENU_CARTE = 1;
    private static final int MENU_EDIT = 2;
    private static final int MENU_DELETE = 3;

    private long voyageId;
    private Voyage voyage;
    private final List<Etape> etapes = new ArrayList<>();
    private EtapeAdapter adapter;
    private String meteoDestination; // destination pour laquelle la météo a été chargée

    private ListView listEtapes;
    private ImageView imgPhoto;
    private TextView txtTitre, valDates, valBudget, valTransport, valType, valStatut, valRappel, valNotes;
    private TextView txtMeteo, txtAucuneEtape;
    private ProgressBar progressMeteo;
    private Button btnMeteo;

    private ActivityResultLauncher<String> notifPermission;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        voyageId = getIntent().getLongExtra(Constants.EXTRA_VOYAGE_ID, -1);
        if (voyageId < 0) {
            finish();
            return;
        }
        setContentView(R.layout.activity_voyage_detail);
        ActionBar bar = getSupportActionBar();
        if (bar != null) {
            bar.setDisplayHomeAsUpEnabled(true);
        }

        listEtapes = findViewById(R.id.listEtapes);

        // En-tête de la ListView : informations du voyage (ajouté AVANT setAdapter)
        View header = getLayoutInflater().inflate(R.layout.header_voyage_detail, listEtapes, false);
        listEtapes.addHeaderView(header, null, false);
        imgPhoto = header.findViewById(R.id.imgPhoto);
        txtTitre = header.findViewById(R.id.txtTitre);
        valDates = header.findViewById(R.id.valDates);
        valBudget = header.findViewById(R.id.valBudget);
        valTransport = header.findViewById(R.id.valTransport);
        valType = header.findViewById(R.id.valType);
        valStatut = header.findViewById(R.id.valStatut);
        valRappel = header.findViewById(R.id.valRappel);
        valNotes = header.findViewById(R.id.valNotes);
        txtMeteo = header.findViewById(R.id.txtMeteo);
        progressMeteo = header.findViewById(R.id.progressMeteo);
        btnMeteo = header.findViewById(R.id.btnMeteo);
        txtAucuneEtape = header.findViewById(R.id.txtAucuneEtape);

        adapter = new EtapeAdapter(this, etapes);
        listEtapes.setAdapter(adapter);

        listEtapes.setOnItemClickListener((parent, view, position, id) -> {
            Object o = parent.getItemAtPosition(position);
            if (o instanceof Etape) {
                ouvrirFormulaireEtape(((Etape) o).getId());
            }
        });
        registerForContextMenu(listEtapes);

        findViewById(R.id.btnAjouterEtape).setOnClickListener(v -> ouvrirFormulaireEtape(-1));
        findViewById(R.id.btnPartager).setOnClickListener(v -> partager());
        btnMeteo.setOnClickListener(v -> chargerMeteo());

        notifPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) {
                envoyerNotificationTest();
            } else {
                Toast.makeText(this, R.string.notif_permission_refusee, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (voyageId >= 0) {
            charger();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    // ------------------------------------------------------------------ chargement des données

    private void charger() {
        executor.execute(() -> {
            Context app = getApplicationContext();
            DbHelper db = DbHelper.getInstance(app);
            final Voyage v = db.getVoyage(voyageId);
            final List<Etape> liste = v == null ? new ArrayList<Etape>() : db.getEtapes(voyageId);
            final Bitmap photo = v == null ? null : ImageUtils.decodeSampled(v.getPhotoPath(), 900);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (v == null) { // le voyage a été supprimé
                    finish();
                    return;
                }
                voyage = v;
                etapes.clear();
                etapes.addAll(liste);
                adapter.notifyDataSetChanged();
                afficher(photo);
                if (!v.getDestination().equals(meteoDestination)) {
                    chargerMeteo();
                }
            });
        });
    }

    private void afficher(Bitmap photo) {
        setTitle(voyage.getDestination());
        txtTitre.setText(voyage.getDestination());
        valDates.setText(getString(R.string.dates_format,
                DateUtils.isoToDisplay(voyage.getDateDebut()),
                DateUtils.isoToDisplay(voyage.getDateFin()),
                DateUtils.daysInclusive(voyage.getDateDebut(), voyage.getDateFin())));
        valBudget.setText(DateUtils.formatMoney(voyage.getBudget()));
        valTransport.setText(voyage.getTransport());
        valType.setText(voyage.getType());
        valStatut.setText(voyage.isConfirme() ? R.string.confirme : R.string.en_attente);
        valRappel.setText(voyage.isRappel() ? R.string.oui : R.string.non);
        String notes = voyage.getNotes();
        valNotes.setText(notes == null || notes.isEmpty() ? "—" : notes);
        txtAucuneEtape.setVisibility(etapes.isEmpty() ? View.VISIBLE : View.GONE);
        if (photo != null) {
            imgPhoto.setImageBitmap(photo);
            imgPhoto.setVisibility(View.VISIBLE);
        } else {
            imgPhoto.setVisibility(View.GONE);
        }
    }

    // ------------------------------------------------------------------ météo (API REST, thread secondaire)

    private void chargerMeteo() {
        if (voyage == null) {
            return;
        }
        final String destination = voyage.getDestination();
        meteoDestination = destination;
        progressMeteo.setVisibility(View.VISIBLE);
        btnMeteo.setEnabled(false);
        txtMeteo.setText(R.string.meteo_chargement);
        WeatherService.fetch(this, destination, new WeatherService.Callback() {
            @Override
            public void onSuccess(WeatherService.WeatherInfo info) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressMeteo.setVisibility(View.GONE);
                btnMeteo.setEnabled(true);
                txtMeteo.setText(getString(R.string.meteo_resultat,
                        info.ville, info.description, info.temperature, info.vent));
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressMeteo.setVisibility(View.GONE);
                btnMeteo.setEnabled(true);
                txtMeteo.setText(message);
                meteoDestination = null; // permet de réessayer au prochain retour sur l'écran
            }
        });
    }

    // ------------------------------------------------------------------ navigation et Intents

    private void ouvrirFormulaireEtape(long etapeId) {
        Intent intent = new Intent(this, EtapeFormActivity.class);
        intent.putExtra(Constants.EXTRA_VOYAGE_ID, voyageId);
        intent.putExtra(Constants.EXTRA_ETAPE_ID, etapeId);
        startActivity(intent);
    }

    /** Intent implicite ACTION_SEND : partage l'itinéraire par n'importe quelle application. */
    private void partager() {
        if (voyage == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.partage_entete,
                voyage.getDestination(),
                DateUtils.isoToDisplay(voyage.getDateDebut()),
                DateUtils.isoToDisplay(voyage.getDateFin()),
                DateUtils.formatMoney(voyage.getBudget()),
                voyage.getTransport()));
        sb.append('\n');
        if (etapes.isEmpty()) {
            sb.append(getString(R.string.partage_aucune_etape)).append('\n');
        }
        for (Etape e : etapes) {
            String heure = e.getHeure() == null ? "" : e.getHeure();
            String lieu = e.getLieu() == null ? "" : e.getLieu();
            sb.append(getString(R.string.partage_etape,
                    DateUtils.shortDisplay(e.getDate()), heure, e.getTitre(), lieu)).append('\n');
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.partage_sujet, voyage.getDestination()));
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, getString(R.string.partager_via)));
    }

    /** Intent implicite ACTION_VIEW (geo:) : ouvre l'application de cartes ; sinon, le navigateur. */
    private void voirSurCarte(Etape e) {
        String lieu = e.getLieu() == null || e.getLieu().isEmpty() ? e.getTitre() : e.getLieu();
        String requete = lieu + ", " + voyage.getDestination();
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(requete))));
        } catch (ActivityNotFoundException ex) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(requete))));
            } catch (ActivityNotFoundException ex2) {
                Toast.makeText(this, R.string.carte_indisponible, Toast.LENGTH_LONG).show();
            }
        }
    }

    // ------------------------------------------------------------------ notification de test (BroadcastReceiver)

    private void testerNotification() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        envoyerNotificationTest();
    }

    private void envoyerNotificationTest() {
        if (voyage != null) {
            ReminderScheduler.sendTest(this, voyage);
            Toast.makeText(this, R.string.notif_test_envoyee, Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------------ menus et dialogues

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_detail, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_modifier) {
            Intent intent = new Intent(this, VoyageFormActivity.class);
            intent.putExtra(Constants.EXTRA_VOYAGE_ID, voyageId);
            startActivity(intent);
            return true;
        } else if (id == R.id.action_tester_notif) {
            testerNotification();
            return true;
        } else if (id == R.id.action_supprimer) {
            confirmerSuppressionVoyage();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        if (v.getId() == R.id.listEtapes) {
            AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
            Object o = listEtapes.getItemAtPosition(info.position);
            if (!(o instanceof Etape)) {
                return; // appui long sur l'en-tête : pas de menu
            }
            menu.setHeaderTitle(((Etape) o).getTitre());
            menu.add(Menu.NONE, MENU_CARTE, 0, R.string.voir_carte);
            menu.add(Menu.NONE, MENU_EDIT, 1, R.string.modifier);
            menu.add(Menu.NONE, MENU_DELETE, 2, R.string.supprimer);
        }
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        if (info == null) {
            return super.onContextItemSelected(item);
        }
        Object o = listEtapes.getItemAtPosition(info.position);
        if (!(o instanceof Etape)) {
            return true;
        }
        Etape e = (Etape) o;
        if (item.getItemId() == MENU_CARTE) {
            voirSurCarte(e);
            return true;
        } else if (item.getItemId() == MENU_EDIT) {
            ouvrirFormulaireEtape(e.getId());
            return true;
        } else if (item.getItemId() == MENU_DELETE) {
            confirmerSuppressionEtape(e);
            return true;
        }
        return super.onContextItemSelected(item);
    }

    private void confirmerSuppressionEtape(final Etape e) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.confirmer_suppression)
                .setMessage(getString(R.string.confirmer_suppression_etape, e.getTitre()))
                .setPositiveButton(R.string.supprimer, (dialog, which) -> executor.execute(() -> {
                    DbHelper.getInstance(getApplicationContext()).deleteEtape(e.getId());
                    runOnUiThread(() -> {
                        Toast.makeText(this, R.string.etape_supprimee, Toast.LENGTH_SHORT).show();
                        if (!isFinishing() && !isDestroyed()) {
                            charger();
                        }
                    });
                }))
                .setNegativeButton(R.string.annuler, null)
                .show();
    }

    private void confirmerSuppressionVoyage() {
        if (voyage == null) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.confirmer_suppression)
                .setMessage(getString(R.string.confirmer_suppression_voyage, voyage.getDestination()))
                .setPositiveButton(R.string.supprimer, (dialog, which) -> executor.execute(() -> {
                    Context app = getApplicationContext();
                    DbHelper.getInstance(app).deleteVoyage(voyageId);
                    ReminderScheduler.cancel(app, voyageId);
                    ImageUtils.deleteQuietly(voyage.getPhotoPath());
                    runOnUiThread(() -> {
                        Toast.makeText(this, R.string.voyage_supprime, Toast.LENGTH_SHORT).show();
                        finish();
                    });
                }))
                .setNegativeButton(R.string.annuler, null)
                .show();
    }
}
