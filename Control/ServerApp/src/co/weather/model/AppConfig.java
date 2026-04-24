package co.weather.model;

import java.awt.Color;

/**
 * Configuración global y paleta de colores de la aplicación.
 * Capa: Modelo (constantes compartidas)
 */
public class AppConfig {

    /* ── Parámetros del servidor ────────────────────────── */
    public static final int    SERVER_PORT  = 5000;
    public static final int    MAX_CLIENTS  = 12;
    public static final int    HISTORY_SIZE = 80;
    public static final int    ANIM_FPS     = 60;

    /* ── Paleta global ──────────────────────────────────── */
    public static final Color C_BG0    = new Color(6,  10,  22);
    public static final Color C_BG1    = new Color(11, 18,  38);
    public static final Color C_BG2    = new Color(16, 26,  52);
    public static final Color C_BG3    = new Color(22, 34,  66);
    public static final Color C_COLD   = new Color(56, 182, 255);
    public static final Color C_MILD   = new Color(30, 200, 170);
    public static final Color C_WARM   = new Color(255, 148, 38);
    public static final Color C_HOT    = new Color(255, 72,  48);
    public static final Color C_HUMID  = new Color(90, 160, 255);
    public static final Color C_TEXT   = new Color(210, 228, 255);
    public static final Color C_MUTED  = new Color(90, 118, 175);
    public static final Color C_BORDER = new Color(55, 90, 160, 50);
    public static final Color C_ACCENT = new Color(30, 200, 170);

    private AppConfig() {}
}
