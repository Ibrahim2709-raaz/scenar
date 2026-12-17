package com.example.scenar.ui.responder;

import androidx.annotation.ColorRes;

import com.example.scenar.R;
import com.example.scenar.model.IncidentReport;

public enum PriorityLevel {
    CRITICAL("CRITICAL PRIORITY", R.color.scenar_critical, R.color.scenar_critical_container),
    HIGH("HIGH PRIORITY", R.color.scenar_high, R.color.scenar_high_container),
    MEDIUM("MEDIUM PRIORITY", R.color.scenar_warning, R.color.scenar_warning_container),
    LOW("LOW PRIORITY", R.color.scenar_success, R.color.scenar_success_container);

    private final String label;
    @ColorRes
    private final int colorRes;
    @ColorRes
    private final int backgroundColorRes;

    PriorityLevel(String label, @ColorRes int colorRes, @ColorRes int backgroundColorRes) {
        this.label = label;
        this.colorRes = colorRes;
        this.backgroundColorRes = backgroundColorRes;
    }

    public String getLabel() {
        return label;
    }

    @ColorRes
    public int getColorRes() {
        return colorRes;
    }

    @ColorRes
    public int getBackgroundColorRes() {
        return backgroundColorRes;
    }

    public static PriorityLevel calculate(IncidentReport report) {
        if (report == null) return MEDIUM;
        if (!report.getCriticalConditions().isEmpty()) {
            return CRITICAL;
        }
        if (report.getPeopleAffected() != null && report.getPeopleAffected() >= 2) {
            return HIGH;
        }
        for (String hazard : report.getHazards()) {
            String lower = hazard.toLowerCase();
            if (lower.contains("fire") || lower.contains("smoke") || lower.contains("gas") || lower.contains("collapse")) {
                return HIGH;
            }
        }
        return MEDIUM;
    }
}
