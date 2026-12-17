package com.example.scenar.ui.victim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.scenar.model.IncidentReport;

import org.junit.Test;

import java.time.Instant;
import java.util.concurrent.CompletionException;

public final class VictimReportFormatTest {

    @Test
    public void providedFallsBackForMissingOrBlankValues() {
        assertEquals("Not provided", VictimReportFormat.provided(null));
        assertEquals("Not provided", VictimReportFormat.provided("   "));
        assertEquals("3", VictimReportFormat.provided(3));
    }

    @Test
    public void coordinatesNeedBothParts() {
        assertEquals("", VictimReportFormat.coordinates(50.67, null));
        assertEquals("", VictimReportFormat.coordinates(null, -120.33));
        assertEquals("50.67450, -120.32730", VictimReportFormat.coordinates(50.6745, -120.3273));
    }

    @Test
    public void capturedCoordinatesIncludeRoundedAccuracyWhenKnown() {
        assertEquals("50.67450, -120.32730",
                VictimReportFormat.coordinates(new VictimReportDraft.Coordinates(50.6745, -120.3273, null)));
        assertEquals("50.67450, -120.32730 · accuracy about 13 m",
                VictimReportFormat.coordinates(new VictimReportDraft.Coordinates(50.6745, -120.3273, 12.6f)));
    }

    @Test
    public void reportNeedsANonBlankSummaryWithinTheLimit() {
        assertFalse(VictimReportFormat.isUsable(null));
        assertFalse(VictimReportFormat.isUsable(report(null)));
        assertFalse(VictimReportFormat.isUsable(report("  ")));
        assertFalse(VictimReportFormat.isUsable(report("x".repeat(VictimReportFormat.SUMMARY_LIMIT + 1))));
        assertTrue(VictimReportFormat.isUsable(report("Smoke in the hallway.")));
    }

    @Test
    public void validationFailuresKeepTheirMessage() {
        Throwable wrapped = new CompletionException(new IllegalArgumentException("Description is too long."));
        assertEquals("Description is too long. Your entered details are still available.",
                VictimReportFormat.generationFailureMessage(wrapped));
    }

    @Test
    public void otherFailuresUseTheGenericMessage() {
        assertEquals("The report could not be generated. Your entered details are still available. Please try again.",
                VictimReportFormat.generationFailureMessage(new CompletionException(new RuntimeException("socket"))));
        assertEquals("The report could not be generated. Your entered details are still available. Please try again.",
                VictimReportFormat.generationFailureMessage(new IllegalArgumentException(" ")));
    }

    private static VictimReportDraft.Report report(String summary) {
        IncidentReport incident = new IncidentReport();
        incident.setSummary(summary);
        VictimReportDraft.Input input = new VictimReportDraft.Input("medical", "Description", "", null,
                new VictimReportDraft.MedicalProfile("", "", ""));
        return new VictimReportDraft.Report(input, incident, Instant.EPOCH, VictimReportDraft.GenerationSource.AI, "");
    }
}
