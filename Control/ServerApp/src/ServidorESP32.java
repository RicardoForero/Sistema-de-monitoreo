import java.io.*;
import java.net.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Servidor TCP en Java para recibir datos JSON del ESP32.
 *
 * Compilar : javac ServidorESP32.java
 * Ejecutar : java ServidorESP32
 *
 * El servidor escucha en el puerto 5000 (configurable).
 * Acepta múltiples clientes de forma concurrente usando hilos.
 * Cada línea recibida se trata como un mensaje JSON completo.
 */
public class ServidorESP32 {

    // ===================== CONFIGURACIÓN =====================
    private static final int    PUERTO        = 5000;
    private static final String SEPARADOR     = "─".repeat(55);
    
    // =========================================================

    public static void main(String[] args) throws IOException {
        System.out.println(SEPARADOR);
        System.out.println("  Servidor TCP — ESP32 JSON Receiver");
        System.out.println("  Puerto: " + PUERTO);
        System.out.println(SEPARADOR);


        try (ServerSocket servidor = new ServerSocket(PUERTO)) {
            System.out.println("[OK] Esperando conexiones...\n");

            while (true) {
                Socket cliente = servidor.accept();
                // Cada cliente se maneja en su propio hilo
                new Thread(new ManejadorCliente(cliente)).start();
            }
        }
    }

    // ── Hilo por cliente ──────────────────────────────────────
    static class ManejadorCliente implements Runnable {

        private final Socket socket;
        private String json;
        private static final DateTimeFormatter FMT =
                DateTimeFormatter.ofPattern("HH:mm:ss");

        ManejadorCliente(Socket socket) {
            this.socket = socket;
            this.json = null;
        }

        @Override
        public void run() {
            String ip = socket.getInetAddress().getHostAddress();
            System.out.printf("[+] Conexión desde %s%n", ip);
             try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            WeatherDashboard app = new WeatherDashboard();
            app.setVisible(true);
        });

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()))) {

                String linea;
                while ((linea = reader.readLine()) != null) {
                    linea = linea.trim();
                    if (!linea.isEmpty()) {
                        procesarMensaje(linea, ip);
                        this.json=linea;
                    }
                }
            } catch (IOException e) {
                System.out.printf("[!] Conexión cerrada: %s (%s)%n", ip, e.getMessage());
            } finally {
                try { socket.close(); } catch (IOException ignored) {}
                System.out.printf("[-] Desconectado: %s%n", ip);
            }
        }

        private void procesarMensaje(String json, String ip) {
            String hora = LocalTime.now().format(FMT);

            // Parseo manual ligero (sin dependencias externas)
            String id          = extraer(json, "id");
            String dispositivo = extraer(json, "dispositivo");
            String timestamp   = extraer(json, "timestamp");
            String temp        = extraer(json, "temperatura");
            String humedad     = extraer(json, "humedad");
            String luz         = extraer(json, "luz");
            String rssi        = extraer(json, "rssi");
            String ipEsp       = extraer(json, "ip");

            System.out.println(SEPARADOR);
            System.out.printf("[%s] Mensaje #%s de %s (%s)%n",
                    hora, id, dispositivo, ip);
            System.out.printf("  Temperatura : %s °C%n", temp);
            System.out.printf("  Humedad     : %s %%%n", humedad);
            System.out.printf("  Luz (ADC)   : %s%n", luz);
            System.out.printf("  RSSI        : %s dBm%n", rssi);
            System.out.printf("  IP ESP32    : %s%n", ipEsp);
            System.out.printf("  Uptime      : %s ms%n", timestamp);
            System.out.println("  JSON raw    : " + json);
        }

        /**
         * Extrae el valor de una clave JSON simple (string o número).
         * No usa librerías externas para mantener el ejemplo sin dependencias.
         * Para producción usa Gson o Jackson.
         */
        private String extraer(String json, String clave) {
            // Busca "clave": valor  o  "clave":"valor"
            String patron = "\"" + clave + "\"";
            int idx = json.indexOf(patron);
            if (idx == -1) return "N/A";

            int colon = json.indexOf(':', idx + patron.length());
            if (colon == -1) return "N/A";

            // Avanzar espacios
            int start = colon + 1;
            while (start < json.length() && json.charAt(start) == ' ') start++;

            if (start >= json.length()) return "N/A";

            if (json.charAt(start) == '"') {
                // Valor string
                int end = json.indexOf('"', start + 1);
                return end == -1 ? "N/A" : json.substring(start + 1, end);
            } else {
                // Valor numérico
                int end = start;
                while (end < json.length() &&
                       (Character.isDigit(json.charAt(end)) ||
                        json.charAt(end) == '.' ||
                        json.charAt(end) == '-')) end++;
                return json.substring(start, end);
            }
        }
    public String getTempeture(){
        return extraer(json, "temperatura");
    }
    public String getJson(){
        return this.json;
    }
    }
    
}
