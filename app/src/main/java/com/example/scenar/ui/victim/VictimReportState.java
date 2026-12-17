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

    /** Replace every field with the values from another state (used to clear the report). */
    void copyFrom(VictimReportState other) {
        screen = other.screen;
        category = other.category;
        description = other.description;
        address = other.address;
        allergies = other.allergies;
        medications = other.medications;
        conditions = other.conditions;
        review = other.review;
        profile = other.profile;
        profileUnavailable = other.profileUnavailable;
        shareLocation = other.shareLocation;
        shareMedicalFlags = other.shareMedicalFlags;
        simulateContactNotification = other.simulateContactNotification;
        practiceDispatch = other.practiceDispatch;
        voiceNotice = other.voiceNotice;
        locationNotice = other.locationNotice;
        generationNotice = other.generationNotice;
        generationCanRetry = other.generationCanRetry;
        exportNotice = other.exportNotice;
        coordinates = other.coordinates;
        report = other.report;
        generation = other.generation;
        export = other.export;
        pendingExport = other.pendingExport;
    }

    /** Consent is reset whenever the reviewed content or the saved profile changes. */
    void clearConsent() {
        shareLocation = false;
        shareMedicalFlags = false;
        simulateContactNotification = false;
    }
}
