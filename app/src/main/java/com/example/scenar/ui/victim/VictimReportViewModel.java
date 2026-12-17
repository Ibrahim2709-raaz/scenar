package com.example.scenar.ui.victim;

import androidx.lifecycle.ViewModel;

/** Keeps the victim report state across rotation and other configuration changes. */
public final class VictimReportViewModel extends ViewModel {
    final VictimReportState state = new VictimReportState();

    VictimReportState reset() {
        state.copyFrom(new VictimReportState());
        return state;
    }
}
