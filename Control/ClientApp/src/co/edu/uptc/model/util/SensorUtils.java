package co.edu.uptc.model.util;

import co.edu.uptc.model.AppConfig;

import java.awt.Color;

import static co.edu.uptc.model.AppConfig.*;

/**
 * Utilidades de cálculo para sensores y colores de temperatura.
 * Capa: Utilidades
 */
public class SensorUtils {

    private SensorUtils() {}

    /**
     * Calcula el índice de calor (heat index) según temperatura y humedad.
     * Para temperaturas menores a 27°C retorna la temperatura directamente.
     */
    public static float computeHeatIndex(float t, float h) {
        if (t < 27) return t;
        double hi = -8.784695 + 1.61139411 * t + 2.33854883 * h
                - 0.14611605 * t * h - 0.01230809 * t * t - 0.01642483 * h * h
                + 0.00221173 * t * t * h + 0.00072546 * t * h * h
                - 0.00000358 * t * t * h * h;
        return (float) hi;
    }

    /** Devuelve el color asociado a una temperatura dada. */
    public static Color tempColor(float t) {
        if (t < 10) return COLD;
        if (t < 22) return new Color(60, 200, 220);
        if (t < 30) return MILD;
        if (t < 37) return WARM;
        return HOT;
    }

    /** Devuelve la condición climática textual según temperatura y humedad. */
    public static String condition(float temperature, float humidity) {
        if (temperature < 5)  return "Helada";
        if (temperature < 15) return "Frío";
        if (temperature < 22) return "Fresco";
        if (temperature < 28 && humidity < 60) return "Confort";
        if (humidity > 85)    return "Muy húmedo";
        if (humidity > 70)    return "Húmedo";
        if (temperature < 32) return "Cálido";
        if (temperature < 38) return "Caluroso";
        return "Extremo";
    }

    /** Interpola linealmente entre dos colores. */
    public static Color interpolateColor(Color a, Color b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return new Color(
                (int)(a.getRed()   + (b.getRed()   - a.getRed())   * t),
                (int)(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int)(a.getBlue()  + (b.getBlue()  - a.getBlue())  * t));
    }

    /** Limita un valor entre mínimo y máximo. */
    public static float clamp(float v, float mn, float mx) {
        return Math.max(mn, Math.min(mx, v));
    }

    /** Limita un valor entre 0 y 1. */
    public static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
