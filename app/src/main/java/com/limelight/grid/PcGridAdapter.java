package com.limelight.grid;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.limelight.PcView;
import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.Collections;
import java.util.Comparator;

public class PcGridAdapter extends GenericGridAdapter<PcView.ComputerObject> {
    public interface Listener {
        void onPrimaryAction(PcView.ComputerObject computer);

        void onResume(PcView.ComputerObject computer);

        void onMore(View card);
    }

    private Listener listener;

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    private void populateActions(View card, PcView.ComputerObject computer) {
        boolean online = computer.details.state == ComputerDetails.State.ONLINE;
        boolean offline = computer.details.state == ComputerDetails.State.OFFLINE;
        boolean paired = computer.details.pairState == PairingManager.PairState.PAIRED;
        boolean running = online && paired && computer.details.runningGameId != 0;

        TextView status = card.findViewById(R.id.pc_status);
        status.setText(offline ? R.string.pc_status_offline : !online ? R.string.pc_status_checking :
                !paired ? R.string.pc_status_unpaired : running ? R.string.pc_status_running : R.string.pc_status_ready);
        status.setTextColor(context.getResources().getColor(
                online ? R.color.athena_online : R.color.athena_text_dim));

        View primary = card.findViewById(R.id.pc_primary);
        primary.setVisibility(online || offline ? View.VISIBLE : View.INVISIBLE);
        ((TextView) card.findViewById(R.id.pc_primary_text)).setText(offline ? R.string.pc_action_wake :
                paired ? R.string.pc_action_open : R.string.pc_action_pair);
        primary.setOnClickListener(v -> listener.onPrimaryAction(computer));

        View resume = card.findViewById(R.id.pc_resume);
        resume.setVisibility(running ? View.VISIBLE : View.GONE);
        resume.setOnClickListener(v -> listener.onResume(computer));
        card.findViewById(R.id.pc_more).setOnClickListener(v -> listener.onMore(card));
    }

    public PcGridAdapter(Context context, PreferenceConfiguration prefs) {
        super(context, getLayoutIdForPreferences(prefs));
    }

    private static int getLayoutIdForPreferences(PreferenceConfiguration prefs) {
        return R.layout.pc_grid_item;
    }

    public void updateLayoutWithPreferences(Context context, PreferenceConfiguration prefs) {
        // This will trigger the view to reload with the new layout
        setLayoutId(getLayoutIdForPreferences(prefs));
    }

    public void addComputer(PcView.ComputerObject computer) {
        itemList.add(computer);
        sortList();
    }

    private void sortList() {
        Collections.sort(itemList, new Comparator<PcView.ComputerObject>() {
            @Override
            public int compare(PcView.ComputerObject lhs, PcView.ComputerObject rhs) {
                return lhs.details.name.toLowerCase().compareTo(rhs.details.name.toLowerCase());
            }
        });
    }

    public boolean removeComputer(PcView.ComputerObject computer) {
        return itemList.remove(computer);
    }

    @Override
    public void populateView(View parentView, ImageView imgView, RelativeLayout gridMask, ProgressBar prgView, TextView txtView, ImageView overlayView, PcView.ComputerObject obj) {
        populateActions(parentView, obj);

        imgView.setImageResource(R.drawable.ic_computer);
        if (obj.details.state == ComputerDetails.State.ONLINE) {
            imgView.setAlpha(1.0f);
        }
        else {
            imgView.setAlpha(0.4f);
        }

        if (obj.details.state == ComputerDetails.State.UNKNOWN) {
            prgView.setVisibility(View.VISIBLE);
        }
        else {
            prgView.setVisibility(View.INVISIBLE);
        }

        txtView.setText(obj.details.name);
        if (obj.details.state == ComputerDetails.State.ONLINE) {
            txtView.setAlpha(1.0f);
        }
        else {
            txtView.setAlpha(0.4f);
        }

        if (obj.details.state == ComputerDetails.State.OFFLINE) {
            overlayView.setImageResource(R.drawable.ic_pc_offline);
            overlayView.setAlpha(0.4f);
            overlayView.setVisibility(View.VISIBLE);
        }
        // We must check if the status is exactly online and unpaired
        // to avoid colliding with the loading spinner when status is unknown
        else if (obj.details.state == ComputerDetails.State.ONLINE &&
                obj.details.pairState == PairingManager.PairState.NOT_PAIRED) {
            overlayView.setImageResource(R.drawable.ic_lock);
            overlayView.setAlpha(1.0f);
            overlayView.setVisibility(View.VISIBLE);
        }
        else {
            overlayView.setVisibility(View.GONE);
        }
    }
}
