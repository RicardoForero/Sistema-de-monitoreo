package co.weather.model;

/**
 * Representa una partícula de la escena animada (lluvia, nieve, chispa).
 * Capa: Modelo
 */
public class Particle {

    public float  x, y, vx, vy;
    public int    life;
    public String type;

    public Particle(float x, float y, float vx, float vy, String type) {
        this.x    = x;
        this.y    = y;
        this.vx   = vx;
        this.vy   = vy;
        this.type = type;
        this.life = type.equals("spark") ? 35 : type.equals("snow") ? 110 : 70;
    }
}
