package com.example.scenar.ui.victim;

import androidx.annotation.StringRes;

import com.example.scenar.R;
import com.example.scenar.model.IncidentReport;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

final class IncidentReview {
    record Location(String address, Double latitude, Double longitude) {}

    enum Field {
        SUMMARY(R.string.victim_field_summary, R.string.victim_field_summary_hint, 4),
        TYPE(R.string.victim_field_type, R.string.victim_field_type_hint, 1),
        PEOPLE(R.string.victim_field_people, R.string.victim_field_people_hint, 1),
        CONDITIONS(R.string.victim_field_conditions, R.string.victim_field_conditions_hint, 2),
        HAZARDS(R.string.victim_field_hazards, R.string.victim_field_hazards_hint, 2),
        LOCATION(R.string.victim_field_location, R.string.victim_field_location_hint, 1),
        LATITUDE(R.string.victim_field_latitude, R.string.victim_field_latitude_hint, 1),
        LONGITUDE(R.string.victim_field_longitude, R.string.victim_field_longitude_hint, 1),
        MEDICAL(R.string.victim_field_medical, R.string.victim_field_medical_hint, 2),
        MISSING(R.string.victim_field_missing, R.string.victim_field_missing_hint, 2),
        UNCERTAINTIES(R.string.victim_field_uncertainties, R.string.victim_field_uncertainties_hint, 2);

        @StringRes
        final int label;
        @StringRes
        final int hint;
        final int lines;

        Field(@StringRes int label, @StringRes int hint, int lines) {
            this.label = label;
            this.hint = hint;
            this.lines = lines;
        }
    }

    static final class InvalidField extends IllegalArgumentException {
        final Field field;

        InvalidField(Field field, String message) {
            super(message);
            this.field = field;
        }
    }

    private final EnumMap<Field, String> edits = new EnumMap<>(Field.class);

    IncidentReview(IncidentReport initial) {
        setInitial(Field.SUMMARY, initial.getSummary());
        setInitial(Field.TYPE, initial.getIncidentType());
        setInitial(Field.PEOPLE, initial.getPeopleAffected());
        setInitial(Field.CONDITIONS, String.join("\n", initial.getCriticalConditions()));
        setInitial(Field.HAZARDS, String.join("\n", initial.getHazards()));
        setInitial(Field.LOCATION, initial.getLocationDescription());
        setInitial(Field.LATITUDE, initial.getLatitude());
        setInitial(Field.LONGITUDE, initial.getLongitude());
        setInitial(Field.MEDICAL, String.join("\n", initial.getMedicalFlags()));
        setInitial(Field.MISSING, String.join("\n", initial.getMissingInformation()));
        setInitial(Field.UNCERTAINTIES, String.join("\n", initial.getUncertainties()));
    }

    private void setInitial(Field field, Object value) {
        set(field, value == null ? "" : value.toString());
    }

    String get(Field field) {
        return edits.get(field);
    }

    void set(Field field, String value) {
        edits.put(field, value);
    }

    IncidentReport toReport() {
        IncidentReport result = new IncidentReport();
        String summary = value(Field.SUMMARY);
        if (summary == null) throw new InvalidField(Field.SUMMARY, "Enter a summary before continuing.");
        result.setSummary(summary);
        result.setIncidentType(value(Field.TYPE));
        result.setPeopleAffected(peopleAffected());
        result.setCriticalConditions(lines(Field.CONDITIONS));
        result.setHazards(lines(Field.HAZARDS));
        Location location = location();
        result.setLocationDescription(location.address());
        result.setLatitude(location.latitude());
        result.setLongitude(location.longitude());
        result.setMedicalFlags(lines(Field.MEDICAL));
        result.setMissingInformation(lines(Field.MISSING));
        result.setUncertainties(lines(Field.UNCERTAINTIES));
        return result;
    }

    Location location() {
        Double latitude = coordinate(Field.LATITUDE, 90);
        Double longitude = coordinate(Field.LONGITUDE, 180);
        if ((latitude == null) != (longitude == null)) {
            throw new InvalidField(latitude == null ? Field.LATITUDE : Field.LONGITUDE,
                    "Enter both coordinates or clear both.");
        }
        return new Location(value(Field.LOCATION), latitude, longitude);
    }

    private Integer peopleAffected() {
        String value = value(Field.PEOPLE);
        if (value == null) return null;
        try {
            int count = Integer.parseInt(value);
            if (count >= 0) return count;
        } catch (NumberFormatException ignored) {
            // Use the same message for malformed and out-of-range numbers.
        }
        throw new InvalidField(Field.PEOPLE, "Enter a non-negative whole number or leave it blank.");
    }

    private Double coordinate(Field field, int bound) {
        String value = value(field);
        if (value == null) return null;
        try {
            double coordinate = Double.parseDouble(value);
            if (Math.abs(coordinate) <= bound) return coordinate;
        } catch (NumberFormatException ignored) {
            // Report the expected range below.
        }
        throw new InvalidField(field, "Enter a decimal number from -" + bound + " to " + bound + ".");
    }

    private List<String> lines(Field field) {
        List<String> values = new ArrayList<>();
        for (String line : get(field).split("\\R")) {
            String value = line.trim();
            if (!value.isEmpty()) values.add(value);
        }
        return values;
    }

    private String value(Field field) {
        String value = get(field).trim();
        return value.isEmpty() ? null : value;
    }
}
