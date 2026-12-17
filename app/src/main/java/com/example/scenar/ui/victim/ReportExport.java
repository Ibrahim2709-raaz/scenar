package com.example.scenar.ui.victim;

import com.example.scenar.model.IncidentReport;

import org.json.JSONException;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/** A reviewed report waiting to be written to a user-chosen file, plus the field list used by both formats. */
record ReportExport(Format format, VictimReportDraft.Report report, IncidentReport reviewed,
                    List<ReportPdf.Field> fields) {

    enum Format {
        PDF("application/pdf", "pdf"),
        JSON("application/json", "json");

        final String mimeType;
        final String extension;

        Format(String mimeType, String extension) {
            this.mimeType = mimeType;
            this.extension = extension;
        }

        String fileName() {
            return "incident-practice-report." + extension;
        }
    }

    static ReportExport of(Format format, VictimReportDraft.Report report, IncidentReport reviewed) {
        return new ReportExport(format, report, reviewed, fields(reviewed, report.input().description()));
    }

    void writeTo(OutputStream output) throws IOException, JSONException {
        if (format == Format.PDF) {
            ReportPdf.write(output, report.generatedAt(), reviewed.getSummary(), fields);
        } else {
            String json = report.toJson(reviewed).toString(2) + "\n";
            output.write(json.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Fields shown in the exported report, in display order. Empty values stay empty. */
    static List<ReportPdf.Field> fields(IncidentReport reviewed, String originalDescription) {
        return Arrays.asList(
                new ReportPdf.Field("Incident type", VictimReportFormat.valueOrEmpty(reviewed.getIncidentType())),
                new ReportPdf.Field("Original description", originalDescription),
                new ReportPdf.Field("People affected", VictimReportFormat.valueOrEmpty(reviewed.getPeopleAffected())),
                new ReportPdf.Field("Critical conditions", String.join("\n", reviewed.getCriticalConditions())),
                new ReportPdf.Field("Hazards", String.join("\n", reviewed.getHazards())),
                new ReportPdf.Field("Address or landmark", VictimReportFormat.valueOrEmpty(reviewed.getLocationDescription())),
                new ReportPdf.Field("Coordinates", VictimReportFormat.coordinates(reviewed.getLatitude(), reviewed.getLongitude())),
                new ReportPdf.Field("Medical flags", String.join("\n", reviewed.getMedicalFlags())),
                new ReportPdf.Field("Missing information", String.join("\n", reviewed.getMissingInformation())),
                new ReportPdf.Field("Uncertainties", String.join("\n", reviewed.getUncertainties())));
    }
}
