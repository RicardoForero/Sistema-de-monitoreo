package co.weather.presenter;

import co.weather.presenter.Presenter;
import co.weather.view.MainView;

import javax.swing.*;

/**
 * ╔══════════════════════════════════════════════════════╗
 * ║   ESP32 Multi-Client Weather Station  (MVC)         ║
 * ║   Servidor TCP multi-hilo + GUI animada             ║
 * ╠══════════════════════════════════════════════════════╣
 * ║  Compilar : javac -d out -sourcepath . Main.java    ║
 * ║  Ejecutar : java -cp out Main                       ║
 * ║  Puerto   : 5000 (configurar en model/AppConfig)    ║
 * ╚══════════════════════════════════════════════════════╝
 *
 *  Arquitectura MVC:
 *  ┌─────────────┐    ┌──────────────────┐    ┌──────────────────┐
 *  │   Modelo    │◄───│   Controlador    │───►│     Vista        │
 *  │ ClientData  │    │ WeatherController│    │ MainView         │
 *  │ AppConfig   │    │                  │    │ ClientCard       │
 *  │ Particle    │    │                  │    │ WeatherScene     │
 *  └─────────────┘    └──────────────────┘    │ MiniGauge        │
 *                                             │ MiniGraph        │
 *                                             │ LogPanel         │
 *                                             └──────────────────┘
 *  Utilidades:
 *  └── util/JsonParser  — parseo de JSON sin dependencias
 */
public class Main {

    public static void main(String[] args) {
        // Aplicar look & feel cross-platform antes de crear la UI
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            // 1. Crear la vista
            MainView view = new MainView();

            // 2. Crear el controlador con referencia a la vista
            Presenter presenter = new Presenter(view);

            // 3. Iniciar la lógica (servidor, timers, reloj)
            presenter.start();

            // 4. Mostrar la ventana
            view.setVisible(true);
        });
    }
}
