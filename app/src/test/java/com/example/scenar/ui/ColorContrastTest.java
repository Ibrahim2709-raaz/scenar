package com.example.scenar.ui;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guards WCAG AA contrast (4.5:1 for text, 3:1 for large bold button text) for the colour roles
 * in both the light and the dark palette, so a future colour tweak cannot quietly break legibility.
 */
public final class ColorContrastTest {
    private static final Pattern COLOR = Pattern.compile("<color name=\"(\\w+)\">([^<]+)</color>");
    private static final String[] ROLES = {"critical", "high", "warning", "success", "info", "care", "review", "neutral"};

    @Test
    public void lightPaletteMeetsContrast() throws IOException {
        assertPalette("light", colors("src/main/res/values/colors.xml"));
    }

    @Test
    public void darkPaletteMeetsContrast() throws IOException {
        Map<String, String> palette = colors("src/main/res/values/colors.xml");
        palette.putAll(colors("src/main/res/values-night/colors.xml"));
        assertPalette("dark", palette);
    }

    private static void assertPalette(String name, Map<String, String> palette) {
        List<String> failures = new ArrayList<>();
        for (String text : new String[] {"scenar_text_primary", "scenar_text_secondary", "scenar_text_tertiary"}) {
            for (String background : new String[] {"scenar_background", "scenar_surface", "scenar_surface_subtle"}) {
                check(palette, text, background, 4.5, failures);
            }
        }
        for (String role : ROLES) {
            check(palette, "scenar_" + role + "_on_container", "scenar_" + role + "_container", 4.5, failures);
            check(palette, "scenar_" + role, "scenar_" + role + "_container", 4.5, failures);
            check(palette, "scenar_" + role, "scenar_surface", 4.5, failures);
            check(palette, "scenar_on_fill", "scenar_" + role, 4.5, failures);
        }
        check(palette, "white", "scenar_navy", 4.5, failures);
        check(palette, "scenar_text_on_dark_secondary", "scenar_navy", 4.5, failures);
        check(palette, "scenar_accent_on_dark", "scenar_navy", 4.5, failures);
        check(palette, "white", "scenar_emergency", 3.0, failures);
        assertTrue(name + " palette contrast failures:\n" + String.join("\n", failures), failures.isEmpty());
    }

    private static void check(Map<String, String> palette, String foreground, String background,
                              double minimum, List<String> failures) {
        double ratio = ratio(rgb(palette, foreground), rgb(palette, background));
        if (ratio < minimum) {
            failures.add(String.format(Locale.ROOT, "%s on %s = %.2f (need %.1f)", foreground, background, ratio, minimum));
        }
    }

    private static int rgb(Map<String, String> palette, String name) {
        String value = palette.get(name);
        if (value == null) throw new AssertionError("Missing colour " + name);
        if (value.startsWith("@color/")) return rgb(palette, value.substring(7));
        String hex = value.substring(1);
        return Integer.parseInt(hex.substring(hex.length() - 6), 16);
    }

    private static double luminance(int rgb) {
        double[] channels = {(rgb >> 16 & 0xff) / 255.0, (rgb >> 8 & 0xff) / 255.0, (rgb & 0xff) / 255.0};
        for (int i = 0; i < 3; i++) {
            channels[i] = channels[i] <= 0.03928 ? channels[i] / 12.92 : Math.pow((channels[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
    }

    private static double ratio(int a, int b) {
        double lighter = Math.max(luminance(a), luminance(b));
        double darker = Math.min(luminance(a), luminance(b));
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static Map<String, String> colors(String modulePath) throws IOException {
        File file = new File(modulePath);
        if (!file.exists()) file = new File("app", modulePath);
        String xml = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        Map<String, String> colors = new HashMap<>();
        Matcher matcher = COLOR.matcher(xml);
        while (matcher.find()) colors.put(matcher.group(1), matcher.group(2).trim());
        return colors;
    }
}
