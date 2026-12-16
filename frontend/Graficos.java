package frontend;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/**
 * Gráficos animados do painel (sem bibliotecas extras):
 *  - Rosca: fatias que "crescem" ao abrir, com total no meio e legenda;
 *  - Barras: colunas que sobem, com valor em cima e destaque ao passar o mouse.
 */
public final class Graficos {

    private Graficos() {}

    public record Fatia(String nome, double valor, Color cor) {}

    // ══════════════════════════════════════════════════════════════════════════
    // Rosca
    // ══════════════════════════════════════════════════════════════════════════
    public static class Rosca extends JComponent {
        private List<Fatia> fatias = new ArrayList<>();
        private String titulo, legendaCentro;
        private double progresso = 0;
        private int sobre = -1;
        private final Timer anim;

        public Rosca(String titulo, String legendaCentro) {
            this.titulo = titulo;
            this.legendaCentro = legendaCentro;
            setOpaque(false);
            setPreferredSize(new Dimension(260, 200));
            anim = new Timer(16, e -> {
                progresso += (1 - progresso) * 0.08;
                if (progresso > 0.998) { progresso = 1; ((Timer) e.getSource()).stop(); }
                repaint();
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                public void mouseMoved(MouseEvent e) {
                    int novo = fatiaEm(e.getX(), e.getY());
                    if (novo != sobre) { sobre = novo; repaint(); }
                }
            });
            addMouseListener(new MouseAdapter() {
                public void mouseExited(MouseEvent e) { sobre = -1; repaint(); }
            });
        }

        public void setDados(List<Fatia> novas) {
            fatias = new ArrayList<>(novas);
            progresso = 0;
            anim.restart();
        }

        private double total() { return fatias.stream().mapToDouble(Fatia::valor).sum(); }

        private Rectangle2D areaRosca() {
            int h = getHeight() - 34;
            double d = Math.min(h - 10, getWidth() * 0.5);
            return new Rectangle2D.Double(16, 30 + (h - d) / 2, d, d);
        }

        private int fatiaEm(int x, int y) {
            Rectangle2D r = areaRosca();
            double cx = r.getCenterX(), cy = r.getCenterY();
            double dist = Math.hypot(x - cx, y - cy);
            if (dist > r.getWidth() / 2 + 6 || dist < r.getWidth() / 2 * 0.58) return -1;
            double ang = Math.toDegrees(Math.atan2(-(y - cy), x - cx));
            double a0 = 90;
            double tot = total();
            if (tot <= 0) return -1;
            for (int i = 0; i < fatias.size(); i++) {
                double ext = -360 * fatias.get(i).valor() / tot;
                double ini = a0, fim = a0 + ext;
                double t = ang;
                while (t > ini) t -= 360;
                while (t <= fim) t += 360;
                if (t <= ini && t > fim) return i;
                a0 = fim;
            }
            return -1;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setFont(new Font("Segoe UI", Font.BOLD, 11));
            g.setColor(Tema.TEXT2);
            g.drawString(titulo, 4, 14);

            Rectangle2D r = areaRosca();
            double cx = r.getCenterX(), cy = r.getCenterY(), raio = r.getWidth() / 2;
            double tot = total();
            float esp = (float) (raio * 0.36);

            // trilho
            g.setStroke(new BasicStroke(esp, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 255, 255, 14));
            double rm = raio - esp / 2;
            g.draw(new Ellipse2D.Double(cx - rm, cy - rm, rm * 2, rm * 2));

            if (tot > 0) {
                double a0 = 90;
                double eased = 1 - Math.pow(1 - progresso, 3);
                for (int i = 0; i < fatias.size(); i++) {
                    Fatia f = fatias.get(i);
                    double ext = -360 * f.valor() / tot * eased;
                    double extra = i == sobre ? 5 : 0;
                    double rr = rm + extra * 0.4;
                    // brilho
                    g.setStroke(new BasicStroke(esp + 6 + (float) extra, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                    g.setColor(new Color(f.cor().getRed(), f.cor().getGreen(), f.cor().getBlue(), i == sobre ? 70 : 30));
                    g.draw(new Arc2D.Double(cx - rr, cy - rr, rr * 2, rr * 2, a0, ext, Arc2D.OPEN));
                    g.setStroke(new BasicStroke(esp + (float) extra, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                    g.setPaint(new GradientPaint((float) (cx - raio), (float) (cy - raio), Tema.misturar(f.cor(), Color.WHITE, 0.2),
                        (float) (cx + raio), (float) (cy + raio), Tema.misturar(f.cor(), Color.BLACK, 0.2)));
                    g.draw(new Arc2D.Double(cx - rr, cy - rr, rr * 2, rr * 2, a0, ext, Arc2D.OPEN));
                    // separador fino entre fatias
                    if (fatias.size() > 1) {
                        double rad = Math.toRadians(a0);
                        g.setStroke(new BasicStroke(2f));
                        g.setColor(Tema.CARD);
                        g.draw(new Line2D.Double(cx + Math.cos(rad) * (raio - esp - 2), cy - Math.sin(rad) * (raio - esp - 2),
                            cx + Math.cos(rad) * (raio + 4), cy - Math.sin(rad) * (raio + 4)));
                    }
                    a0 += ext;
                }
            }
            // centro
            String centro = sobre >= 0 ? String.valueOf((long) fatias.get(sobre).valor()) : String.valueOf((long) Math.round(tot * progresso));
            String sub = sobre >= 0 ? fatias.get(sobre).nome() : legendaCentro;
            g.setFont(new Font("Segoe UI", Font.BOLD, (int) Math.max(16, raio * 0.42)));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Color.WHITE);
            g.drawString(centro, (float) (cx - fm.stringWidth(centro) / 2.0), (float) (cy + fm.getAscent() * 0.32));
            g.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            fm = g.getFontMetrics();
            g.setColor(Tema.TEXT3);
            g.drawString(sub, (float) (cx - fm.stringWidth(sub) / 2.0), (float) (cy + raio * 0.36));

            // legenda à direita
            int lx = (int) (r.getMaxX() + 18), ly = (int) (r.getY() + 10);
            g.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            fm = g.getFontMetrics();
            for (int i = 0; i < fatias.size(); i++) {
                Fatia f = fatias.get(i);
                int y = ly + i * 24;
                if (y > getHeight() - 8) break;
                if (i == sobre) {
                    g.setColor(new Color(255, 255, 255, 18));
                    g.fillRoundRect(lx - 6, y - 13, getWidth() - lx, 20, 8, 8);
                }
                g.setColor(f.cor());
                g.fillRoundRect(lx, y - 8, 10, 10, 4, 4);
                g.setColor(Tema.TEXT);
                g.drawString(f.nome(), lx + 16, y + 1);
                String v = String.valueOf((long) f.valor());
                String pct = tot > 0 ? Math.round(f.valor() * 100 / tot) + "%" : "";
                g.setColor(Tema.TEXT3);
                g.drawString(pct, getWidth() - fm.stringWidth(pct) - 6, y + 1);
                g.setColor(Color.WHITE);
                g.drawString(v, getWidth() - fm.stringWidth(pct) - fm.stringWidth(v) - 14, y + 1);
            }
            if (fatias.isEmpty()) {
                g.setColor(Tema.TEXT3);
                g.drawString("Sem dados", lx, ly + 4);
            }
            g.dispose();
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Barras
    // ══════════════════════════════════════════════════════════════════════════
    public static class Barras extends JComponent {
        private String[] rotulos = new String[0];
        private double[] valores = new double[0];
        private final String titulo;
        private final Color cor;
        private double progresso = 0;
        private int sobre = -1;
        private final Timer anim;

        public Barras(String titulo, Color cor) {
            this.titulo = titulo;
            this.cor = cor;
            setOpaque(false);
            setPreferredSize(new Dimension(320, 200));
            anim = new Timer(16, e -> {
                progresso += (1 - progresso) * 0.07;
                if (progresso > 0.998) { progresso = 1; ((Timer) e.getSource()).stop(); }
                repaint();
            });
            addMouseMotionListener(new MouseMotionAdapter() {
                public void mouseMoved(MouseEvent e) {
                    int n = valores.length;
                    int novo = -1;
                    if (n > 0) {
                        double larg = (getWidth() - 40.0) / n;
                        int i = (int) ((e.getX() - 30) / larg);
                        if (i >= 0 && i < n) novo = i;
                    }
                    if (novo != sobre) { sobre = novo; repaint(); }
                }
            });
            addMouseListener(new MouseAdapter() {
                public void mouseExited(MouseEvent e) { sobre = -1; repaint(); }
            });
        }

        public void setDados(String[] rotulos, double[] valores) {
            this.rotulos = rotulos;
            this.valores = valores;
            progresso = 0;
            anim.restart();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setFont(new Font("Segoe UI", Font.BOLD, 11));
            g.setColor(Tema.TEXT2);
            g.drawString(titulo, 4, 14);

            int topo = 30, base = h - 22, esq = 30, dir = w - 10;
            double max = 1;
            for (double v : valores) max = Math.max(max, v);
            max = Math.ceil(max * 1.15);

            // linhas de grade
            g.setFont(new Font("Segoe UI", Font.PLAIN, 9));
            FontMetrics fm = g.getFontMetrics();
            for (int i = 0; i <= 4; i++) {
                int y = base - (base - topo) * i / 4;
                g.setColor(new Color(255, 255, 255, i == 0 ? 40 : 14));
                g.drawLine(esq, y, dir, y);
                String t = String.valueOf((long) Math.round(max * i / 4));
                g.setColor(Tema.TEXT3);
                g.drawString(t, esq - fm.stringWidth(t) - 6, y + 3);
            }

            int n = valores.length;
            if (n == 0) { g.dispose(); return; }
            double larg = (dir - esq) / (double) n;
            double bw = Math.max(4, larg * 0.62);
            double eased = 1 - Math.pow(1 - progresso, 3);
            for (int i = 0; i < n; i++) {
                // cada barra começa um pouquinho depois da anterior (efeito "onda")
                double atraso = Math.max(0, Math.min(1, eased * 1.4 - i * 0.4 / n));
                double vh = (base - topo) * (valores[i] / max) * atraso;
                double x = esq + i * larg + (larg - bw) / 2;
                boolean ativo = i == sobre;
                Color c = ativo ? Tema.misturar(cor, Color.WHITE, 0.25) : cor;
                if (vh > 0.5) {
                    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), ativo ? 70 : 35));
                    g.fill(new RoundRectangle2D.Double(x - 3, base - vh - 3, bw + 6, vh + 3, 8, 8));
                    g.setPaint(new GradientPaint(0, (float) (base - vh), Tema.misturar(c, Color.WHITE, 0.15), 0, base,
                        Tema.misturar(c, Color.BLACK, 0.45)));
                    g.fill(new RoundRectangle2D.Double(x, base - vh, bw, vh, 6, 6));
                    g.setColor(new Color(255, 255, 255, 70));
                    g.fill(new RoundRectangle2D.Double(x + 1, base - vh, bw - 2, Math.min(3, vh), 3, 3));
                }
                if (ativo || (n <= 10 && valores[i] > 0)) {
                    String v = String.valueOf((long) valores[i]);
                    g.setFont(new Font("Segoe UI", Font.BOLD, 10));
                    fm = g.getFontMetrics();
                    g.setColor(ativo ? Color.WHITE : Tema.TEXT2);
                    g.drawString(v, (float) (x + bw / 2 - fm.stringWidth(v) / 2.0), (float) (base - vh - 5));
                }
                int passoRot = (int) Math.ceil(30.0 / Math.max(1, larg));
                if (i < rotulos.length && (n - 1 - i) % passoRot == 0) {
                    g.setFont(new Font("Segoe UI", Font.PLAIN, 9));
                    fm = g.getFontMetrics();
                    g.setColor(ativo ? Color.WHITE : Tema.TEXT3);
                    g.drawString(rotulos[i], (float) (x + bw / 2 - fm.stringWidth(rotulos[i]) / 2.0), base + 14);
                }
            }
            g.dispose();
        }
    }
}
