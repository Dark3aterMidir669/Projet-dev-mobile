package com.emsi.voyageplanner;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.emsi.voyageplanner.model.Etape;
import com.emsi.voyageplanner.util.DateUtils;

import java.util.List;

/** Adaptateur personnalisé pour les étapes de l'itinéraire. */
public class EtapeAdapter extends ArrayAdapter<Etape> {

    private final LayoutInflater inflater;

    private static class ViewHolder {
        TextView heure;
        TextView date;
        TextView titre;
        TextView lieu;
        TextView description;
    }

    public EtapeAdapter(@NonNull Context context, @NonNull List<Etape> data) {
        super(context, 0, data);
        inflater = LayoutInflater.from(context);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View row = convertView;
        ViewHolder h;
        if (row == null) {
            row = inflater.inflate(R.layout.item_etape, parent, false);
            h = new ViewHolder();
            h.heure = row.findViewById(R.id.txtHeure);
            h.date = row.findViewById(R.id.txtDateEtape);
            h.titre = row.findViewById(R.id.txtTitreEtape);
            h.lieu = row.findViewById(R.id.txtLieuEtape);
            h.description = row.findViewById(R.id.txtDescEtape);
            row.setTag(h);
        } else {
            h = (ViewHolder) row.getTag();
        }

        Etape e = getItem(position);
        if (e != null) {
            boolean aHeure = e.getHeure() != null && !e.getHeure().isEmpty();
            h.heure.setText(aHeure ? e.getHeure() : "--:--");
            h.date.setText(DateUtils.shortDisplay(e.getDate()));
            h.titre.setText(e.getTitre());

            StringBuilder sb = new StringBuilder();
            if (e.getCategorie() != null && !e.getCategorie().isEmpty()) {
                sb.append(e.getCategorie());
            }
            if (e.getLieu() != null && !e.getLieu().isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append(e.getLieu());
            }
            h.lieu.setText(sb.toString());
            h.lieu.setVisibility(sb.length() == 0 ? View.GONE : View.VISIBLE);

            boolean aDescription = e.getDescription() != null && !e.getDescription().isEmpty();
            h.description.setText(aDescription ? e.getDescription() : "");
            h.description.setVisibility(aDescription ? View.VISIBLE : View.GONE);
        }
        return row;
    }
}
