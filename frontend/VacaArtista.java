package frontend;


import java.awt.*;
import java.awt.geom.*;

/**
 * VacaArtista — desenha uma vaca animada vista de cima (estilo jogo de fazenda).
 *
 * Convenção: a cabeça aponta para -Y (o chamador gira o Graphics conforme a
 * direção do movimento). A animação vem de:
 *   - passo:  fase do ciclo de caminhada (avança com a distância percorrida)
 *   - tempo:  relógio em segundos (rabo, respiração, cabeça comendo)
 */
public final class VacaArtista {

    /** Pose da vaca (no sistema não existe o estado do simulador). */
    public enum Pose { ANDANDO, COMENDO, BEBENDO, DESCANSANDO, PARADA }


    private VacaArtista() {}

    /** Pelagem por raça (cor do corpo, cor das manchas, tem manchas?). */
    public record Pelagem(Color corpo, Color mancha, boolean manchada, Color focinho) {}

    public static Pelagem pelagemDaRaca(String raca, int id) {
        String r = raca == null ? "" : raca.toLowerCase();
        if (r.contains("angus"))     return new Pelagem(new Color(38, 34, 34),   new Color(20, 18, 18),   false, new Color(70, 58, 58));
        if (r.contains("gir"))       return new Pelagem(new Color(168, 82, 46),  new Color(214, 170, 120), true,  new Color(196, 132, 110));
        if (r.contains("holand") || r.contains("holst"))
                                     return new Pelagem(new Color(242, 240, 234), new Color(30, 28, 28),   true,  new Color(232, 170, 170));
        if (r.contains("brahman"))   return new Pelagem(new Color(176, 170, 160), new Color(130, 124, 116), false, new Color(150, 120, 110));
        if (r.contains("hereford"))  return new Pelagem(new Color(150, 64, 36),  new Color(244, 240, 232), true,  new Color(232, 180, 170));
        if (r.contains("nelore"))    return new Pelagem(new Color(232, 230, 222), new Color(190, 188, 182), false, new Color(120, 110, 108));
        // Sem raça conhecida: varia pelo id para o rebanho não ficar igual
        Pelagem[] p = {
            new Pelagem(new Color(236, 228, 210), new Color(52, 44, 38), true, new Color(220, 170, 150)),
            new Pelagem(new Color(150, 98, 60), new Color(240, 232, 214), true, new Color(210, 160, 140)),
            new Pelagem(new Color(214, 206, 196), new Color(170, 160, 150), false, new Color(150, 120, 110)),
        };
        return p[Math.floorMod(id, p.length)];
    }

    /**
     * @param passo     fase da caminhada em radianos (0 = parado)
     * @param andando   true se está se movendo (patas se mexem)
     * @param tempo     relógio em segundos
     * @param semente   número fixo por animal (desencontra as animações)
     */
    public static void desenhar(Graphics2D g0, Pelagem pel, Pose estado,
                                double passo, boolean andando, double tempo, int semente) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        boolean comendo   = estado == Pose.COMENDO;
        boolean bebendo   = estado == Pose.BEBENDO;
        boolean deitada   = estado == Pose.DESCANSANDO;
        double  t         = tempo + semente * 0.37;

        Color corpo  = pel.corpo();
        Color escuro = mix(corpo, Color.BLACK, 0.35);
        Color claro  = mix(corpo, Color.WHITE, 0.25);
        Color casco  = new Color(40, 32, 28);

        // ── Patas (desenhadas antes do corpo, aparecem nas laterais) ─────────
        if (!deitada) {
            double amp = andando ? 3.2 : 0.0;
            double s1 = Math.sin(passo) * amp;
            double s2 = Math.sin(passo + Math.PI) * amp;
            perna(g, -8.5, -7 + s1, escuro, casco);   // dianteira esquerda
            perna(g,  8.5, -7 + s2, escuro, casco);   // dianteira direita
            perna(g, -8.5,  9 + s2, escuro, casco);   // traseira esquerda
            perna(g,  8.5,  9 + s1, escuro, casco);   // traseira direita
        }

        // ── Rabo (balança sempre, mais rápido quando anda) ───────────────────
        double swish = Math.sin(t * (andando ? 6 : 2.4)) * (deitada ? 3 : 6);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(escuro);
        Path2D rabo = new Path2D.Double();
        rabo.moveTo(0, 15);
        rabo.curveTo(swish * 0.4, 20, swish, 22, swish * 1.2, 26);
        g.draw(rabo);
        g.setColor(mix(escuro, Color.BLACK, 0.3));
        g.fill(new Ellipse2D.Double(swish * 1.2 - 2.2, 24.5, 4.4, 5));

        // ── Corpo (respira de leve) ───────────────────────────────────────────
        double resp  = Math.sin(t * 1.6) * 0.5;
        double bw    = (deitada ? 23 : 20) + resp;
        double bh    = deitada ? 28 : 31;
        RoundRectangle2D corpoForma = new RoundRectangle2D.Double(-bw / 2, -15, bw, bh, 15, 17);
        g.setPaint(new GradientPaint(-10, -15, claro, 10, 15, corpo));
        g.fill(corpoForma);

        if (pel.manchada()) {
            Shape clipAnt = g.getClip();
            g.clip(corpoForma);
            g.setColor(pel.mancha());
            java.util.Random rnd = new java.util.Random(semente * 31L + 7);
            for (int i = 0; i < 5; i++) {
                double mx = -10 + rnd.nextDouble() * 20, my = -14 + rnd.nextDouble() * 28;
                double mw = 5 + rnd.nextDouble() * 8,  mh = 5 + rnd.nextDouble() * 9;
                g.fill(new Ellipse2D.Double(mx - mw / 2, my - mh / 2, mw, mh));
            }
            g.setClip(clipAnt);
        }
        // Lombo (brilho na espinha)
        g.setColor(new Color(255, 255, 255, 40));
        g.fill(new RoundRectangle2D.Double(-2.5, -12, 5, 24, 5, 5));
        // Contorno
        g.setStroke(new BasicStroke(1.1f));
        g.setColor(new Color(0, 0, 0, 90));
        g.draw(corpoForma);

        // ── Cabeça (abaixa e mexe quando come ou bebe) ───────────────────────
        double headY = -21, headX = 0;
        if (comendo || bebendo) {
            headY = -25 + Math.sin(t * 5) * 1.2;
            headX = Math.sin(t * 2.3) * 1.5;
        } else if (deitada) {
            headY = -19; headX = 6;
        } else if (andando) {
            headY = -21 + Math.sin(passo * 2) * 0.8;
        }
        desenharCabeca(g, pel, headX, headY, t, comendo || bebendo);

        g.dispose();
    }

    private static void perna(Graphics2D g, double x, double y, Color cor, Color casco) {
        g.setColor(cor);
        g.fill(new Ellipse2D.Double(x - 2.6, y - 3.2, 5.2, 6.4));
        g.setColor(casco);
        g.fill(new Ellipse2D.Double(x - 2, y + 1.2, 4, 2.4));
    }

    private static void desenharCabeca(Graphics2D g, Pelagem pel, double cx, double cy, double t, boolean baixa) {
        Color corpo  = pel.corpo();
        Color escuro = mix(corpo, Color.BLACK, 0.3);

        // Orelhas (abanam)
        double orelha = Math.sin(t * 3.1) * 1.2;
        g.setColor(escuro);
        g.fill(new Ellipse2D.Double(cx - 10.5, cy - 1 + orelha, 6, 4));
        g.fill(new Ellipse2D.Double(cx + 4.5,  cy - 1 - orelha, 6, 4));
        g.setColor(mix(pel.focinho(), corpo, 0.4));
        g.fill(new Ellipse2D.Double(cx - 9.5, cy + orelha, 3.5, 2.2));
        g.fill(new Ellipse2D.Double(cx + 6,   cy - orelha, 3.5, 2.2));

        // Chifres
        g.setColor(new Color(226, 214, 176));
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D ch = new Path2D.Double();
        ch.moveTo(cx - 4, cy - 3); ch.quadTo(cx - 8, cy - 7, cx - 6.5, cy - 9);
        ch.moveTo(cx + 4, cy - 3); ch.quadTo(cx + 8, cy - 7, cx + 6.5, cy - 9);
        g.draw(ch);

        // Cabeça
        Ellipse2D cabeca = new Ellipse2D.Double(cx - 6.5, cy - 6, 13, 13);
        g.setColor(corpo);
        g.fill(cabeca);
        g.setColor(new Color(0, 0, 0, 80));
        g.setStroke(new BasicStroke(1f));
        g.draw(cabeca);

        // Focinho
        g.setColor(pel.focinho());
        g.fill(new Ellipse2D.Double(cx - 5, cy - (baixa ? 9.5 : 8), 10, 6.5));
        g.setColor(mix(pel.focinho(), Color.BLACK, 0.45));
        g.fill(new Ellipse2D.Double(cx - 3.2, cy - (baixa ? 8 : 6.5), 2, 1.6));
        g.fill(new Ellipse2D.Double(cx + 1.2, cy - (baixa ? 8 : 6.5), 2, 1.6));

        // Olhos (piscam de vez em quando)
        boolean pisca = ((t % 4.0) < 0.12);
        g.setColor(new Color(24, 18, 14));
        if (pisca) {
            g.fill(new Rectangle2D.Double(cx - 5, cy - 2, 3, 0.8));
            g.fill(new Rectangle2D.Double(cx + 2, cy - 2, 3, 0.8));
        } else {
            g.fill(new Ellipse2D.Double(cx - 5, cy - 3, 2.8, 2.8));
            g.fill(new Ellipse2D.Double(cx + 2.2, cy - 3, 2.8, 2.8));
            g.setColor(new Color(255, 255, 255, 210));
            g.fill(new Ellipse2D.Double(cx - 4.6, cy - 2.8, 1.1, 1.1));
            g.fill(new Ellipse2D.Double(cx + 2.6, cy - 2.8, 1.1, 1.1));
        }
    }

    static Color mix(Color a, Color b, double f) {
        f = Math.max(0, Math.min(1, f));
        return new Color(
            (int) (a.getRed()   + (b.getRed()   - a.getRed())   * f),
            (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * f),
            (int) (a.getBlue()  + (b.getBlue()  - a.getBlue())  * f),
            a.getAlpha());
    }
}
