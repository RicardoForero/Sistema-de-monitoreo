package co.weather.presenter;

import co.weather.model.AppConfig;
import co.weather.model.ClientData;
import co.weather.model.util.JsonParser;
import co.weather.view.ClientCard;
import co.weather.view.MainView;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static co.weather.model.AppConfig.*;

/**
 * Controlador principal de la aplicación Weather Station.
 * Coordina el modelo ({@link ClientData}) y la vista ({@link MainView}).
 * Gestiona el servidor TCP, el parser de datos y los timers de animación.
 * Capa: Controlador
 */
public class Presenter {

    /* ── Estado del modelo ──────────────────────────────── */
    private final ConcurrentHashMap<String, ClientData> clients       = new ConcurrentHashMap<>();
    private final AtomicInteger                          totalMessages = new AtomicInteger(0);

    /* ── Referencia a la vista ──────────────────────────── */
    private final MainView view;

    /* ── Red ────────────────────────────────────────────── */
    private ServerSocket    serverSocket;
    private ExecutorService pool = Executors.newCachedThreadPool();

    /* ── Constructor ─────────────────────────────────────── */
    public Presenter(MainView view) {
        this.view = view;
    }

    /* ── Inicialización ──────────────────────────────────── */
    public void start() {
        view.startClock();
        startAnimationTimer();
        startServer();
        addShutdownHook();
    }

    /* ═══════════════════════════════════════════════════════
       TIMER DE ANIMACIÓN
       ═══════════════════════════════════════════════════════ */
    private void startAnimationTimer() {
        Timer t = new Timer(1000 / AppConfig.ANIM_FPS, e -> {
            // Refrescar todas las tarjetas
            for (ClientCard card : view.cards.values()) {
                card.refresh();
            }

            // Actualizar contadores del header
            long online = clients.values().stream().filter(c -> c.online).count();
            view.updateHeaderStats(online, totalMessages.get());

            // Marcar offline los que no responden en 10s
            long now = System.currentTimeMillis();
            for (ClientData d : clients.values()) {
                boolean wasOnline = d.online;
                d.online = (now - d.lastSeen) < 10_000;
                if (wasOnline && !d.online) {
                    view.logPanel.addEntry("✗ " + d.name + " sin respuesta", C_HOT);
                    view.setStatus("Sin respuesta: " + d.ip, C_WARM);
                }
            }
        });
        t.setCoalesce(true);
        t.start();
    }

    /* ═══════════════════════════════════════════════════════
       SERVIDOR TCP MULTI-HILO
       ═══════════════════════════════════════════════════════ */
    private void startServer() {
        pool.submit(() -> {
            try {
                serverSocket = new ServerSocket(AppConfig.SERVER_PORT);
                view.setStatus("Servidor activo en puerto " + AppConfig.SERVER_PORT, C_ACCENT);
                view.logPanel.addEntry("+ Servidor iniciado :" + AppConfig.SERVER_PORT, C_ACCENT);

                while (!serverSocket.isClosed()) {
                    try {
                        Socket sock = serverSocket.accept();
                        if (clients.size() >= AppConfig.MAX_CLIENTS) {
                            view.logPanel.addEntry("! Límite alcanzado (" + AppConfig.MAX_CLIENTS + ")", C_HOT);
                            sock.close();
                            continue;
                        }
                        pool.submit(() -> handleClient(sock));
                    } catch (IOException ex) {
                        if (!serverSocket.isClosed())
                            view.logPanel.addEntry("! Accept error: " + ex.getMessage(), C_HOT);
                    }
                }
            } catch (IOException ex) {
                view.setStatus("Error al iniciar servidor: " + ex.getMessage(), C_HOT);
                view.logPanel.addEntry("! " + ex.getMessage(), C_HOT);
            }
        });
    }

    /* ── Gestión de cada cliente ────────────────────────── */
    private void handleClient(Socket sock) {
        String ip   = sock.getInetAddress().getHostAddress();
        int    port = sock.getPort();
        String id   = ip + ":" + port;

        ClientData data = new ClientData(id, ip);
        clients.put(id, data);

        // Notificar a la vista que cree la tarjeta
        view.addOrUpdateCard(data, () -> removeCard(id));

        view.logPanel.addEntry("✓ Conectado: " + ip, C_ACCENT);
        view.setStatus("Nuevo cliente: " + ip + " | Total: " + clients.size(), C_ACCENT);

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(sock.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String finalLine = line.trim();
                if (!finalLine.isEmpty()) parseAndUpdate(data, finalLine);
            }
        } catch (IOException ex) {
            view.logPanel.addEntry("! " + ip + ": " + ex.getMessage(), C_HOT);
        } finally {
            data.online = false;
            clients.remove(id);
            view.logPanel.addEntry("✗ Desconectado: " + ip, C_WARM);
            view.setStatus("Desconectado: " + ip + " | Activos: " + clients.size(), C_MUTED);
        }
    }

    /** Parsea el JSON recibido y actualiza el modelo. */
    private void parseAndUpdate(ClientData data, String json) {
        try {
            float t  = JsonParser.parseFloat(json, "temperatura");
            float h  = JsonParser.parseFloat(json, "humedad");
            float hi = JsonParser.parseFloat(json, "indice_calor");
            int   r  = JsonParser.parseInt(json,   "rssi");

            SwingUtilities.invokeLater(() -> {
                data.push(t, h);
                data.heatIndex = hi;
                data.rssi      = r;
                data.online    = true;
                totalMessages.incrementAndGet();

                String msg = String.format("%.1f°C %.0f%% — %s", t, h, data.name);
                view.setStatus(msg + " | Total msgs: " + totalMessages.get(), C_TEXT);
            });
        } catch (Exception ex) {
            view.logPanel.addEntry(
                    "! JSON inválido: " + json.substring(0, Math.min(30, json.length())), C_HOT);
        }
    }

    /** Elimina la tarjeta de un cliente offline de la vista. */
    private void removeCard(String clientId) {
        view.removeCard(clientId);
        String ip = clientId.split(":")[0];
        view.logPanel.addEntry("— Tarjeta eliminada: " + ip, C_MUTED);

        long online = clients.values().stream().filter(c -> c.online).count();
        view.updateHeaderStats(online, totalMessages.get());
    }

    /* ── Shutdown hook ───────────────────────────────────── */
    private void addShutdownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            pool.shutdownNow();
            try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) {}
        }));
    }
}
