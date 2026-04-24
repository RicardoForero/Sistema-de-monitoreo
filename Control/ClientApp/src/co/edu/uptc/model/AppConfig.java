package co.edu.uptc.model;

import java.awt.Color;

/**
 * Constantes globales de configuración y paleta de colores.
 * Capa: Modelo
 */
public class AppConfig {

    /* ── Configuración de red ────────────────────────────── */
    public static final String DEFAULT_HOST     = "127.0.0.1";
    public static final int    DEFAULT_PORT     = 5000;
    public static final int    SEND_INTERVAL_MS = 2000;

    /* ── Paleta de colores ───────────────────────────────── */
    public static final Color BG0    = new Color(7,   11,  24);
    public static final Color BG1    = new Color(13,  20,  42);
    public static final Color BG2    = new Color(18,  28,  56);
    public static final Color BG3    = new Color(24,  36,  70);
    public static final Color COLD   = new Color(56,  182, 255);
    public static final Color MILD   = new Color(30,  200, 170);
    public static final Color WARM   = new Color(255, 148, 38);
    public static final Color HOT    = new Color(255,  72, 48);
    public static final Color HUMID  = new Color(80,  150, 255);
    public static final Color TEXT   = new Color(215, 230, 255);
    public static final Color MUTED  = new Color(90,  118, 175);
    public static final Color BORDER = new Color(55,   90, 160, 60);
    public static final Color ACCENT = new Color(30,  200, 170);

    private AppConfig() {}
}
