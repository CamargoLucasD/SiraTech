package frontend;

import java.awt.*;
import javax.swing.*;

/**
 * Faixa fina e brilhante no topo da janela enquanto os dados chegam do banco.
 * Fica por cima de tudo (glass pane) sem bloquear cliques. Só aparece se a espera
 * passar de um instante, para não piscar em buscas rápidas.
 */
class BarraCarregando extends JComponent {

    private int ativos = 0;
    private long inicio;
    private double t = 0;
    private final Timer anim;

    BarraCarregando() {
        setOpaque(false);
        anim = new Timer(16, e -> { t += 0.016; repaint(0, 0, getWidth(), 6); });
    }

    void iniciar() {
        if (ativos++ == 0) {
            inicio = System.currentTimeMillis();
            t = 0;
            anim.start();
        }
    }

    boolean ativa() { return ativos > 0; }

    void parar() {
        if (ativos > 0 && --ativos == 0) {
            anim.stop();
            repaint(0, 0, getWidth(), 6);
        }
    }

    @Override
    public boolean contains(int x, int y) {
        return false; // nunca intercepta o mouse
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (ativos == 0 || System.currentTimeMillis() - inicio < 120) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        g2.setColor(new Color(20, 60, 30, 160));
        g2.fillRect(0, 0, w, 3);
        double f = (t * 0.9) % 1.0;
        int seg = Math.max(120, w / 4);
        int x = (int) (-seg + f * (w + seg));
        g2.setPaint(new LinearGradientPaint(x, 0, x + seg, 0, new float[]{0f, 0.7f, 1f},
                new Color[]{new Color(90, 255, 150, 0), new Color(90, 255, 150, 230), new Color(200, 255, 220, 255)}));
        g2.fillRect(x, 0, seg, 3);
        g2.setColor(new Color(90, 255, 150, 60));
        g2.fillRect(x, 3, seg, 3);
        g2.dispose();
    }
}
