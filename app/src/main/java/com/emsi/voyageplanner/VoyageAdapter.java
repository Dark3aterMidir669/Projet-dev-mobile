package com.emsi.voyageplanner;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.emsi.voyageplanner.model.Voyage;
import com.emsi.voyageplanner.util.DateUtils;

import java.util.List;

/** Adaptateur personnalisé (ArrayAdapter<Voyage>) : lie un Voyage à la ligne item_voyage.xml. */
public class VoyageAdapter extends ArrayAdapter<Voyage> {

    private final LayoutInflater inflater;

    /** Évite de refaire findViewById à chaque appel de getView (recyclage des lignes). */
    private static class ViewHolder {
        TextView destination;
        TextView dates;
        TextView budget;
        TextView type;
        TextView statut;
    }

    public VoyageAdapter(@NonNull Context context, @NonNull List<Voyage> data) {
        super(context, 0, data);
        inflater = LayoutInflater.from(context);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View row = convertView;
        ViewHolder h;
        if (row == null) {
            row = inflater.inflate(R.layout.item_voyage, parent, false);
            h = new ViewHolder();
            h.destination = row.findViewById(R.id.txtDestination);
            h.dates = row.findViewById(R.id.txtDates);
            h.budget = row.findViewById(R.id.txtBudget);
            h.type = row.findViewById(R.id.txtType);
            h.statut = row.findViewById(R.id.txtStatut);
            row.setTag(h);
        } else {
            h = (ViewHolder) row.getTag();
        }

        Voyage v = getItem(position);
        if (v != null) {
            h.destination.setText(v.getDestination());
            h.dates.setText(getContext().getString(R.string.dates_format,
                    DateUtils.isoToDisplay(v.getDateDebut()),
                    DateUtils.isoToDisplay(v.getDateFin()),
                    DateUtils.daysInclusive(v.getDateDebut(), v.getDateFin())));
            h.budget.setText(DateUtils.formatMoney(v.getBudget()));
            h.type.setText(v.getType());

            String today = DateUtils.today();
            int textRes;
            int colorRes;
            if (today.compareTo(v.getDateDebut()) < 0) {
                textRes = R.string.statut_avenir;
                colorRes = R.color.accent;
            } else if (today.compareTo(v.getDateFin()) > 0) {
                textRes = R.string.statut_termine;
                colorRes = R.color.status_confirmed_text;
            } else {
                textRes = R.string.statut_encours;
                colorRes = R.color.status_pending_text;
            }
            h.statut.setText(textRes);
            h.statut.setTextColor(ContextCompat.getColor(getContext(), colorRes));
        }
        return row;
    }
}
