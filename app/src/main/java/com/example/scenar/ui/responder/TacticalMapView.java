package com.example.scenar.ui.responder;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.scenar.R;

import java.util.Locale;

public class TacticalMapView extends View {

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint incidentPinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint incidentPulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint poiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // No default position: until setLocation() receives real coordinates, nothing is drawn.
    private Double incidentLat;
    private Double incidentLng;
    private String incidentLabel = "Incident";

    public TacticalMapView(Context context) {
        super(context);
        init();
    }

    public TacticalMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TacticalMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        gridPaint.setColor(0x223B82F6);
        gridPaint.setStrokeWidth(2f);
        gridPaint.setStyle(Paint.Style.STROKE);

        ringPaint.setColor(0x3310B981);
        ringPaint.setStrokeWidth(2f);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setPathEffect(new DashPathEffect(new float[]{10, 10}, 0));

        incidentPinPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_incident));
        incidentPinPaint.setStyle(Paint.Style.FILL);

        incidentPulsePaint.setColor(0x44EF4444);
        incidentPulsePaint.setStyle(Paint.Style.FILL);

        unitPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_unit));
        unitPaint.setStyle(Paint.Style.FILL);

        linePaint.setColor(0xAA38BDF8);
        linePaint.setStrokeWidth(3f);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setPathEffect(new DashPathEffect(new float[]{12, 8}, 0));

        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_label));
        textPaint.setTextSize(28f);
        textPaint.setFakeBoldText(true);

        poiPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_facility));
        poiPaint.setStyle(Paint.Style.FILL);
    }

    public void setLocation(double lat, double lng, String label) {
        this.incidentLat = lat;
        this.incidentLng = lng;
        this.incidentLabel = label != null ? label : "Incident";
        invalidate();
    }

    /** Removes the location; the view then draws only the "Location unavailable" notice. */
    public void clearLocation() {
        this.incidentLat = null;
        this.incidentLng = null;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = Math.round(width * 0.58f); // 16:9ish tactical ratio
        if (height < 220) height = 220;
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();

        // Tactical dark background
        canvas.drawColor(ContextCompat.getColor(getContext(), R.color.map_background));

        // Subtle tactical grid
        int step = 60;
        for (int x = 0; x < w; x += step) {
            canvas.drawLine(x, 0, x, h, gridPaint);
        }
        for (int y = 0; y < h; y += step) {
            canvas.drawLine(0, y, w, y, gridPaint);
        }

        if (incidentLat == null || incidentLng == null) {
            textPaint.setTextSize(26f);
            textPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_hazard));
            canvas.drawText(ResponderCopy.LOCATION_UNAVAILABLE.toUpperCase(Locale.ROOT),
                    24f, h * 0.5f, textPaint);
            return;
        }

        // Center crosshair / range rings
        float centerX = w * 0.5f;
        float centerY = h * 0.5f;
        canvas.drawCircle(centerX, centerY, h * 0.25f, ringPaint);
        canvas.drawCircle(centerX, centerY, h * 0.45f, ringPaint);

        // Incident Target Location (Red beacon with radiating rings)
        float incX = w * 0.62f;
        float incY = h * 0.38f;

        canvas.drawCircle(incX, incY, 32f, incidentPulsePaint);
        canvas.drawCircle(incX, incY, 18f, incidentPulsePaint);
        canvas.drawCircle(incX, incY, 10f, incidentPinPaint);

        // Responder Unit Position (Cyan beacon)
        float unitX = w * 0.28f;
        float unitY = h * 0.72f;

        canvas.drawCircle(unitX, unitY, 14f, unitPaint);
        canvas.drawCircle(unitX, unitY, 6f, incidentPinPaint); // Center indicator

        // Vector path between responder and incident
        canvas.drawLine(unitX, unitY, incX, incY, linePaint);

        // Nearest Hospital POI (Green cross)
        float hospX = w * 0.82f;
        float hospY = h * 0.70f;
        drawHospitalCross(canvas, hospX, hospY);

        // Overlay HUD text labels
        textPaint.setTextSize(24f);
        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_incident));
        canvas.drawText("INCIDENT: " + incidentLabel, incX + 16f, incY - 12f, textPaint);

        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_responder));
        canvas.drawText("DEMO UNIT (SIMULATED)", unitX + 16f, unitY + 10f, textPaint);

        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_facility));
        canvas.drawText("DEMO FACILITY", hospX - 100f, hospY + 32f, textPaint);

        // Tactical HUD telemetry bar at bottom
        textPaint.setTextSize(22f);
        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_muted));
        String telemetry = String.format(Locale.ROOT,
                "REPORTED GPS: %.4f, %.4f | POSITIONS NOT TO SCALE",
                incidentLat, incidentLng);
        canvas.drawText(telemetry, 24f, h - 20f, textPaint);

        // Compass / Mode badge in top left
        textPaint.setTextSize(20f);
        textPaint.setColor(ContextCompat.getColor(getContext(), R.color.map_responder));
        canvas.drawText("SCHEMATIC DEMO MAP — SIMULATED, NOT REAL-TIME", 24f, 36f, textPaint);
    }

    private void drawHospitalCross(Canvas canvas, float cx, float cy) {
        float arm = 14f;
        float thick = 5f;
        canvas.drawRoundRect(new RectF(cx - thick, cy - arm, cx + thick, cy + arm), 2f, 2f, poiPaint);
        canvas.drawRoundRect(new RectF(cx - arm, cy - thick, cx + arm, cy + thick), 2f, 2f, poiPaint);
    }
}
