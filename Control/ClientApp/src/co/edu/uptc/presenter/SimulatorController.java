package co.edu.uptc.presenter;

import co.edu.uptc.model.AppConfig;
import co.edu.uptc.model.SimulatorState;
import co.edu.uptc.model.util.SensorUtils;
import co.edu.uptc.view.MainView;

import javax.swing.*;
import java.io.*;
import java.net.Socket;
import java.util.concurrent.*;

import static co.edu.uptc.model.AppConfig.*;

/**
 * Controlador principal del simulador ESP32.
 * Coordina el modelo ({@link SimulatorState}) y la vista ({@link MainView}).
 * Gestiona la sincronización de controles, la conexión TCP y el envío de datos.
 * Capa: Controlador
 */
public class SimulatorController {

    private final SimulatorState state;
    private final MainView       view;

    /* ── Red ─────────────────────────────────────────────── */
    private Socket               socket;
    private PrintWriter          writer;
    private ScheduledExecutorService scheduler;

    /* ── Constructor ─────────────────────────────────────── */
    public SimulatorController(SimulatorState state, MainView view) {
        this.state = state;
        this.view  = view;
    }

    /* ── Inicialización ──────────────────────────────────── */
    public void init() {
        wireControls();
        startRenderLoop();
    }

    /* ═══════════════════════════════════════════════════════
       CABLES ENTRE CONTROLES Y MODELO
       ═══════════════════════════════════════════════════════ */
    private void wireControls() {

        // Knob de temperatura
        view.tempKnob.onValueChange = v -> {
            state.temperature = v;
            syncAll();
        };

        // Knob de humedad
        view.humKnob.onValueChange = v -> {
            state.humidity = v;
            syncAll();
        };

        // Slider de temperatura
        view.tempSlider.onValueChange = v -> {
            state.temperature = v;
            syncAll();
        };

        // Slider de humedad
        view.humSlider.onValueChange = v -> {
            state.humidity = v;
            syncAll();
        };

        // XY Pad
        view.xyPad.onMove = (t, h) -> {
            state.temperature = t;
            state.humidity    = h;
            syncAll();
        };

        // Botón conectar / desconectar
        view.connectBtn.addActionListener(e -> toggleConnection());
    }

    /* ═══════════════════════════════════════════════════════
       SINCRONIZACIÓN DE CONTROLES
       ═══════════════════════════════════════════════════════ */

    /**
     * Propaga los valores del modelo a todos los controles visuales
     * y actualiza los labels. Se llama cuando cualquier control cambia.
     */
    private void syncAll() {
        view.tempKnob.setValue(state.temperature);
        view.humKnob.setValue(state.humidity);
        view.tempSlider.setValue(state.temperature);
        view.humSlider.setValue(state.humidity);
        view.xyPad.setValues(state.temperature, state.humidity);
        updateLabels();
        view.repaint();
    }

    private void updateLabels() {
        float hi = SensorUtils.computeHeatIndex(state.temperature, state.humidity);
        view.updateLabels(
                state.temperature, state.humidity, hi,
                state.messagesSent, state.connected,
                state.host, state.port);
    }

    /* ═══════════════════════════════════════════════════════
       LOOP DE RENDER (30 FPS)
       ═══════════════════════════════════════════════════════ */
    private void startRenderLoop() {
        Timer t = new Timer(33, e -> {
            view.tempKnob.repaint();
            view.humKnob.repaint();
            view.xyPad.repaint();
            view.preview.repaint();
            updateLabels();
        });
        t.start();
    }

    /* ═══════════════════════════════════════════════════════
       CONEXIÓN TCP
       ═══════════════════════════════════════════════════════ */
    private void toggleConnection() {
        if (state.connected) {
            disconnect();
        } else {
            connect();
        }
    }

    private void connect() {
        state.host = view.hostField.getText().trim();
        try { state.port = Integer.parseInt(view.portField.getText().trim()); }
        catch (NumberFormatException e) { state.port = AppConfig.DEFAULT_PORT; }

        String name = view.nameField.getText().trim();
        state.deviceName = name.isEmpty() ? "ESP32-SIM-01" : name;

        try {
            socket = new Socket(state.host, state.port);
            writer = new PrintWriter(new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream())), true);
            state.connected    = true;
            state.messagesSent = 0;

            view.showConnected(state.host, state.port,
                    AppConfig.SEND_INTERVAL_MS / 1000);
            view.logArea.log("✓ Conectado a " + state.host + ":" + state.port, ACCENT);

            scheduler = Executors.newSingleThreadScheduledExecutor();
            scheduler.scheduleAtFixedRate(
                    () -> sendData(state.deviceName),
                    0, AppConfig.SEND_INTERVAL_MS, TimeUnit.MILLISECONDS);

        } catch (IOException ex) {
            view.logArea.log("✗ Error: " + ex.getMessage(), HOT);
            view.statusLbl.setText("Error de conexión: " + ex.getMessage());
        }
    }

    private void disconnect() {
        state.connected = false;
        if (scheduler != null) scheduler.shutdownNow();
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        writer = null;

        view.showDisconnected();
        view.logArea.log("— Desconectado", MUTED);
    }

    private void sendData(String deviceName) {
        if (!state.connected || writer == null) return;
        try {
            float t  = state.temperature;
            float h  = state.humidity;
            float hi = SensorUtils.computeHeatIndex(t, h);
            int rssi = -50 - (int)(Math.random() * 30);
            String ip = socket.getLocalAddress().getHostAddress();
            state.messagesSent++;

            String json = String.format(
                    "{\"id\":%d,\"dispositivo\":\"%s\",\"timestamp\":%d," +
                    "\"sensores\":{\"temperatura\":%.1f,\"humedad\":%.1f,\"indice_calor\":%.1f}," +
                    "\"red\":{\"rssi\":%d,\"ip\":\"%s\"}}",
                    state.messagesSent, deviceName, System.currentTimeMillis(),
                    t, h, hi, rssi, ip);

            writer.println(json);
            if (writer.checkError()) throw new IOException("Broken pipe");

            SwingUtilities.invokeLater(() -> {
                view.msgCountLbl.setText(String.valueOf(state.messagesSent));
                view.logArea.log(String.format("→ #%d  T=%.1f°  H=%.0f%%  HI=%.1f°",
                        state.messagesSent, t, h, hi), TEXT);
            });

        } catch (IOException ex) {
            SwingUtilities.invokeLater(() -> {
                view.logArea.log("✗ Envío fallido: " + ex.getMessage(), HOT);
                disconnect();
            });
        }
    }
}
