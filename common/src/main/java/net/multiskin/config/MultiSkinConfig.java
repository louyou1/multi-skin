package net.multiskin.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MultiSkinConfig {
    public static final float DEFAULT_MOVEMENT_SPEED_EFFECT = 0.25f;
    public static final float DEFAULT_REACH_EFFECT = 0.35f;
    public static final float MIN_EFFECT = 0.0f;
    public static final float MAX_EFFECT = 2.0f;
    public static final int MIN_SKIN_SIZE = 64;
    public static final int MAX_SKIN_SIZE = 1024;
    public static final int DEFAULT_MAX_SKIN_SIZE = MAX_SKIN_SIZE;
    public static final int MIN_ALLOWED_HEIGHT_CM = 10;
    public static final int MAX_ALLOWED_HEIGHT_CM = 1000;
    public static final int DEFAULT_MIN_HEIGHT_CM = 50;
    public static final int DEFAULT_MAX_HEIGHT_CM = 300;

    private static final Path CONFIG_FILE = Path.of("config", "multi-skin", "config.json");
    private static float movementSpeedEffect = DEFAULT_MOVEMENT_SPEED_EFFECT;
    private static float reachEffect = DEFAULT_REACH_EFFECT;
    private static int maxSkinSize = DEFAULT_MAX_SKIN_SIZE;
    private static int minHeightCm = DEFAULT_MIN_HEIGHT_CM;
    private static int maxHeightCm = DEFAULT_MAX_HEIGHT_CM;
    private static boolean sizeOperatorsOnly;

    private MultiSkinConfig() {
    }

    public static synchronized void load() throws IOException {
        if (!Files.exists(CONFIG_FILE)) {
            save();
            return;
        }

        String json = Files.readString(CONFIG_FILE);
        movementSpeedEffect = readEffect(json, "movementSpeedEffect", DEFAULT_MOVEMENT_SPEED_EFFECT);
        reachEffect = readEffect(json, "reachEffect", DEFAULT_REACH_EFFECT);
        maxSkinSize = readMaxSkinSize(json);
        minHeightCm = readHeightLimit(json, "minHeightCm", DEFAULT_MIN_HEIGHT_CM);
        maxHeightCm = readHeightLimit(json, "maxHeightCm", DEFAULT_MAX_HEIGHT_CM);
        if (minHeightCm > maxHeightCm) {
            minHeightCm = DEFAULT_MIN_HEIGHT_CM;
            maxHeightCm = DEFAULT_MAX_HEIGHT_CM;
        }
        sizeOperatorsOnly = readBoolean(json, "sizeOperatorsOnly", false);
        if (!json.contains("\"maxSkinSize\"")
                || !json.contains("\"minHeightCm\"")
                || !json.contains("\"maxHeightCm\"")
                || !json.contains("\"sizeOperatorsOnly\"")) {
            save();
        }
    }

    public static synchronized void save() throws IOException {
        Files.createDirectories(CONFIG_FILE.getParent());
        String json = """
                {
                  "movementSpeedEffect": %s,
                  "reachEffect": %s,
                  "maxSkinSize": %d,
                  "minHeightCm": %d,
                  "maxHeightCm": %d,
                  "sizeOperatorsOnly": %s
                }
                """.formatted(movementSpeedEffect, reachEffect, maxSkinSize, minHeightCm, maxHeightCm, sizeOperatorsOnly);
        Files.writeString(CONFIG_FILE, json);
    }

    public static synchronized float getMovementSpeedEffect() {
        return movementSpeedEffect;
    }

    public static synchronized float getReachEffect() {
        return reachEffect;
    }

    public static synchronized int getMaxSkinSize() {
        return maxSkinSize;
    }

    public static synchronized int getMinHeightCm() {
        return minHeightCm;
    }

    public static synchronized int getMaxHeightCm() {
        return maxHeightCm;
    }

    public static synchronized boolean isSizeOperatorsOnly() {
        return sizeOperatorsOnly;
    }

    public static boolean isSupportedSkinSize(int size) {
        return size >= MIN_SKIN_SIZE && size <= MAX_SKIN_SIZE && (size & (size - 1)) == 0;
    }

    public static synchronized void setMaxSkinSize(int value) throws IOException {
        if (!isSupportedSkinSize(value)) {
            throw new IllegalArgumentException("La taille maximale du skin n'est pas prise en charge : " + value);
        }
        maxSkinSize = value;
        save();
    }

    public static synchronized void setMinHeightCm(int value) throws IOException {
        if (!isSupportedHeight(value) || value > maxHeightCm) {
            throw new IllegalArgumentException("La taille minimale du skin n'est pas prise en charge : " + value);
        }
        minHeightCm = value;
        save();
    }

    public static synchronized void setMaxHeightCm(int value) throws IOException {
        if (!isSupportedHeight(value) || value < minHeightCm) {
            throw new IllegalArgumentException("La taille maximale du skin n'est pas prise en charge : " + value);
        }
        maxHeightCm = value;
        save();
    }

    private static boolean isSupportedHeight(int value) {
        return value >= MIN_ALLOWED_HEIGHT_CM && value <= MAX_ALLOWED_HEIGHT_CM;
    }

    public static synchronized void setSizeOperatorsOnly(boolean value) throws IOException {
        sizeOperatorsOnly = value;
        save();
    }

    public static synchronized void setMovementSpeedEffect(float value) throws IOException {
        movementSpeedEffect = value;
        save();
    }

    public static synchronized void setReachEffect(float value) throws IOException {
        reachEffect = value;
        save();
    }

    private static float readEffect(String json, String key, float fallback) {
        String search = "\"" + key + "\"";
        int keyStart = json.indexOf(search);
        if (keyStart == -1) {
            return fallback;
        }

        int colon = json.indexOf(':', keyStart + search.length());
        if (colon == -1) {
            return fallback;
        }

        int start = colon + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }

        int end = start;
        while (end < json.length()) {
            char character = json.charAt(end);
            if (!Character.isDigit(character) && character != '.' && character != '-') {
                break;
            }
            end++;
        }

        if (start == end) {
            return fallback;
        }

        try {
            return Math.clamp(Float.parseFloat(json.substring(start, end)), MIN_EFFECT, MAX_EFFECT);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int readMaxSkinSize(String json) {
        String search = "\"maxSkinSize\"";
        int keyStart = json.indexOf(search);
        if (keyStart == -1) {
            return DEFAULT_MAX_SKIN_SIZE;
        }

        int colon = json.indexOf(':', keyStart + search.length());
        if (colon == -1) {
            return DEFAULT_MAX_SKIN_SIZE;
        }

        int start = colon + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }

        int end = start;
        while (end < json.length() && json.charAt(end) != ',' && json.charAt(end) != '}') {
            end++;
        }

        try {
            int value = Integer.parseInt(json.substring(start, end).trim());
            return isSupportedSkinSize(value) ? value : DEFAULT_MAX_SKIN_SIZE;
        } catch (NumberFormatException e) {
            return DEFAULT_MAX_SKIN_SIZE;
        }
    }

    private static int readHeightLimit(String json, String key, int fallback) {
        String search = "\"" + key + "\"";
        int keyStart = json.indexOf(search);
        if (keyStart == -1) {
            return fallback;
        }

        int colon = json.indexOf(':', keyStart + search.length());
        if (colon == -1) {
            return fallback;
        }

        int start = colon + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }

        int end = start;
        while (end < json.length() && json.charAt(end) != ',' && json.charAt(end) != '}') {
            end++;
        }

        try {
            int value = Integer.parseInt(json.substring(start, end).trim());
            return isSupportedHeight(value) ? value : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean readBoolean(String json, String key, boolean fallback) {
        String search = "\"" + key + "\"";
        int keyStart = json.indexOf(search);
        if (keyStart == -1) {
            return fallback;
        }

        int colon = json.indexOf(':', keyStart + search.length());
        if (colon == -1) {
            return fallback;
        }

        String value = json.substring(colon + 1).trim();
        if (value.startsWith("true")) {
            return true;
        }
        if (value.startsWith("false")) {
            return false;
        }
        return fallback;
    }
}
