package co.weather.model;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static co.weather.model.AppConfig.*;

/**
 * Modelo de datos de un cliente ESP32 conectado.
 * Capa: Modelo
 */
public class ClientData {

    public final String id;          // IP:puerto
    public final String ip;
    public volatile float   temp      = Float.NaN;
    public volatile float   hum       = Float.NaN;
    public volatile float   heatIndex = Float.NaN;
    public volatile int     rssi      = 0;
    public volatile long    lastSeen  = System.currentTimeMillis();
    public volatile int     msgCount  = 0;
    public volatile boolean online    = true;

    public final List<Float> histTemp = Collections.synchronizedList(new ArrayList<>());
    public final List<Float> histHum  = Collections.synchronizedList(new ArrayList<>());
    public final long connectedAt = System.currentTimeMillis();

    /** Nombre editable del dispositivo */
    public volatile String name;

    public ClientData(String id, String ip) {
        this.id   = id;
        this.ip   = ip;
        this.name = "ESP32-" + ip.replace(".", "")
                .substring(Math.max(0, ip.replace(".", "").length() - 4));
    }

    /** Registra una nueva lectura de temperatura y humedad. */
    public void push(float t, float h) {
        temp     = t;
        hum      = h;
        lastSeen = System.currentTimeMillis();
        msgCount++;

        synchronized (histTemp) {
            if (histTemp.size() >= HISTORY_SIZE) histTemp.remove(0);
            histTemp.add(t);
        }
        synchronized (histHum) {
            if (histHum.size() >= HISTORY_SIZE) histHum.remove(0);
            histHum.add(h);
        }
    }

    /** Devuelve el color asociado a la temperatura actual. */
    public Color tempColor() {
        if (Float.isNaN(temp)) return new Color(90, 118, 175);
        if (temp < 10)  return C_COLD;
        if (temp < 22)  return new Color(80, 200, 220);
        if (temp < 30)  return C_MILD;
        if (temp < 37)  return C_WARM;
        return C_HOT;
    }

    /** Devuelve una descripción textual de la condición climática. */
    public String condition() {
        if (Float.isNaN(temp) || Float.isNaN(hum)) return "Sin datos";
        if (temp < 5)  return "Helada";
        if (temp < 15) return "Frío";
        if (temp < 22) return "Fresco";
        if (temp < 28 && hum < 60) return "Confort";
        if (hum > 85)  return "Muy húmedo";
        if (hum > 70)  return "Húmedo";
        if (temp < 32) return "Cálido";
        if (temp < 38) return "Caluroso";
        return "Extremo";
    }

    /** Segundos desde que el cliente se conectó. */
    public long uptimeSeconds() {
        return (System.currentTimeMillis() - connectedAt) / 1000;
    }
}
