package dev.aevum.api;

import java.util.Objects;

/** Per-field presentation. Intensity is in [0,1]. Sound controls Aevum's chime only. */
public record Visuals(Style style, float intensity, boolean sound) {
    public enum Style { FULL, SHELL, TINT, NONE }
    public static final Visuals FULL = new Visuals(Style.FULL, 1f, true);
    public static final Visuals SHELL = new Visuals(Style.SHELL, 1f, true);
    public static final Visuals TINT = new Visuals(Style.TINT, 1f, true);
    public static final Visuals NONE = new Visuals(Style.NONE, 0f, false);

    public Visuals {
        Objects.requireNonNull(style, "style");
        if (!Float.isFinite(intensity) || intensity < 0 || intensity > 1)
            throw new IllegalArgumentException("intensity must be finite and in [0,1]");
    }

    public boolean visible() { return style != Style.NONE && intensity > 0; }

    public static Visuals preset(Style style) {
        return switch (style) {
            case FULL -> FULL;
            case SHELL -> SHELL;
            case TINT -> TINT;
            case NONE -> NONE;
        };
    }
}
