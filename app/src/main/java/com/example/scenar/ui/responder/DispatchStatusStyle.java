package com.example.scenar.ui.responder;

import androidx.annotation.ColorRes;

import com.example.scenar.R;
import com.example.scenar.model.DispatchStatus;

/**
 * Display helpers for the shared {@link DispatchStatus}. Holds colours and the order
 * the "advance" button follows; the allowed transitions come from DispatchStatus itself.
 */
public final class DispatchStatusStyle {
    private DispatchStatusStyle() {
    }

    /** Statuses a responder moves through, in order. DRAFT never reaches the dashboard. */
    public static final DispatchStatus[] RESPONDER_STEPS = {
            DispatchStatus.SUBMITTED,
            DispatchStatus.REVIEWING,
            DispatchStatus.DISPATCHED_SIMULATION,
            DispatchStatus.CLOSED
    };

    /** The next step for the advance button, or null when the incident is closed. */
    public static DispatchStatus next(DispatchStatus status) {
        if (status == null) return null;
        switch (status) {
            case DRAFT:
                return DispatchStatus.SUBMITTED;
            case SUBMITTED:
                return DispatchStatus.REVIEWING;
            case REVIEWING:
                return DispatchStatus.DISPATCHED_SIMULATION;
            case DISPATCHED_SIMULATION:
                return DispatchStatus.CLOSED;
            case CLOSED:
            default:
                return null;
        }
    }

    /** Strong colour for a status: text, step fill. Returns a colour resource. */
    @ColorRes
    public static int colorRes(DispatchStatus status) {
        if (status == null) return R.color.scenar_neutral;
        switch (status) {
            case SUBMITTED:
                return R.color.scenar_info;
            case REVIEWING:
                return R.color.scenar_review;
            case DISPATCHED_SIMULATION:
                return R.color.scenar_warning;
            case CLOSED:
                return R.color.scenar_success;
            case DRAFT:
            default:
                return R.color.scenar_neutral;
        }
    }

    /** Soft background for a status pill. Returns a colour resource. */
    @ColorRes
    public static int backgroundColorRes(DispatchStatus status) {
        if (status == null) return R.color.scenar_neutral_container;
        switch (status) {
            case SUBMITTED:
                return R.color.scenar_info_container;
            case REVIEWING:
                return R.color.scenar_review_container;
            case DISPATCHED_SIMULATION:
                return R.color.scenar_warning_container;
            case CLOSED:
                return R.color.scenar_success_container;
            case DRAFT:
            default:
                return R.color.scenar_neutral_container;
        }
    }
}
