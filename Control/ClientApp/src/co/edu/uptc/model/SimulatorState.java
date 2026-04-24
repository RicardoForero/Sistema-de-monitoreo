package co.edu.uptc.model;

/**
 * Estado del simulador ESP32: valores de sensores y conexión.
 * Capa: Modelo
 */
public class SimulatorState {

    /* ── Sensores ────────────────────────────────────────── */
    public volatile float   temperature = 25.0f;
    public volatile float   humidity    = 60.0f;

    /* ── Conexión ────────────────────────────────────────── */
    public volatile boolean connected    = false;
    public volatile int     messagesSent = 0;

    /* ── Configuración de dispositivo ───────────────────── */
    public String host       = AppConfig.DEFAULT_HOST;
    public int    port       = AppConfig.DEFAULT_PORT;
    public String deviceName = "ESP32-SIM-01";
    public int    deviceIndex = 1;
}
