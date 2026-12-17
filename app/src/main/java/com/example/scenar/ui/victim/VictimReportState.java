package com.example.scenar.ui.victim;

import com.example.scenar.profile.EmergencyProfile;

import java.util.concurrent.CompletableFuture;

/** Everything the victim flow needs to survive rotation. Owned by the activity, never by a view. */
final class VictimReportState {
    enum Screen { HOME, DETAILS, CONTEXT, REVIEW, DISPATCH }

    Screen screen = Screen.HOME;
    int category;
    String description = "";
    String address = "";
    String allergies = "";
    String medications = "";
    String conditions = "";
    IncidentReview review;
    EmergencyProfile profile = EmergencyProfile.empty();
    boolean profileUnavailable;
    boolean shareLocation;
    boolean shareMedicalFlags;
    boolean simulateContactNotification;
    PracticeDispatch practiceDispatch;
    String voiceNotice = "";
    String locationNotice = "";
    String generationNotice = "";
    boolean generationCanRetry;
    String exportNotice = "";
    VictimReportDraft.Coordinates coordinates;
    VictimReportDraft.Report report;
    CompletableFuture<VictimReportDraft.Report> generation;
    CompletableFuture<Void> export;
    ReportExport pendingExport;

    /** True while a save is being chosen or written; the review must stay put until it finishes. */
    boolean exportBusy() {
        return pendingExport != null || export != null;
    }

    /** Consent is reset whenever the reviewed content or the saved profile changes. */
    void clearConsent() {
        shareLocation = false;
        shareMedicalFlags = false;
        simulateContactNotification = false;
    }
}
