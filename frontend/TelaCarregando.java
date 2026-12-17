package frontend;

import java.awt.*;
import java.awt.geom.*;
import javax.swing.*;

/** Tela mostrada enquanto uma tela é montada pela primeira vez: radar girando + "CARREGANDO". */
class TelaCarregando extends JPanel {

    private double t = 0;

    TelaCarregando() {
        setBackground(Tema.BG);
        new Timer(33, e -> {
            if (!isShowing()) return;
            t += 0.033;
            repaint();
        }).start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        double cx = w / 2.0, cy = h / 2.0 - 20;
        double r = 46;

        g2.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (r * 4),
                new float[]{0f, 1f}, new Color[]{new Color(30, 120, 60, 70), new Color(30, 120, 60, 0)}));
        g2.fill(new Ellipse2D.Double(cx - r * 4, cy - r * 4, r * 8, r * 8));

        g2.setStroke(new BasicStroke(1.4f));
        for (int i = 1; i <= 3; i++) {
            double rr = r * i / 3.0;
            g2.setColor(new Color(60, 220, 110, 60));
            g2.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
        }
        g2.draw(new Line2D.Double(cx - r, cy, cx + r, cy));
        g2.draw(new Line2D.Double(cx, cy - r, cx, cy + r));

        double ang = -(t * 200) % 360;
        g2.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r,
                new float[]{0f, 1f}, new Color[]{new Color(90, 255, 150, 150), new Color(90, 255, 150, 10)}));
        g2.fill(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, ang, 50, Arc2D.PIE));

        // "Pings" de animais aparecendo no radar
        for (int k = 0; k < 3; k++) {
            double a = Math.toRadians(40 + k * 115);
            double d = r * (0.45 + 0.18 * k);
            double fase = ((t * 1.2) + k * 0.33) % 1.0;
            int alfa = (int) (220 * (1 - fase));
            g2.setColor(new Color(255, 220, 90, alfa));
            double px = cx + Math.cos(a) * d, py = cy - Math.sin(a) * d;
            g2.fill(new Ellipse2D.Double(px - 3, py - 3, 6, 6));
            g2.setColor(new Color(255, 220, 90, alfa / 2));
            double rp = 3 + fase * 10;
            g2.draw(new Ellipse2D.Double(px - rp, py - rp, rp * 2, rp * 2));
        }

        String txt = "CARREGANDO" + ".".repeat(1 + (int) (t * 2.5) % 3);
        g2.setFont(Tema.F_LABEL.deriveFont(Font.BOLD, 14f));
        FontMetrics fm = g2.getFontMetrics();
        int tx = (int) cx - fm.stringWidth("CARREGANDO...") / 2;
        g2.setColor(Tema.GREENL);
        g2.drawString(txt, tx, (int) (cy + r + 34));
        g2.dispose();
    }
}
