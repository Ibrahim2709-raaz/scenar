package com.example.scenar.ui.victim;

import static org.junit.Assert.assertEquals;

import com.example.scenar.model.IncidentReport;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public final class ReportExportTest {

    @Test
    public void fieldsKeepTheirOrderAndJoinListsByLine() {
        IncidentReport reviewed = new IncidentReport();
        reviewed.setIncidentType("Fire or smoke");
        reviewed.setPeopleAffected(2);
        reviewed.setHazards(Arrays.asList("Smoke", "Blocked exit"));
        reviewed.setLocationDescription("Practice Hall");
        reviewed.setLatitude(50.6745);
        reviewed.setLongitude(-120.3273);

        List<ReportPdf.Field> fields = ReportExport.fields(reviewed, "Smoke near the stairs.");

        assertEquals(Arrays.asList("Incident type", "Original description", "People affected",
                        "Critical conditions", "Hazards", "Address or landmark", "Coordinates",
                        "Medical flags", "Missing information", "Uncertainties"),
                fields.stream().map(ReportPdf.Field::label).toList());
        assertEquals("Fire or smoke", fields.get(0).value());
        assertEquals("Smoke near the stairs.", fields.get(1).value());
        assertEquals("2", fields.get(2).value());
        assertEquals("Smoke\nBlocked exit", fields.get(4).value());
        assertEquals("50.67450, -120.32730", fields.get(6).value());
    }

    @Test
    public void unknownValuesStayEmpty() {
        List<ReportPdf.Field> fields = ReportExport.fields(new IncidentReport(), "Description");
        assertEquals("", fields.get(0).value());
        assertEquals("", fields.get(2).value());
        assertEquals("", fields.get(5).value());
        assertEquals("", fields.get(6).value());
    }

    @Test
    public void fileNamesMatchTheFormat() {
        assertEquals("incident-practice-report.pdf", ReportExport.Format.PDF.fileName());
        assertEquals("incident-practice-report.json", ReportExport.Format.JSON.fileName());
        assertEquals("application/pdf", ReportExport.Format.PDF.mimeType);
    }
}
