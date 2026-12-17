package jogo;

import java.awt.*;
import java.awt.geom.*;

/**
* Cópia do simulador (SIRATECH-SIMULADOR/frontend/Fazendeiro.java) para o mapa do Dashboard.
 * Fazendeiro — o personagem do jogador: anda pelo mundo (WASD/setas), corre com Shift.
 * Guarda a posição (pés) em coordenadas do mundo e sabe se desenhar, olhando para 4 lados.
 */
public final class Fazendeiro {

    public static final double RAIO = 9, VEL_ANDAR = 150, VEL_CORRER = 270;

    /** 0 = baixo, 1 = esquerda, 2 = direita, 3 = cima. */
    public int dir = 0;
    public double x, y;
    public boolean andando, correndo;
    public double passo;          // fase da caminhada
    public double parado;         // segundos parado (para respirar devagar)

    public Fazendeiro(double x, double y) { this.x = x; this.y = y; }

    public interface Livre { boolean em(double x, double y); }

    /** Um passo de tempo. mx/my = direção pedida (-1..1). Desliza nas paredes. */
    public void atualizar(double dt, double mx, double my, boolean correr, Livre livre) {
        double len = Math.hypot(mx, my);
        andando = len > 0.01;
        correndo = andando && correr;
        if (!andando) { parado += dt; return; }
        parado = 0;
        mx /= len; my /= len;
        if (Math.abs(mx) > Math.abs(my) + 0.01) dir = mx < 0 ? 1 : 2;
        else dir = my < 0 ? 3 : 0;
        double vel = correndo ? VEL_CORRER : VEL_ANDAR;
        double dx = mx * vel * dt, dy = my * vel * dt;
        // em passos pequenos para não atravessar cerca fina
        int n = (int) Math.ceil(Math.hypot(dx, dy) / 4);
        double sx = dx / n, sy = dy / n;
        boolean moveu = false;
        for (int i = 0; i < n; i++) {
            if (livre.em(x + sx, y + sy)) { x += sx; y += sy; moveu = true; }
            else if (sx != 0 && livre.em(x + sx, y)) { x += sx; moveu = true; }
            else if (sy != 0 && livre.em(x, y + sy)) { y += sy; moveu = true; }
        }
        if (moveu) passo += dt * (correndo ? 14 : 9);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Desenho (pés em x, y; olhando de cima, meio de lado — igual ao resto do mapa)
    // ══════════════════════════════════════════════════════════════════════════

    private static final Color PELE = new Color(232, 182, 140), PELE_ESC = new Color(196, 142, 104);
    private static final Color CAMISA = new Color(196, 52, 46), CAMISA_ESC = new Color(140, 32, 30);
    private static final Color CALCA = new Color(52, 82, 140), CALCA_ESC = new Color(36, 58, 104);
    private static final Color BOTA = new Color(84, 54, 30);
    private static final Color PALHA = new Color(232, 200, 120), PALHA_ESC = new Color(180, 146, 72);

    public void desenhar(Graphics2D g, double tempo) {
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.translate(x, y);
        double balanco = andando ? Math.sin(passo) : 0;
        double sobe = andando ? Math.abs(Math.cos(passo)) * 1.6 : Math.sin(parado * 2.2) * 0.5;

        // sombra
        d.setColor(new Color(0, 0, 0, 70));
        d.fill(new Ellipse2D.Double(-11, -4, 22, 8));

        boolean lado = dir == 1 || dir == 2;
        if (dir == 1) d.scale(-1, 1);   // esquerda = direita espelhada

        // pernas e botas
        if (lado) {
            perna(d, -2 + balanco * 4, 0, CALCA_ESC);
            perna(d, -2 - balanco * 4, 0, CALCA);
        } else {
            perna(d, -5, balanco * 2, CALCA);
            perna(d, 1, -balanco * 2, CALCA);
        }
        d.translate(0, -sobe);

        // braço de trás (só de lado)
        if (lado) braco(d, -1 - balanco * 5, CAMISA_ESC);

        // corpo (camisa xadrez)
        Shape corpo = new RoundRectangle2D.Double(lado ? -6 : -8, -26, lado ? 12 : 16, 15, 7, 7);
        d.setColor(CAMISA);
        d.fill(corpo);
        Graphics2D x2 = (Graphics2D) d.create();
        x2.clip(corpo);
        x2.setColor(CAMISA_ESC);
        for (int k = -10; k <= 10; k += 5) x2.fill(new Rectangle2D.Double(k, -26, 1.6, 15));
        x2.fill(new Rectangle2D.Double(-10, -21, 20, 1.6));
        x2.fill(new Rectangle2D.Double(-10, -16, 20, 1.6));
        x2.dispose();
        d.setColor(new Color(70, 44, 24));
        d.fill(new Rectangle2D.Double(lado ? -6 : -8, -13.5, lado ? 12 : 16, 2.4));   // cinto

        // braços
        if (lado) braco(d, -1 + balanco * 5, CAMISA);
        else {
            bracoFrente(d, -10.5, balanco * 2.5);
            bracoFrente(d, 7.5, -balanco * 2.5);
        }

        // cabeça
        d.setColor(PELE);
        d.fill(new Ellipse2D.Double(-6, -37, 12, 12));
        if (dir == 0) {
            d.setColor(new Color(50, 34, 24));
            d.fill(new Ellipse2D.Double(-3.4, -31, 2, 2.4));
            d.fill(new Ellipse2D.Double(1.4, -31, 2, 2.4));
            d.setColor(PELE_ESC);
            d.fill(new Ellipse2D.Double(-1, -29, 2, 1.6));
        } else if (lado) {
            d.setColor(new Color(50, 34, 24));
            d.fill(new Ellipse2D.Double(2.6, -31, 2, 2.4));
            d.setColor(PELE_ESC);
            d.fill(new Ellipse2D.Double(5, -29.5, 2.2, 2));
            d.setColor(new Color(90, 60, 34));
            d.fill(new Ellipse2D.Double(-6, -33, 5, 6));       // cabelo atrás
        } else {
            d.setColor(new Color(90, 60, 34));
            d.fill(new Ellipse2D.Double(-6, -35, 12, 10));     // nuca
        }

        // chapéu de palha
        d.setColor(new Color(0, 0, 0, 40));
        d.fill(new Ellipse2D.Double(-12, -36, 24, 9));
        d.setColor(PALHA);
        d.fill(new Ellipse2D.Double(-12.5, -39.5, 25, 9));
        d.setColor(PALHA_ESC);
        d.setStroke(new BasicStroke(0.8f));
        d.draw(new Ellipse2D.Double(-12.5, -39.5, 25, 9));
        d.setColor(PALHA);
        d.fill(new RoundRectangle2D.Double(-6.5, -45, 13, 9, 6, 6));
        d.setColor(new Color(140, 40, 30));
        d.fill(new Rectangle2D.Double(-6.5, -38.5, 13, 2));
        d.setColor(new Color(255, 240, 200, 120));
        d.fill(new Ellipse2D.Double(-4, -44.5, 5, 2.5));
        d.dispose();
    }

    private static void perna(Graphics2D d, double px, double py, Color c) {
        d.setColor(c);
        d.fill(new RoundRectangle2D.Double(px, -13 + py, 4.5, 11, 3, 3));
        d.setColor(BOTA);
        d.fill(new RoundRectangle2D.Double(px - 0.5, -3.5 + py, 5.5, 4, 2, 2));
    }

    private static void braco(Graphics2D d, double px, Color c) {
        d.setColor(c);
        d.fill(new RoundRectangle2D.Double(px - 2, -25, 4.5, 11, 4, 4));
        d.setColor(PELE);
        d.fill(new Ellipse2D.Double(px - 2, -15.5, 4.5, 4));
    }

    private static void bracoFrente(Graphics2D d, double px, double py) {
        d.setColor(CAMISA_ESC);
        d.fill(new RoundRectangle2D.Double(px, -25 + py, 3.5, 10, 3, 3));
        d.setColor(PELE);
        d.fill(new Ellipse2D.Double(px - 0.3, -16 + py, 4, 3.6));
    }

    /** De longe: um pino amarelo com brilho, para achar o fazendeiro no mapa do mundo. */
    public void desenharPino(Graphics2D g, double zoom, double tempo) {
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double s = 1 / zoom;
        double pulso = 1 + 0.25 * Math.sin(tempo * 4);
        d.setColor(new Color(255, 214, 70, 70));
        d.fill(new Ellipse2D.Double(x - 16 * s * pulso, y - 16 * s * pulso, 32 * s * pulso, 32 * s * pulso));
        d.setColor(new Color(255, 214, 70));
        Path2D pino = new Path2D.Double();
        pino.moveTo(x, y);
        pino.curveTo(x - 9 * s, y - 12 * s, x - 9 * s, y - 24 * s, x, y - 24 * s);
        pino.curveTo(x + 9 * s, y - 24 * s, x + 9 * s, y - 12 * s, x, y);
        d.fill(pino);
        d.setColor(new Color(120, 60, 0));
        d.setStroke(new BasicStroke((float) (1.5 * s)));
        d.draw(pino);
        d.setColor(new Color(196, 52, 46));
        d.fill(new Ellipse2D.Double(x - 4 * s, y - 20 * s, 8 * s, 8 * s));
        d.dispose();
    }
}
