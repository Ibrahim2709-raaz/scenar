package com.example.scenar.ui.victim;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.LayoutRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.scenar.R;
import com.example.scenar.ai.IncidentAiService;
import com.example.scenar.ai.IncidentAiServiceFactory;
import com.example.scenar.model.DispatchRecord;
import com.example.scenar.model.IncidentReport;
import com.example.scenar.model.SharingConsent;
import com.example.scenar.profile.EmergencyProfile;
import com.example.scenar.profile.EmergencyProfileRepository;
import com.example.scenar.profile.ProfileStorageException;
import com.example.scenar.repository.IncidentRepository;
import com.example.scenar.repository.SimulatedDispatchRepository;
import com.example.scenar.ui.profile.ProfileActivity;
import com.example.scenar.ui.victim.VictimReportState.Screen;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/**
 * Practice victim report flow: home, incident details, location and medical context, review,
 * and the simulated handoff. Each step has its own layout; state lives in {@link VictimReportViewModel}.
 */
public final class VictimReportActivity extends AppCompatActivity {
    public static final String EXTRA_DISPATCH_ID = "com.example.scenar.extra.DISPATCH_ID";
    private static final int DESCRIPTION_LIMIT = 2500;
    private static final String[] CATEGORIES = {
            "unspecified", "medical", "injury", "fire", "personal-safety", "other"
    };

    private VictimReportViewModel viewModel;
    private VictimReportState draft;
    private final IncidentAiService incidentAiService =
            IncidentAiServiceFactory.createConfiguredService();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private DeviceLocator locator;

    private MaterialToolbar toolbar;
    private LinearProgressIndicator stepProgress;
    private ScrollView scroll;
    private LinearLayout content;
    private final EnumMap<IncidentReview.Field, TextInputEditText> reviewFields =
            new EnumMap<>(IncidentReview.Field.class);
    private TextInputEditText descriptionField;
    private TextView voiceStatus;
    private TextView locationStatus;
    private TextView generationStatus;
    private LinearProgressIndicator generationProgress;
    private MaterialButton retryGenerationButton;
    private TextView exportStatus;
    private MaterialButton locateButton;
    private MaterialButton clearLocationButton;
    private MaterialButton generateButton;
    private MaterialButton pdfButton;
    private MaterialButton jsonButton;

    private final ActivityResultLauncher<Intent> speechLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::onSpeechResult);
    private final ActivityResultLauncher<String[]> locationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), granted -> onLocationPermissionResult());
    private final ActivityResultLauncher<Intent> exportLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::onExportLocationChosen);
    private final ActivityResultLauncher<Intent> profileLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (draft.screen == Screen.REVIEW) render();
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_victim_report);

        viewModel = new ViewModelProvider(this).get(VictimReportViewModel.class);
        draft = viewModel.state;
        locator = new DeviceLocator(this, handler, new DeviceLocator.Listener() {
            @Override
            public void onLocationMessage(String message) {
                locationMessage(message);
            }

            @Override
            public void onCoordinates(VictimReportDraft.Coordinates coordinates) {
                draft.coordinates = coordinates;
                locationMessage(getString(R.string.victim_msg_coordinates_added));
            }
        });

        toolbar = findViewById(R.id.victim_toolbar);
        stepProgress = findViewById(R.id.victim_step_progress);
        scroll = findViewById(R.id.victim_scroll);
        content = findViewById(R.id.victim_content);
        getOnBackPressedDispatcher().addCallback(this, stepBack);
        toolbar.setNavigationOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());

        View root = findViewById(R.id.victim_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            var edges = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(edges.left, edges.top, edges.right, edges.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        render();
        if (draft.generation != null) observeGeneration(draft.generation);
        if (draft.export != null) observeExport(draft.export);
    }

    @Override
    protected void onDestroy() {
        if (locator.isRunning()) {
            cancelLocation();
            draft.locationNotice = getString(R.string.victim_msg_location_request_ended_try_again);
        }
        super.onDestroy();
    }

    private void go(Screen next) {
        View focused = getCurrentFocus();
        if (focused != null) {
            getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(focused.getWindowToken(), 0);
        }
        if (draft.screen == Screen.CONTEXT && next != Screen.CONTEXT) {
            if (locator.isRunning()) draft.locationNotice = "";
            cancelLocation();
        }
        draft.screen = next;
        render();
        scroll.scrollTo(0, 0);
    }

    /**
     * Back steps through the flow (review → context → details → home). On the first screen the
     * callback is disabled, so the system handles back and the predictive-back animation plays.
     */
    private final OnBackPressedCallback stepBack = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            switch (draft.screen) {
                case DISPATCH -> go(Screen.REVIEW);
                case REVIEW -> {
                    if (!draft.exportBusy()) go(Screen.CONTEXT);
                }
                case CONTEXT -> backToDetails();
                case DETAILS -> backToHome();
                case HOME -> {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        }
    };

    // ---------------------------------------------------------------------------------------------
    // Rendering

    private void render() {
        content.removeAllViews();
        reviewFields.clear();
        updateChrome();
        stepBack.setEnabled(draft.screen != Screen.HOME);
        switch (draft.screen) {
            case HOME -> showHome();
            case DETAILS -> showDetails();
            case CONTEXT -> showContext();
            case REVIEW -> showReview();
            case DISPATCH -> showDispatchStatus();
        }
    }

    /** Toolbar title and the three-step progress bar. */
    private void updateChrome() {
        int step = switch (draft.screen) {
            case HOME -> 0;
            case DETAILS -> 1;
            case CONTEXT -> 2;
            case REVIEW, DISPATCH -> 3;
        };
        toolbar.setTitle(R.string.victim_toolbar_title);
        toolbar.setSubtitle(R.string.victim_toolbar_subtitle);
        stepProgress.setVisibility(draft.screen == Screen.HOME ? View.INVISIBLE : View.VISIBLE);
        stepProgress.setProgressCompat(step, true);
        stepProgress.setContentDescription(step == 0 ? null : getString(R.string.victim_step_progress, step));
        String title = switch (draft.screen) {
            case HOME -> getString(R.string.victim_home_title);
            case DETAILS -> getString(R.string.victim_details_title);
            case CONTEXT -> getString(R.string.victim_context_title);
            case REVIEW -> getString(R.string.victim_review_title);
            case DISPATCH -> getString(R.string.victim_dispatch_title);
        };
        setTitle(getString(R.string.victim_window_title, title));
        ViewCompat.setAccessibilityPaneTitle(content, title);
    }

    private View inflateStep(@LayoutRes int layout) {
        return LayoutInflater.from(this).inflate(layout, content, true);
    }

    private void showHome() {
        View step = inflateStep(R.layout.victim_step_home);
        step.findViewById(R.id.victim_start_button).setOnClickListener(view -> go(Screen.DETAILS));
    }

    private void showDetails() {
        View step = inflateStep(R.layout.victim_step_details);

        MaterialAutoCompleteTextView category = step.findViewById(R.id.victim_category_input);
        String[] categoryLabels = getResources().getStringArray(R.array.victim_category_labels);
        category.setSimpleItems(categoryLabels);
        category.setText(categoryLabels[draft.category], false);
        category.setOnItemClickListener((parent, view, position, id) -> draft.category = position);

        descriptionField = field(step.findViewById(R.id.victim_description_container),
                getString(R.string.victim_msg_description_required), draft.description, getString(R.string.victim_msg_type_what_happened_here), 4,
                DESCRIPTION_LIMIT, value -> draft.description = value);
        TextInputLayout descriptionLayout = layoutOf(descriptionField);
        descriptionLayout.setCounterEnabled(true);
        descriptionLayout.setCounterMaxLength(DESCRIPTION_LIMIT);

        step.findViewById(R.id.victim_speak_button).setOnClickListener(view -> startDictation());
        voiceStatus = step.findViewById(R.id.victim_voice_status);
        voiceStatus.setText(draft.voiceNotice.isEmpty()
                ? getString(R.string.victim_msg_phones_speech_service_process_audio)
                : draft.voiceNotice);

        step.findViewById(R.id.victim_continue_button).setOnClickListener(view -> {
            if (draft.description.trim().isEmpty()) {
                showFieldError(descriptionField, getString(R.string.victim_msg_enter_short_description_use_dictation));
                return;
            }
            go(Screen.CONTEXT);
        });
    }

    private void showContext() {
        View step = inflateStep(R.layout.victim_step_context);

        LinearLayout place = step.findViewById(R.id.victim_location_card);
        TextInputEditText address = field(place, getString(R.string.victim_msg_address_landmark), draft.address,
                getString(R.string.victim_msg_street_room_nearby_landmark), 1, 300, value -> draft.address = value);
        // Keep the address field directly under the card title.
        View addressRow = (View) layoutOf(address).getParent();
        place.removeView(addressRow);
        place.addView(addressRow, 1);

        locateButton = step.findViewById(R.id.victim_locate_button);
        locateButton.setOnClickListener(view -> requestLocationPermission());
        clearLocationButton = step.findViewById(R.id.victim_clear_location_button);
        clearLocationButton.setOnClickListener(view -> {
            cancelLocation();
            draft.coordinates = null;
            draft.locationNotice = getString(R.string.victim_msg_coordinates_removed);
            updateLocationControls();
        });
        locationStatus = step.findViewById(R.id.victim_location_status);
        updateLocationControls();

        LinearLayout medical = step.findViewById(R.id.victim_medical_card);
        field(medical, getString(R.string.victim_msg_allergies), draft.allergies, "", 1, 300, value -> draft.allergies = value);
        field(medical, getString(R.string.victim_msg_medications), draft.medications, "", 1, 300, value -> draft.medications = value);
        field(medical, getString(R.string.victim_msg_medical_conditions_access_needs), draft.conditions, "", 2, 600,
                value -> draft.conditions = value);

        generateButton = step.findViewById(R.id.victim_generate_button);
        generateButton.setOnClickListener(view -> generate());
        generationProgress = step.findViewById(R.id.victim_generation_progress);
        generationStatus = step.findViewById(R.id.victim_generation_status);
        retryGenerationButton = step.findViewById(R.id.victim_retry_button);
        retryGenerationButton.setOnClickListener(view -> generate());

        setGenerating(draft.generation != null);
    }

    private void showReview() {
        reloadProfile();
        View step = inflateStep(R.layout.victim_step_review);

        bindGenerationSource(step);

        LinearLayout facts = step.findViewById(R.id.victim_review_fields);
        fact(facts, getString(R.string.victim_msg_original_description), draft.report.input().description());
        for (IncidentReview.Field detail : IncidentReview.Field.values()) {
            String value = draft.review.get(detail);
            TextInputEditText editor = field(facts, getString(detail.label), value, getString(detail.hint), detail.lines,
                    Math.max(VictimReportFormat.SUMMARY_LIMIT, value.length()), updated -> {
                        draft.review.set(detail, updated);
                        if (!draft.exportBusy()) showExportStatus("");
                    });
            if (detail == IncidentReview.Field.PEOPLE) {
                editor.setInputType(InputType.TYPE_CLASS_NUMBER);
            } else if (detail == IncidentReview.Field.LATITUDE || detail == IncidentReview.Field.LONGITUDE) {
                editor.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
            }
            reviewFields.put(detail, editor);
        }

        step.findViewById(R.id.victim_routing_button).setOnClickListener(view -> openRouting());

        pdfButton = step.findViewById(R.id.victim_pdf_button);
        pdfButton.setOnClickListener(view -> exportReport(ReportExport.Format.PDF));
        jsonButton = step.findViewById(R.id.victim_json_button);
        jsonButton.setOnClickListener(view -> exportReport(ReportExport.Format.JSON));
        exportStatus = step.findViewById(R.id.victim_export_status);
        exportStatus.setText(draft.export != null ? getString(R.string.victim_msg_saving_report) : draft.exportNotice);
        updateExportButtons();

        bindProfileSummary(step);
        bindHandoffOptions(step);

        step.findViewById(R.id.victim_edit_details_button).setOnClickListener(view -> {
            if (!draft.exportBusy()) go(Screen.CONTEXT);
        });
        step.findViewById(R.id.victim_clear_button).setOnClickListener(view -> confirmClear());
    }

    private void bindGenerationSource(View step) {
        MaterialCardView card = step.findViewById(R.id.victim_source_card);
        TextView title = step.findViewById(R.id.victim_source_title);
        TextView message = step.findViewById(R.id.victim_source_message);
        boolean usedFallback = draft.report.usedLocalFallback();
        int container = usedFallback ? R.color.scenar_warning_container : R.color.scenar_info_container;
        int border = usedFallback ? R.color.scenar_warning_border : R.color.scenar_border;
        int onContainer = usedFallback ? R.color.scenar_warning_on_container : R.color.scenar_info_on_container;
        card.setCardBackgroundColor(ContextCompat.getColor(this, container));
        card.setStrokeColor(ContextCompat.getColor(this, border));
        title.setTextColor(ContextCompat.getColor(this, onContainer));
        message.setTextColor(ContextCompat.getColor(this, onContainer));

        title.setText(usedFallback ? getString(R.string.victim_msg_created_local_fallback) : getString(R.string.victim_msg_aiassisted_draft));
        String text;
        if (usedFallback) {
            text = draft.report.generationMessage();
            if (text == null || text.isBlank()) {
                text = getString(R.string.victim_msg_online_ai_service_unavailable_so);
            }
        } else {
            text = getString(R.string.victim_msg_scenar_used_configured_ai_service);
        }
        message.setText(text);
    }

    private void bindProfileSummary(View step) {
        TextView status = step.findViewById(R.id.victim_profile_status);
        if (draft.profileUnavailable) {
            status.setVisibility(View.VISIBLE);
            status.setText(getString(R.string.victim_msg_saved_profile_could_not_loaded));
        } else if (draft.profile.isEmpty()) {
            status.setVisibility(View.VISIBLE);
            status.setText(getString(R.string.victim_msg_no_emergency_profile_saved));
        }

        EmergencyProfile profile = draft.profile;
        LinearLayout facts = step.findViewById(R.id.victim_profile_facts);
        fact(facts, getString(R.string.victim_msg_preferred_name), VictimReportFormat.provided(profile.preferredName()));
        fact(facts, getString(R.string.victim_msg_blood_type), VictimReportFormat.provided(profile.bloodType()));
        fact(facts, getString(R.string.victim_msg_allergies), VictimReportFormat.provided(profile.allergies()));
        fact(facts, getString(R.string.victim_msg_medications), VictimReportFormat.provided(profile.medications()));
        fact(facts, getString(R.string.victim_msg_medical_conditions), VictimReportFormat.provided(profile.medicalConditions()));
        fact(facts, getString(R.string.victim_msg_accessibility_needs), VictimReportFormat.provided(profile.accessibilityNeeds()));
        fact(facts, getString(R.string.victim_msg_emergency_contact_name), VictimReportFormat.provided(profile.emergencyContactName()));
        fact(facts, getString(R.string.victim_msg_emergency_contact_phone), VictimReportFormat.provided(profile.emergencyContactPhone()));

        step.findViewById(R.id.victim_edit_profile_button).setOnClickListener(view -> editProfile());
    }

    private void bindHandoffOptions(View step) {
        bindCheckBox(step.findViewById(R.id.victim_share_location), draft.shareLocation,
                checked -> draft.shareLocation = checked);
        bindCheckBox(step.findViewById(R.id.victim_share_medical), draft.shareMedicalFlags,
                checked -> draft.shareMedicalFlags = checked);
        bindCheckBox(step.findViewById(R.id.victim_notify_contact), draft.simulateContactNotification,
                checked -> draft.simulateContactNotification = checked);
        step.findViewById(R.id.victim_handoff_button).setOnClickListener(view -> preparePracticeHandoff());
    }

    private static void bindCheckBox(MaterialCheckBox box, boolean checked, Consumer<Boolean> update) {
        box.setChecked(checked);
        box.setOnCheckedChangeListener((button, selected) -> update.accept(selected));
    }

    private void showDispatchStatus() {
        View step = inflateStep(R.layout.victim_step_dispatch);
        LinearLayout status = step.findViewById(R.id.victim_dispatch_facts);
        IncidentReport shared = draft.practiceDispatch.sharedReport();
        fact(status, getString(R.string.victim_incident_type), VictimReportFormat.provided(shared.getIncidentType()));
        fact(status, getString(R.string.victim_msg_summary), VictimReportFormat.provided(shared.getSummary()));
        fact(status, getString(R.string.victim_msg_people_affected), VictimReportFormat.provided(shared.getPeopleAffected()));
        fact(status, getString(R.string.victim_msg_critical_conditions),
                VictimReportFormat.provided(String.join("\n", shared.getCriticalConditions())));
        fact(status, getString(R.string.victim_msg_hazards), VictimReportFormat.provided(String.join("\n", shared.getHazards())));
        fact(status, getString(R.string.victim_msg_address_landmark), VictimReportFormat.provided(shared.getLocationDescription()));
        String coordinates = VictimReportFormat.coordinates(shared.getLatitude(), shared.getLongitude());
        fact(status, getString(R.string.victim_msg_coordinates), coordinates.isEmpty() ? getString(R.string.victim_msg_none_shared) : coordinates);
        fact(status, getString(R.string.victim_msg_medical_flags), shared.getMedicalFlags().isEmpty()
                ? getString(R.string.victim_msg_none_shared) : String.join("\n", shared.getMedicalFlags()));
        fact(status, getString(R.string.victim_msg_missing_information),
                VictimReportFormat.provided(String.join("\n", shared.getMissingInformation())));
        fact(status, getString(R.string.victim_msg_uncertainties), VictimReportFormat.provided(String.join("\n", shared.getUncertainties())));
        fact(status, getString(R.string.victim_msg_emergency_contact), draft.practiceDispatch.allowsContactNotification()
                ? getString(R.string.victim_msg_responder_simulate_notification_contact_details)
                : getString(R.string.victim_msg_no_notification_requested));

        step.findViewById(R.id.victim_open_responder_button).setOnClickListener(view -> openResponderDemo());
        step.findViewById(R.id.victim_back_to_review_button).setOnClickListener(view -> go(Screen.REVIEW));
    }

    // ---------------------------------------------------------------------------------------------
    // Profile and handoff

    private void reloadProfile() {
        EmergencyProfile loaded;
        try {
            loaded = EmergencyProfileRepository.getInstance(this).load();
            draft.profileUnavailable = false;
        } catch (ProfileStorageException | SecurityException | ClassCastException error) {
            loaded = EmergencyProfile.empty();
            draft.profileUnavailable = true;
        }
        if (!loaded.equals(draft.profile)) {
            draft.shareMedicalFlags = false;
            draft.simulateContactNotification = false;
        }
        draft.profile = loaded;
    }

    private void editProfile() {
        if (!draft.exportBusy()) {
            profileLauncher.launch(new Intent(this, ProfileActivity.class));
        }
    }

    private void preparePracticeHandoff() {
        if (draft.exportBusy()) return;
        IncidentReport reviewed = validatedReport();
        if (reviewed == null) return;
        try {
            draft.practiceDispatch = new PracticeDispatch(reviewed, draft.profile, new SharingConsent(
                    draft.shareLocation, draft.shareMedicalFlags, draft.simulateContactNotification));
        } catch (PracticeDispatch.MissingEmergencyContact error) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.victim_msg_emergency_contact_unavailable))
                    .setMessage(getString(R.string.victim_msg_add_emergency_contact_name_valid))
                    .setPositiveButton(getString(R.string.victim_msg_edit_saved_profile), (dialog, button) -> editProfile())
                    .setNegativeButton(getString(R.string.victim_back_to_review), null)
                    .show();
            return;
        }
        go(Screen.DISPATCH);
    }

    private void openResponderDemo() {
        if (isFinishing()) return;
        DispatchRecord record = draft.practiceDispatch.submit(SimulatedDispatchRepository.getInstance());
        IncidentRepository.getInstance().setCurrentReport(record.getReport());
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_DISPATCH_ID, record.getIncidentId()));
        finish();
    }

    // ---------------------------------------------------------------------------------------------
    // Dictation

    private void startDictation() {
        Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.victim_msg_describe_practice_incident));
        try {
            speechLauncher.launch(speech);
        } catch (ActivityNotFoundException | SecurityException error) {
            draft.voiceNotice = getString(R.string.victim_msg_speech_input_unavailable_device_type);
            voiceStatus.setText(draft.voiceNotice);
            descriptionField.requestFocus();
        }
    }

    private void onSpeechResult(ActivityResult activityResult) {
        if (draft.screen != Screen.DETAILS) return;
        Intent data = activityResult.getData();
        ArrayList<String> results = data == null ? null
                : data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (activityResult.getResultCode() != RESULT_OK || results == null || results.isEmpty()
                || results.get(0) == null || results.get(0).trim().isEmpty()) {
            draft.voiceNotice = getString(R.string.victim_msg_no_dictation_added_try_again);
        } else {
            String existing = draft.description.trim();
            String spoken = results.get(0).trim();
            String combined = existing.isEmpty() ? spoken : existing + " " + spoken;
            descriptionField.setText(combined);
            draft.voiceNotice = combined.length() > DESCRIPTION_LIMIT
                    ? getString(R.string.victim_msg_description_limit_reached_review_captured)
                    : getString(R.string.victim_msg_dictation_added_review_captured_text);
        }
        voiceStatus.setText(draft.voiceNotice);
    }

    // ---------------------------------------------------------------------------------------------
    // Location

    private void requestLocationPermission() {
        if (DeviceLocator.hasPermission(this)) {
            locator.start();
        } else {
            locationPermissionLauncher.launch(new String[] {Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    private void onLocationPermissionResult() {
        if (draft.screen != Screen.CONTEXT) return;
        if (DeviceLocator.hasPermission(this)) locator.start();
        else locationMessage(getString(R.string.victim_msg_location_permission_denied_enter_address));
    }

    private void cancelLocation() {
        locator.cancel();
    }

    private void locationMessage(String message) {
        draft.locationNotice = message;
        if (draft.screen == Screen.CONTEXT) updateLocationControls();
    }

    private void updateLocationControls() {
        locateButton.setEnabled(!locator.isRunning());
        clearLocationButton.setVisibility(draft.coordinates == null ? View.GONE : View.VISIBLE);
        String message = draft.locationNotice;
        if (draft.coordinates != null) message += "\n" + VictimReportFormat.coordinates(draft.coordinates);
        if (message.trim().isEmpty()) message = getString(R.string.victim_msg_location_included_choose_add);
        locationStatus.setText(message.trim());
    }

    // ---------------------------------------------------------------------------------------------
    // Maps and hospitals

    private void openRouting() {
        if (draft.exportBusy()) return;
        try {
            showRouting(draft.review.location());
        } catch (IncidentReview.InvalidField invalid) {
            showReviewError(invalid);
        }
    }

    private void showRouting(IncidentReview.Location location) {
        View dialog = LayoutInflater.from(this).inflate(R.layout.dialog_victim_routing, null, false);
        VictimMapSearch incident = VictimMapSearch.forIncident(location);
        VictimMapSearch hospitals = VictimMapSearch.forHospitals(location);
        TextView intro = dialog.findViewById(R.id.routing_intro);
        intro.setText(incident == null
                ? getString(R.string.victim_msg_no_incident_location_set_map)
                : getString(R.string.victim_msg_check_reviewed_location_before_passing));
        if (incident != null) {
            fact(dialog.findViewById(R.id.routing_facts), getString(R.string.victim_msg_reviewed_location), incident.query());
        }
        TextView routingStatus = dialog.findViewById(R.id.routing_status);
        View viewIncident = dialog.findViewById(R.id.routing_view_incident);
        viewIncident.setVisibility(incident == null ? View.GONE : View.VISIBLE);
        viewIncident.setOnClickListener(view -> openMap(incident, routingStatus));
        dialog.findViewById(R.id.routing_hospitals).setOnClickListener(view -> openMap(hospitals, routingStatus));
        dialog.findViewById(R.id.routing_help_source).setOnClickListener(view -> openExternal(
                Uri.parse("https://support.google.com/maps/answer/4610185"), routingStatus,
                getString(R.string.victim_msg_no_app_available_open_help)));
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.victim_maps_and_hospitals))
                .setView(dialog)
                .setNegativeButton(getString(R.string.victim_back_to_review), null)
                .show();
    }

    private void openMap(VictimMapSearch search, TextView routingStatus) {
        Uri uri = Uri.parse("geo:" + search.center() + "?q=" + Uri.encode(search.query()));
        Runnable open = () -> openExternal(uri, routingStatus,
                getString(R.string.victim_msg_no_compatible_map_app_available));
        if (search.usesIncidentLocation()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.victim_msg_share_location_maps))
                    .setMessage(getString(R.string.victim_msg_map_app_will_receive_reviewed))
                    .setNegativeButton(getString(R.string.victim_msg_cancel), null)
                    .setPositiveButton(getString(R.string.victim_msg_open_maps), (dialog, which) -> open.run())
                    .show();
        } else {
            open.run();
        }
    }

    private void openExternal(Uri uri, TextView routingStatus, String unavailableMessage) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
            routingStatus.setText("");
        } catch (ActivityNotFoundException | SecurityException error) {
            routingStatus.setText(unavailableMessage);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Generation

    private VictimReportDraft.Input input() {
        return new VictimReportDraft.Input(CATEGORIES[draft.category], draft.description.trim(),
                draft.address.trim(), draft.coordinates,
                new VictimReportDraft.MedicalProfile(draft.allergies.trim(), draft.medications.trim(),
                        draft.conditions.trim()));
    }

    private void backToDetails() {
        draft.generation = null;
        draft.generationNotice = "";
        go(Screen.DETAILS);
    }

    private void backToHome() {
        go(Screen.HOME);
    }

    private void generate() {
        if (draft.generation != null) return;

        if (draft.description.trim().isEmpty()) {
            go(Screen.DETAILS);
            showFieldError(descriptionField, getString(R.string.victim_msg_enter_short_description_use_dictation));
            return;
        }

        if (locator.isRunning()) {
            cancelLocation();
            locationMessage(getString(R.string.victim_msg_location_request_stopped_captured_coordinates));
        }

        VictimReportDraft.Input input = input();
        if (draft.report != null && draft.report.input().equals(input)) {
            go(Screen.REVIEW);
            return;
        }

        draft.generationCanRetry = false;
        draft.generationNotice = "";
        setGenerating(true);
        draft.generation = VictimReportDraft.generateIncidentReport(input, incidentAiService);
        observeGeneration(draft.generation);
    }

    private void setGenerating(boolean busy) {
        if (draft.screen != Screen.CONTEXT || generateButton == null) return;
        generateButton.setEnabled(!busy);
        generateButton.setText(busy ? getString(R.string.victim_msg_organizing_report) : getString(R.string.victim_generate_report));
        generationProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        generationStatus.setText(busy
                ? getString(R.string.victim_msg_scenar_organizing_details_take_few)
                : draft.generationNotice);
        retryGenerationButton.setVisibility(!busy && draft.generationCanRetry ? View.VISIBLE : View.GONE);
        retryGenerationButton.setEnabled(!busy);
    }

    private void observeGeneration(CompletableFuture<VictimReportDraft.Report> task) {
        task.whenComplete((report, error) -> handler.post(() -> {
            if (isDestroyed() || draft.generation != task) return;
            draft.generation = null;

            if (error != null || !VictimReportFormat.isUsable(report)) {
                draft.generationCanRetry = true;
                draft.generationNotice = VictimReportFormat.generationFailureMessage(error);
                setGenerating(false);
                return;
            }

            if (!report.input().equals(input())) {
                draft.generationCanRetry = true;
                draft.generationNotice = getString(R.string.victim_msg_details_changed_while_report_being);
                setGenerating(false);
                return;
            }

            draft.generationCanRetry = false;
            draft.generationNotice = report.usedLocalFallback() ? report.generationMessage() : "";
            draft.exportNotice = "";
            draft.report = report;
            draft.review = new IncidentReview(report.toReviewedIncident(
                    getResources().getStringArray(R.array.victim_category_labels)[draft.category], report.summary()));
            draft.clearConsent();
            go(Screen.REVIEW);
        }));
    }

    // ---------------------------------------------------------------------------------------------
    // Review validation and export

    private IncidentReport validatedReport() {
        try {
            return draft.review.toReport();
        } catch (IncidentReview.InvalidField invalid) {
            showReviewError(invalid);
            return null;
        }
    }

    private void showReviewError(IncidentReview.InvalidField invalid) {
        showFieldError(reviewFields.get(invalid.field), invalid.getMessage());
    }

    /** Shows the error on the field's Material box, focuses it and brings it into view. */
    private void showFieldError(TextInputEditText editor, String message) {
        if (editor == null) return;
        TextInputLayout layout = layoutOf(editor);
        layout.setError(message);
        editor.requestFocus();
        View row = (View) layout.getParent();
        scroll.post(() -> {
            int[] rowOnScreen = new int[2];
            int[] contentOnScreen = new int[2];
            row.getLocationOnScreen(rowOnScreen);
            content.getLocationOnScreen(contentOnScreen);
            scroll.smoothScrollTo(0, Math.max(0, rowOnScreen[1] - contentOnScreen[1] - 24));
        });
    }

    private void exportReport(ReportExport.Format format) {
        IncidentReport reviewed = validatedReport();
        if (reviewed == null) return;
        try {
            draft.pendingExport = ReportExport.of(format, draft.report, reviewed);
            showExportStatus("");
            exportLauncher.launch(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType(format.mimeType)
                    .putExtra(Intent.EXTRA_TITLE, format.fileName()));
        } catch (ActivityNotFoundException | SecurityException error) {
            draft.pendingExport = null;
            showExportStatus(getString(R.string.victim_msg_could_not_open_save_location));
        }
    }

    private void onExportLocationChosen(ActivityResult result) {
        if (draft.pendingExport == null) return;
        ReportExport export = draft.pendingExport;
        draft.pendingExport = null;
        Uri uri = result.getData() == null ? null : result.getData().getData();
        if (result.getResultCode() == RESULT_OK && uri != null) saveTo(uri, export);
        else showExportStatus(getString(R.string.victim_msg_save_cancelled_report_still_open));
    }

    private void showExportStatus(String message) {
        draft.exportNotice = message;
        if (draft.screen != Screen.REVIEW || exportStatus == null) return;
        exportStatus.setText(message);
        updateExportButtons();
    }

    private void updateExportButtons() {
        boolean available = !draft.exportBusy();
        pdfButton.setEnabled(available);
        jsonButton.setEnabled(available);
    }

    private void saveTo(Uri uri, ReportExport export) {
        var resolver = getApplicationContext().getContentResolver();
        draft.export = CompletableFuture.runAsync(() -> {
            try (OutputStream stream = resolver.openOutputStream(uri, "w")) {
                if (stream == null) throw new IOException("No output stream");
                export.writeTo(stream);
            } catch (IOException | org.json.JSONException error) {
                throw new CompletionException(error);
            }
        });
        showExportStatus(getString(R.string.victim_msg_saving_report));
        observeExport(draft.export);
    }

    private void observeExport(CompletableFuture<Void> task) {
        task.whenComplete((unused, error) -> handler.post(() -> {
            if (isDestroyed() || draft.export != task) return;
            draft.export = null;
            showExportStatus(error == null ? getString(R.string.victim_msg_practice_report_saved)
                    : getString(R.string.victim_msg_report_could_not_saved_try));
        }));
    }

    private void confirmClear() {
        if (draft.exportBusy()) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.victim_msg_clear_practice_report))
                .setMessage(getString(R.string.victim_msg_all_details_draft_will_cleared))
                .setNegativeButton(getString(R.string.victim_msg_keep_report), null)
                .setPositiveButton(getString(R.string.victim_msg_clear_report), (dialog, button) -> {
                    cancelLocation();
                    draft = viewModel.reset();
                    go(Screen.HOME);
                })
                .show();
    }

    // ---------------------------------------------------------------------------------------------
    // Small view builders (inflate shared item layouts)

    private static TextInputLayout layoutOf(TextInputEditText editor) {
        View parent = (View) editor.getParent();
        while (parent != null && !(parent instanceof TextInputLayout)) {
            parent = (View) parent.getParent();
        }
        return (TextInputLayout) parent;
    }

    private void fact(LinearLayout group, String name, String value) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_victim_fact, group, false);
        ((TextView) row.findViewById(R.id.fact_label)).setText(name);
        ((TextView) row.findViewById(R.id.fact_value)).setText(value);
        group.addView(row);
    }

    private TextInputEditText field(ViewGroup group, String name, String value, String hint, int lines,
                                    int limit, Consumer<String> update) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_victim_field, group, false);
        TextView label = row.findViewById(R.id.field_label);
        TextInputLayout layout = row.findViewById(R.id.field_layout);
        TextInputEditText editor = row.findViewById(R.id.field_input);
        editor.setId(View.generateViewId());
        label.setText(name);
        label.setLabelFor(editor.getId());

        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | (lines > 1 ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        editor.setHint(hint);
        editor.setFilters(new InputFilter[] {new InputFilter.LengthFilter(limit)});
        editor.setText(value);
        editor.setMinLines(lines);
        if (lines > 1) editor.setMaxLines(8);

        editor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                update.accept(text.toString());
            }

            @Override
            public void afterTextChanged(Editable editable) {
                if (layout.getError() != null) layout.setError(null);
            }
        });

        group.addView(row);
        return editor;
    }
}
