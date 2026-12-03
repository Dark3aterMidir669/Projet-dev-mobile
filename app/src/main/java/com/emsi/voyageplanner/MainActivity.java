package com.emsi.voyageplanner;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.emsi.voyageplanner.db.DbHelper;
import com.emsi.voyageplanner.model.Voyage;
import com.emsi.voyageplanner.util.ImageUtils;
import com.emsi.voyageplanner.util.ReminderScheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Écran 1 : liste des voyages (ListView + adaptateur personnalisé), recherche, tri, menu contextuel. */
public class MainActivity extends AppCompatActivity {

    private static final int MENU_EDIT = 1;
    private static final int MENU_DELETE = 2;

    private ListView listVoyages;
    private ProgressBar progressBar;
    private TextView txtVide;
    private EditText etRecherche;
    private VoyageAdapter adapter;

    private final List<Voyage> tous = new ArrayList<>();      // tous les voyages chargés depuis SQLite
    private final List<Voyage> affiches = new ArrayList<>();  // voyages après filtre de recherche
    private String tri = DbHelper.SORT_DATE;

    // Thread secondaire : les accès SQLite ne bloquent jamais l'interface
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        listVoyages = findViewById(R.id.listVoyages);
        progressBar = findViewById(R.id.progressBar);
        txtVide = findViewById(R.id.txtVide);
        etRecherche = findViewById(R.id.etRecherche);
        Button btnNouveau = findViewById(R.id.btnNouveau);

        adapter = new VoyageAdapter(this, affiches);
        listVoyages.setAdapter(adapter);

        // Clic : ouvre le détail et transmet l'id du voyage avec un Intent explicite
        listVoyages.setOnItemClickListener((parent, view, position, id) -> {
            Voyage v = adapter.getItem(position);
            if (v != null) {
                Intent intent = new Intent(MainActivity.this, VoyageDetailActivity.class);
                intent.putExtra(Constants.EXTRA_VOYAGE_ID, v.getId());
                startActivity(intent);
            }
        });
        registerForContextMenu(listVoyages); // appui long : modifier / supprimer

        btnNouveau.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, VoyageFormActivity.class)));

        etRecherche.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                appliquerFiltre();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        chargerVoyages();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    // ------------------------------------------------------------------ données

    /** Charge les voyages dans un thread secondaire pendant que la ProgressBar tourne. */
    private void chargerVoyages() {
        progressBar.setVisibility(View.VISIBLE);
        final String ordre = tri;
        executor.execute(() -> {
            final List<Voyage> resultat = DbHelper.getInstance(getApplicationContext()).getVoyages(ordre);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tous.clear();
                tous.addAll(resultat);
                appliquerFiltre();
                progressBar.setVisibility(View.GONE);
            });
        });
    }

    private void appliquerFiltre() {
        String q = etRecherche.getText().toString().trim().toLowerCase(Locale.getDefault());
        affiches.clear();
        for (Voyage v : tous) {
            if (q.isEmpty() || v.getDestination().toLowerCase(Locale.getDefault()).contains(q)) {
                affiches.add(v);
            }
        }
        adapter.notifyDataSetChanged();
        txtVide.setVisibility(affiches.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void supprimerVoyage(final Voyage v) {
        progressBar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            Context app = getApplicationContext();
            DbHelper.getInstance(app).deleteVoyage(v.getId()); // les étapes partent en cascade
            ReminderScheduler.cancel(app, v.getId());
            ImageUtils.deleteQuietly(v.getPhotoPath());
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, R.string.voyage_supprime, Toast.LENGTH_SHORT).show();
                if (!isFinishing() && !isDestroyed()) {
                    chargerVoyages();
                }
            });
        });
    }

    // ------------------------------------------------------------------ menus et dialogues

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        // (if/else plutôt que switch : les R.id ne sont plus des constantes avec AGP 8)
        if (id == R.id.action_tri_date) {
            tri = DbHelper.SORT_DATE;
            chargerVoyages();
            return true;
        } else if (id == R.id.action_tri_budget) {
            tri = DbHelper.SORT_BUDGET;
            chargerVoyages();
            return true;
        } else if (id == R.id.action_tri_destination) {
            tri = DbHelper.SORT_DESTINATION;
            chargerVoyages();
            return true;
        } else if (id == R.id.action_apropos) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.app_name)
                    .setMessage(R.string.apropos_message)
                    .setPositiveButton(R.string.ok, null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        if (v.getId() == R.id.listVoyages) {
            menu.setHeaderTitle(R.string.actions);
            menu.add(Menu.NONE, MENU_EDIT, 0, R.string.modifier);
            menu.add(Menu.NONE, MENU_DELETE, 1, R.string.supprimer);
        }
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        if (info == null) {
            return super.onContextItemSelected(item);
        }
        Voyage v = adapter.getItem(info.position);
        if (v == null) {
            return true;
        }
        if (item.getItemId() == MENU_EDIT) {
            Intent intent = new Intent(this, VoyageFormActivity.class);
            intent.putExtra(Constants.EXTRA_VOYAGE_ID, v.getId());
            startActivity(intent);
            return true;
        } else if (item.getItemId() == MENU_DELETE) {
            confirmerSuppression(v);
            return true;
        }
        return super.onContextItemSelected(item);
    }

    /** Boîte de dialogue de confirmation avant suppression. */
    private void confirmerSuppression(final Voyage v) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.confirmer_suppression)
                .setMessage(getString(R.string.confirmer_suppression_voyage, v.getDestination()))
                .setPositiveButton(R.string.supprimer, (dialog, which) -> supprimerVoyage(v))
                .setNegativeButton(R.string.annuler, null)
                .show();
    }
}
