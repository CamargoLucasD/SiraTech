package jogo;
// Copiado do SIRATECH-SIMULADOR (mesmo desenho da fazenda no jogo e no sistema).

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * CenarioArtista — desenha o mapa da fazenda com aparência de jogo "pintado à mão".
 *
 * Duas partes:
 *  1. Chão fixo (desenhado uma vez numa imagem): grama natural, rio, lago,
 *     bebedouros, caminhos de terra, cochos, celeiro, muro, cercas, arbustos,
 *     pedras e flores.
 *  2. Árvores vivas (desenhadas a cada quadro): a copa balança com o vento e a
 *     sombra gira conforme a posição do sol.
 *
 * O desenho mantém o mesmo "layout" do mapa antigo (posições de lago, caminhos,
 * curral, cercas e totens), só muda a aparência.
 */
public final class CenarioArtista {

    /** Tamanho do cenário de UMA fazenda (um lote do mundo). */
    public static final int W = backend.Mundo.LOTE_W;
    public static final int H = backend.Mundo.LOTE_H;

    private CenarioArtista() {}

    // ══════════════════════════════════════════════════════════════════════════
    // Geometria compartilhada (também usada por outras partes: poças, borboletas)
    // ══════════════════════════════════════════════════════════════════════════

    /** Margem direita do rio na altura y. */
    private static double margemRio(double y) {
        return 132 + 20 * Math.sin(y / 70.0) + 10 * Math.sin(y / 23.0 + 1);
    }

    public static Shape rio() {
        Path2D p = new Path2D.Double();
        double y0 = 262, y1 = 838, meio = (y0 + y1) / 2, metade = (y1 - y0) / 2;
        p.moveTo(-20, y0);
        for (double y = y0; y <= y1; y += 6) {
            double env = Math.pow(Math.max(0, 1 - Math.pow((y - meio) / metade, 2)), 0.3);
            p.lineTo(-20 + (margemRio(y) + 20) * env, y);
        }
        p.lineTo(-20, y1);
        p.closePath();
        return p;
    }

    public static Shape lago() {
        double cx = 330, cy = 650, rw = 175, rh = 105;
        Path2D p = new Path2D.Double();
        for (int i = 0; i <= 72; i++) {
            double a = i * Math.PI * 2 / 72;
            double r = 1 + 0.07 * Math.sin(3 * a + 1) + 0.05 * Math.sin(5 * a + 2) + 0.03 * Math.sin(9 * a);
            double x = cx + Math.cos(a) * rw * r, y = cy + Math.sin(a) * rh * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }

    private static Shape caminhoHorizontal() {
        Path2D p = new Path2D.Double();
        p.moveTo(-20, 504);
        for (int x = 0; x <= W + 20; x += 10) p.lineTo(x, 504 + 6 * Math.sin(x / 120.0));
        return p;
    }

    private static Shape caminhoVertical() {
        Path2D p = new Path2D.Double();
        p.moveTo(664, -20);
        for (int y = 0; y <= 504; y += 10) p.lineTo(664 + 5 * Math.sin(y / 90.0), y);
        return p;
    }

    private static Shape trilha() {
        return new QuadCurve2D.Double(780, 508, 884, 552, 896, 636);
    }

    /** Centros dos canteiros de flores (as borboletas voam perto deles). */
    public static final int[][] FLORES = {
        {300, 330}, {470, 420}, {880, 360}, {1150, 420}, {1290, 560},
        {560, 760}, {1060, 600}, {720, 900}, {1180, 860}, {300, 860},
        {960, 940}, {1330, 300},
    };

    /** Pontos baixos onde a água da chuva empoça. */
    public static final double[][] POCAS = {
        {330, 502, 26, 9}, {560, 508, 20, 7}, {980, 499, 30, 10}, {1240, 506, 22, 8},
        {664, 330, 10, 18}, {664, 140, 9, 14}, {820, 540, 12, 6}, {880, 640, 11, 6},
        {690, 250, 26, 10}, {760, 280, 16, 7}, {1460, 510, 24, 8}, {120, 1010, 20, 7},
    };

    // ══════════════════════════════════════════════════════════════════════════
    // Ruído (para a grama ter manchas naturais)
    // ══════════════════════════════════════════════════════════════════════════

    private static double hash(int x, int y, int s) {
        int h = x * 374761393 + y * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0x7fffffff) / (double) 0x7fffffff;
    }

    private static double ruido(double x, double y, int s) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(xi, yi, s), b = hash(xi + 1, yi, s);
        double c = hash(xi, yi + 1, s), d = hash(xi + 1, yi + 1, s);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
    }

    static double fbm(double x, double y, int s) {
        double v = 0, amp = 0.5, f = 1;
        for (int o = 0; o < 4; o++) { v += ruido(x * f, y * f, s + o * 17) * amp; f *= 2; amp *= 0.5; }
        return v / 0.9375;
    }

    public static Color mix(Color a, Color b, double f) {
        f = Math.max(0, Math.min(1, f));
        return new Color(
            (int) (a.getRed() + (b.getRed() - a.getRed()) * f),
            (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * f),
            (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * f));
    }

    static Color alfa(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 1. CHÃO FIXO
    // ══════════════════════════════════════════════════════════════════════════

    private static final Color GRAMA_ESC  = new Color(54, 116, 46);
    private static final Color GRAMA_MED  = new Color(84, 152, 58);
    private static final Color GRAMA_CLA  = new Color(118, 176, 70);
    private static final Color GRAMA_SECA = new Color(146, 160, 72);
    private static final Color TERRA      = new Color(170, 134, 86);
    private static final Color TERRA_ESC  = new Color(128, 96, 58);
    private static final Color TERRA_CLA  = new Color(194, 162, 112);
    private static final Color AREIA      = new Color(204, 182, 132);
    private static final Color AREIA_MOL  = new Color(150, 126, 84);
    private static final Color AGUA_FUN   = new Color(26, 88, 160);
    private static final Color AGUA_RASA  = new Color(84, 176, 214);
    private static final Color MADEIRA    = new Color(132, 90, 48);
    private static final Color MADEIRA_C  = new Color(168, 122, 70);
    private static final Color MADEIRA_E  = new Color(86, 56, 28);

    /** Desenha todo o chão fixo do mapa (as árvores ficam de fora, pois se mexem). */
    public static void desenharChao(Graphics2D g, int escala) { desenharChao(g, escala, true); }

    /** @param vinheta escurecer as bordas (desligado no mundo, onde a fazenda encosta na estrada). */
    public static void desenharChao(Graphics2D g, int escala, boolean vinheta) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        float[][] campo = desenharGrama(g, escala);
        desenharFolhasDeGrama(g, campo);
        desenharTerraPisada(g);
        desenharAgua(g, rio(), 11);
        desenharAgua(g, lago(), 23);
        desenharPlantasDaAgua(g);
        desenharCaminho(g, caminhoHorizontal(), 48, true);
        desenharCaminho(g, caminhoVertical(), 46, true);
        desenharCaminho(g, trilha(), 16, false);
        desenharBebedouro(g, 900, 680, 60, 44);
        desenharBebedouro(g, 200, 920, 50, 38);
        desenharPonte(g);
        desenharCocho(g, 780, 760, 120, 70);
        desenharCocho(g, 400, 900, 100, 60);
        desenharCurral(g, 560, 120, 260, 200);
        desenharMuro(g, 420, 60, 260, 48);
        desenharCercas(g);
        desenharPedras(g);
        desenharArbustos(g);
        desenharFlores(g);
        desenharLimiteArea(g);
        if (vinheta) desenharVinheta(g);
    }

    /** Gramado com manchas suaves (claras, escuras e mais secas). Devolve o campo de cor. */
    static float[][] desenharGrama(Graphics2D g, int escala) {
        int lw = W / 8 + 2, lh = H / 8 + 2;
        BufferedImage baixa = new BufferedImage(lw, lh, BufferedImage.TYPE_INT_RGB);
        float[][] campo = new float[lh][lw];
        for (int y = 0; y < lh; y++) {
            for (int x = 0; x < lw; x++) {
                double n = fbm(x / 22.0, y / 22.0, 3);
                double seco = fbm(x / 40.0 + 9, y / 40.0 + 4, 8);
                Color c = n < 0.5 ? mix(GRAMA_ESC, GRAMA_MED, n / 0.5) : mix(GRAMA_MED, GRAMA_CLA, (n - 0.5) / 0.5);
                if (seco > 0.62) c = mix(c, GRAMA_SECA, (seco - 0.62) * 1.6);
                double fino = ruido(x / 2.5, y / 2.5, 21) - 0.5;
                c = mix(c, fino > 0 ? GRAMA_CLA : GRAMA_ESC, Math.abs(fino) * 0.25);
                baixa.setRGB(x, y, c.getRGB());
                campo[y][x] = (float) n;
            }
        }
        Graphics2D gg = (Graphics2D) g.create();
        gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        gg.drawImage(baixa, -8, -8, lw * 8, lh * 8, null);
        gg.dispose();
        return campo;
    }

    private static double campoEm(float[][] c, double x, double y) {
        int cx = (int) Math.max(0, Math.min(c[0].length - 1, (x + 8) / 8));
        int cy = (int) Math.max(0, Math.min(c.length - 1, (y + 8) / 8));
        return c[cy][cx];
    }

    /** Milhares de folhinhas de grama, mais claras em cima (luz vem de cima). */
    private static void desenharFolhasDeGrama(Graphics2D g, float[][] campo) {
        Random r = new Random(101);
        g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int total = W * H / 70;
        for (int i = 0; i < total; i++) {
            double x = r.nextDouble() * W, y = r.nextDouble() * H;
            double n = campoEm(campo, x, y);
            Color base = mix(GRAMA_ESC, GRAMA_CLA, n);
            boolean clara = r.nextDouble() < 0.45;
            Color c = clara ? mix(base, new Color(170, 214, 110), 0.35) : mix(base, new Color(30, 80, 30), 0.35);
            g.setColor(alfa(c, 150 + r.nextInt(90)));
            double alt = 3 + r.nextDouble() * 4, inc = (r.nextDouble() - 0.5) * 2.4;
            g.draw(new Line2D.Double(x, y, x + inc, y - alt));
            if (r.nextInt(3) == 0) g.draw(new Line2D.Double(x + 1.5, y, x + 1.5 + inc * 1.4, y - alt * 0.8));
        }
        // Trevinhos
        for (int i = 0; i < 260; i++) {
            double x = r.nextDouble() * W, y = r.nextDouble() * H;
            g.setColor(new Color(64, 140, 56, 170));
            for (int k = 0; k < 3; k++) {
                double a = k * 2.1 + r.nextDouble();
                g.fill(new Ellipse2D.Double(x + Math.cos(a) * 1.8 - 1.6, y + Math.sin(a) * 1.8 - 1.6, 3.2, 3.2));
            }
        }
    }

    /** Terra mais gasta perto dos cochos, bebedouros e porteiras (onde o gado pisa muito). */
    private static void desenharTerraPisada(Graphics2D g) {
        double[][] pontos = {{900, 680, 95}, {200, 920, 80}, {840, 795, 110}, {450, 930, 95}, {664, 504, 70}, {690, 330, 120}};
        for (double[] p : pontos) {
            RadialGradientPaint rg = new RadialGradientPaint(new Point2D.Double(p[0], p[1]), (float) p[2],
                new float[]{0f, 0.55f, 1f},
                new Color[]{alfa(TERRA_ESC, 120), alfa(TERRA, 60), alfa(TERRA, 0)});
            g.setPaint(rg);
            g.fill(new Ellipse2D.Double(p[0] - p[2], p[1] - p[2], p[2] * 2, p[2] * 2));
        }
    }

    /** Água com margem de areia, profundidade (mais escuro no meio) e reflexos. */
    private static void desenharAgua(Graphics2D g, Shape agua, int semente) {
        Random r = new Random(semente);
        // Margem: grama úmida -> areia molhada -> areia
        g.setStroke(new BasicStroke(40, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(60, 110, 50, 90));
        g.draw(agua);
        g.setStroke(new BasicStroke(26, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(AREIA);
        g.draw(agua);
        g.setStroke(new BasicStroke(14, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(AREIA_MOL);
        g.draw(agua);

        // Pedrinhas na margem
        Rectangle2D b = agua.getBounds2D();
        Shape borda = new BasicStroke(22).createStrokedShape(agua);
        for (int i = 0; i < 140; i++) {
            double x = b.getX() - 12 + r.nextDouble() * (b.getWidth() + 24);
            double y = b.getY() - 12 + r.nextDouble() * (b.getHeight() + 24);
            if (!borda.contains(x, y)) continue;
            double s = 2 + r.nextDouble() * 4;
            g.setColor(new Color(110, 104, 94));
            g.fill(new Ellipse2D.Double(x - s / 2, y - s / 2 + 1, s, s * 0.75));
            g.setColor(new Color(176, 170, 158));
            g.fill(new Ellipse2D.Double(x - s / 2, y - s / 2, s, s * 0.7));
        }

        // Água em camadas: funda no centro, rasa e clara nas bordas
        Graphics2D ga = (Graphics2D) g.create();
        ga.clip(agua);
        ga.setColor(AGUA_FUN);
        ga.fill(agua);
        int[] largura = {120, 96, 76, 58, 42, 28, 16};
        for (int l : largura) {
            ga.setStroke(new BasicStroke(l, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            ga.setColor(alfa(AGUA_RASA, 42));
            ga.draw(agua);
        }
        ga.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        ga.setColor(new Color(170, 214, 200, 120));
        ga.draw(agua);
        // Reflexo do céu (faixa diagonal clara)
        ga.setPaint(new GradientPaint((float) b.getX(), (float) b.getY(), new Color(255, 255, 255, 46),
            (float) (b.getX() + b.getWidth() * 0.6), (float) (b.getY() + b.getHeight() * 0.6), new Color(255, 255, 255, 0)));
        ga.fill(b);
        // Ondinhas
        ga.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 70; i++) {
            double x = b.getX() + r.nextDouble() * b.getWidth(), y = b.getY() + r.nextDouble() * b.getHeight();
            double w = 8 + r.nextDouble() * 16;
            ga.setColor(new Color(200, 235, 255, 50 + r.nextInt(60)));
            ga.draw(new Arc2D.Double(x - w / 2, y, w, 5, 20, 140, Arc2D.OPEN));
        }
        ga.dispose();
    }

    /** Vitórias-régias, flores e taboas na beira do lago e do rio. */
    private static void desenharPlantasDaAgua(Graphics2D g) {
        Random r = new Random(44);
        Shape lago = lago();
        // Vitórias-régias
        double[][] folhas = {{280, 680, 13}, {380, 620, 11}, {350, 700, 9}, {245, 640, 8}, {410, 670, 12}, {60, 380, 9}, {80, 700, 10}};
        for (double[] f : folhas) {
            double x = f[0], y = f[1], s = f[2];
            double ang = r.nextDouble() * 360;
            g.setColor(new Color(0, 40, 60, 60));
            g.fill(new Arc2D.Double(x - s + 1.5, y - s * 0.8 + 2, s * 2, s * 1.6, ang + 20, 320, Arc2D.PIE));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(x - s * 0.3, y - s * 0.3), (float) s * 1.3f,
                new float[]{0f, 1f}, new Color[]{new Color(110, 180, 80), new Color(46, 116, 50)}));
            g.fill(new Arc2D.Double(x - s, y - s * 0.8, s * 2, s * 1.6, ang + 20, 320, Arc2D.PIE));
            g.setColor(new Color(30, 90, 40, 140));
            g.setStroke(new BasicStroke(0.7f));
            for (int k = 0; k < 5; k++) {
                double a = Math.toRadians(ang + 50 + k * 55);
                g.draw(new Line2D.Double(x, y, x + Math.cos(a) * s * 0.85, y - Math.sin(a) * s * 0.7));
            }
            if (r.nextBoolean()) {
                for (int k = 0; k < 6; k++) {
                    double a = k * Math.PI / 3;
                    g.setColor(new Color(244, 150, 190));
                    g.fill(new Ellipse2D.Double(x + Math.cos(a) * 3 - 2.5, y + Math.sin(a) * 3 - 2.5, 5, 5));
                }
                g.setColor(new Color(255, 225, 90));
                g.fill(new Ellipse2D.Double(x - 2, y - 2, 4, 4));
            }
        }
        // Taboas (capim alto da beira)
        Shape borda = new BasicStroke(30).createStrokedShape(lago);
        Rectangle2D b = lago.getBounds2D();
        int feitas = 0;
        for (int i = 0; i < 4000 && feitas < 14; i++) {
            double x = b.getX() - 15 + r.nextDouble() * (b.getWidth() + 30);
            double y = b.getY() - 15 + r.nextDouble() * (b.getHeight() + 30);
            if (!borda.contains(x, y) || y > 690) continue;
            feitas++;
            desenharTaboas(g, x, y, r);
        }
        for (int i = 0; i < 6; i++) desenharTaboas(g, margemRio(300 + i * 90) + 6, 300 + i * 90 + r.nextInt(20), r);
    }

    private static void desenharTaboas(Graphics2D g, double x, double y, Random r) {
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(new Ellipse2D.Double(x - 7, y - 2, 14, 5));
        int n = 4 + r.nextInt(4);
        for (int k = 0; k < n; k++) {
            double dx = (r.nextDouble() - 0.5) * 9, alt = 12 + r.nextDouble() * 12;
            double topo = x + dx + (r.nextDouble() - 0.5) * 5;
            g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(60 + r.nextInt(30), 120 + r.nextInt(30), 50));
            g.draw(new QuadCurve2D.Double(x + dx, y, x + dx, y - alt * 0.6, topo, y - alt));
            if (r.nextInt(3) == 0) {
                g.setColor(new Color(110, 70, 36));
                g.fill(new RoundRectangle2D.Double(topo - 1.8, y - alt - 6, 3.6, 7, 3, 3));
            }
        }
    }

    private static void desenharBebedouro(Graphics2D g, int cx, int cy, int rw, int rh) {
        // Lama em volta
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy + 4), rw + 26f,
            new float[]{0.6f, 1f}, new Color[]{new Color(96, 74, 46, 150), new Color(96, 74, 46, 0)}));
        g.fill(new Ellipse2D.Double(cx - rw - 26, cy - rh - 22, (rw + 26) * 2, (rh + 26) * 2));
        // Sombra
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(cx - rw - 4, cy - rh + 4, (rw + 6) * 2, (rh + 4) * 2));
        // Borda de pedra/concreto
        g.setPaint(new GradientPaint(cx - rw, cy - rh, new Color(196, 192, 180), cx + rw, cy + rh, new Color(110, 106, 98)));
        g.fill(new Ellipse2D.Double(cx - rw - 6, cy - rh - 6, (rw + 6) * 2, (rh + 6) * 2));
        // Água
        Shape agua = new Ellipse2D.Double(cx - rw, cy - rh, rw * 2, rh * 2);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), rw,
            new float[]{0f, 1f}, new Color[]{new Color(40, 120, 180), new Color(90, 180, 210)}));
        g.fill(agua);
        g.setColor(new Color(255, 255, 255, 70));
        g.fill(new Ellipse2D.Double(cx - rw * 0.6, cy - rh * 0.7, rw * 0.7, rh * 0.35));
        g.setColor(new Color(60, 58, 52, 160));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(agua);
    }

    /** Caminho de terra com borda suave, marcas de roda e pedrinhas. */
    private static void desenharCaminho(Graphics2D g, Shape eixo, float largura, boolean comRodas) {
        g.setStroke(new BasicStroke(largura + 14, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(120, 120, 64, 90));
        g.draw(eixo);
        g.setStroke(new BasicStroke(largura + 4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(TERRA_ESC);
        g.draw(eixo);
        g.setStroke(new BasicStroke(largura, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(TERRA);
        g.draw(eixo);
        g.setStroke(new BasicStroke(largura * 0.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(alfa(TERRA_CLA, 150));
        g.draw(eixo);

        Shape area = new BasicStroke(largura).createStrokedShape(eixo);
        Rectangle2D b = area.getBounds2D();
        if (comRodas) {
            // Marcas de roda (dois sulcos paralelos)
            for (int lado = -1; lado <= 1; lado += 2) {
                float off = lado * largura * 0.22f;
                Graphics2D gr = (Graphics2D) g.create();
                boolean horizontal = b.getWidth() > b.getHeight();
                gr.translate(horizontal ? 0 : off, horizontal ? off : 0);
                gr.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                gr.setColor(new Color(132, 100, 62, 120));
                gr.draw(eixo);
                gr.setStroke(new BasicStroke(1.2f));
                gr.setColor(new Color(110, 82, 50, 120));
                gr.draw(eixo);
                gr.dispose();
            }
        }
        Random r = new Random((long) (b.getX() * 31 + b.getY()));
        int n = (int) (b.getWidth() * b.getHeight() / 260);
        for (int i = 0; i < n; i++) {
            double x = b.getX() + r.nextDouble() * b.getWidth(), y = b.getY() + r.nextDouble() * b.getHeight();
            if (!area.contains(x, y)) continue;
            double s = 1.2 + r.nextDouble() * 2.6;
            g.setColor(r.nextBoolean() ? new Color(120, 92, 60, 170) : new Color(214, 190, 150, 170));
            g.fill(new Ellipse2D.Double(x, y, s, s * 0.8));
        }
        // Tufos de grama invadindo a borda
        Shape borda = new BasicStroke(largura + 6).createStrokedShape(area);
        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < n * 2; i++) {
            double x = b.getX() - 6 + r.nextDouble() * (b.getWidth() + 12), y = b.getY() - 6 + r.nextDouble() * (b.getHeight() + 12);
            if (!borda.contains(x, y)) continue;
            g.setColor(new Color(70 + r.nextInt(40), 140 + r.nextInt(30), 56, 210));
            for (int k = 0; k < 3; k++) {
                double dx = (r.nextDouble() - 0.5) * 4;
                g.draw(new Line2D.Double(x + dx, y, x + dx * 2, y - 3 - r.nextDouble() * 4));
            }
        }
    }

    /** Ponte de madeira onde o caminho atravessa o rio. */
    private static void desenharPonte(Graphics2D g) {
        double x0 = -10, x1 = margemRio(504) + 26, y0 = 476, y1 = 534;
        g.setColor(new Color(0, 30, 60, 90));
        g.fill(new Rectangle2D.Double(x0, y1, x1 - x0, 9));
        Random r = new Random(9);
        for (double x = x0; x < x1; x += 11) {
            Color c = mix(MADEIRA, MADEIRA_C, r.nextDouble());
            g.setColor(c);
            double jit = r.nextDouble() * 3;
            g.fill(new RoundRectangle2D.Double(x, y0 + jit - 1.5, 10, (y1 - y0) + 3 - jit, 3, 3));
            g.setColor(new Color(255, 230, 190, 50));
            g.fill(new Rectangle2D.Double(x + 1, y0 + jit, 2.5, y1 - y0 - jit));
            g.setColor(new Color(60, 36, 16, 150));
            g.fill(new Ellipse2D.Double(x + 3.5, y0 + 4, 2.4, 2.4));
            g.fill(new Ellipse2D.Double(x + 3.5, y1 - 7, 2.4, 2.4));
        }
        // Corrimãos
        for (double y : new double[]{y0 - 3, y1 - 2}) {
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new Rectangle2D.Double(x0, y + 5, x1 - x0, 4));
            g.setPaint(new GradientPaint(0, (float) y, MADEIRA_C, 0, (float) y + 6, MADEIRA_E));
            g.fill(new RoundRectangle2D.Double(x0, y, x1 - x0, 6, 3, 3));
            for (double x = x0 + 8; x < x1; x += 34) {
                g.setColor(MADEIRA_E);
                g.fill(new RoundRectangle2D.Double(x - 3, y - 3, 7, 11, 3, 3));
                g.setColor(MADEIRA_C);
                g.fill(new Ellipse2D.Double(x - 2.5, y - 3, 6, 4));
            }
        }
    }

    /** Cocho de madeira com feno. */
    private static void desenharCocho(Graphics2D g, int x, int y, int w, int h) {
        Random r = new Random(x * 7L + y);
        // Feno espalhado no chão
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 160; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble());
            double px = x + w / 2.0 + Math.cos(a) * (w / 2.0 + 18) * d, py = y + h / 2.0 + Math.sin(a) * (h / 2.0 + 16) * d;
            double ang = r.nextDouble() * Math.PI;
            g.setColor(new Color(214, 180, 80, 150));
            g.draw(new Line2D.Double(px, py, px + Math.cos(ang) * 4, py + Math.sin(ang) * 4));
        }
        // Sombra
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new RoundRectangle2D.Double(x - 4, y + 2, w + 14, h + 10, 10, 10));
        // Caixa de madeira
        g.setPaint(new GradientPaint(x, y, MADEIRA_C, x, y + h, MADEIRA_E));
        g.fill(new RoundRectangle2D.Double(x - 7, y - 7, w + 14, h + 14, 8, 8));
        g.setColor(new Color(60, 38, 18, 140));
        for (int i = 1; i < 3; i++) g.fill(new Rectangle2D.Double(x - 7, y - 7 + i * (h + 14) / 3.0, w + 14, 1.2));
        // Feno dentro
        g.setColor(new Color(196, 158, 58));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 6, 6));
        for (int i = 0; i < w * h / 9; i++) {
            double px = x + 2 + r.nextDouble() * (w - 4), py = y + 2 + r.nextDouble() * (h - 4);
            double ang = r.nextDouble() * Math.PI, len = 3 + r.nextDouble() * 5;
            g.setColor(r.nextBoolean() ? new Color(236, 206, 104, 200) : new Color(160, 124, 40, 200));
            g.draw(new Line2D.Double(px, py, px + Math.cos(ang) * len, py + Math.sin(ang) * len));
        }
        g.setPaint(new GradientPaint(x, y, new Color(0, 0, 0, 70), x, y + 12, new Color(0, 0, 0, 0)));
        g.fill(new Rectangle2D.Double(x, y, w, 12));
    }

    /** Curral com celeiro de telhado vermelho, chão de terra e fardos de feno. */
    private static void desenharCurral(Graphics2D g, int x, int y, int w, int h) {
        Random r = new Random(77);
        // Chão de terra batida
        g.setColor(alfa(TERRA_ESC, 140));
        g.fill(new RoundRectangle2D.Double(x - 8, y - 4, w + 16, h + 14, 20, 20));
        g.setColor(TERRA);
        g.fill(new RoundRectangle2D.Double(x - 4, y, w + 8, h + 6, 16, 16));
        for (int i = 0; i < 120; i++) {
            double px = x + r.nextDouble() * w, py = y + 80 + r.nextDouble() * (h - 80);
            g.setColor(new Color(120, 90, 56, 120));
            g.fill(new Ellipse2D.Double(px, py, 3, 4));
            g.fill(new Ellipse2D.Double(px + 3.5, py, 3, 4));
        }
        // Celeiro: sombra, paredes e telhado de duas águas
        int telhadoY = y - 4, telhadoH = 86;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new Rectangle2D.Double(x + 6, telhadoY + telhadoH, w - 4, 16));
        g.setColor(new Color(150, 46, 36));
        g.fill(new Rectangle2D.Double(x + 4, telhadoY + telhadoH - 16, w - 8, 18));
        g.setColor(new Color(240, 230, 210));
        g.fill(new Rectangle2D.Double(x + w / 2.0 - 20, telhadoY + telhadoH - 14, 40, 16));
        g.setColor(new Color(110, 34, 26));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Line2D.Double(x + w / 2.0 - 20, telhadoY + telhadoH - 14, x + w / 2.0 + 20, telhadoY + telhadoH + 2));
        g.draw(new Line2D.Double(x + w / 2.0 + 20, telhadoY + telhadoH - 14, x + w / 2.0 - 20, telhadoY + telhadoH + 2));
        double meio = telhadoY + telhadoH * 0.42;
        g.setPaint(new GradientPaint(0, telhadoY, new Color(206, 84, 62), 0, (float) meio, new Color(176, 62, 46)));
        g.fill(new Rectangle2D.Double(x - 6, telhadoY, w + 12, meio - telhadoY));
        g.setPaint(new GradientPaint(0, (float) meio, new Color(130, 42, 32), 0, telhadoY + telhadoH - 14, new Color(104, 32, 24)));
        g.fill(new Rectangle2D.Double(x - 6, meio, w + 12, telhadoY + telhadoH - 14 - meio));
        g.setStroke(new BasicStroke(1f));
        for (double ty = telhadoY + 7; ty < telhadoY + telhadoH - 14; ty += 7) {
            g.setColor(new Color(80, 20, 14, 90));
            g.draw(new Line2D.Double(x - 6, ty, x + w + 6, ty));
            double off = ((int) (ty / 7) % 2) * 6;
            for (double tx = x - 6 + off; tx < x + w + 6; tx += 12) g.draw(new Line2D.Double(tx, ty - 7, tx, ty));
        }
        g.setColor(new Color(90, 26, 20));
        g.fill(new Rectangle2D.Double(x - 6, meio - 2.5, w + 12, 5));
        g.setColor(new Color(230, 130, 110, 120));
        g.fill(new Rectangle2D.Double(x - 6, meio - 2.5, w + 12, 1.5));
        // Cata-vento no alto do telhado
        g.setColor(new Color(60, 60, 64));
        g.fill(new Ellipse2D.Double(x + w / 2.0 - 4, meio - 4, 8, 8));
        // Fardos de feno redondos
        double[][] fardos = {{x + 26, y + 110}, {x + 50, y + 118}, {x + 34, y + 138}};
        for (double[] f : fardos) desenharFardo(g, f[0], f[1], 13);
        // Caixa d'água
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(x + w - 52, y + 112, 36, 22));
        g.setPaint(new GradientPaint(x + w - 54, y + 100, new Color(110, 160, 200), x + w - 20, y + 130, new Color(50, 90, 130)));
        g.fill(new Ellipse2D.Double(x + w - 56, y + 100, 34, 30));
        g.setColor(new Color(200, 230, 255, 120));
        g.fill(new Ellipse2D.Double(x + w - 50, y + 104, 14, 8));
        // Cerca do curral (abertura no lado de baixo)
        cerca(g, x - 4, y + h + 4, x + w / 2.0 - 30, y + h + 4);
        cerca(g, x + w / 2.0 + 30, y + h + 4, x + w + 4, y + h + 4);
        cerca(g, x - 4, y + 82, x - 4, y + h + 4);
        cerca(g, x + w + 4, y + 82, x + w + 4, y + h + 4);
    }

    static void desenharFardo(Graphics2D g, double cx, double cy, double r) {
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(cx - r + 3, cy - r + 4, r * 2, r * 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.3, cy - r * 0.3), (float) (r * 1.3),
            new float[]{0f, 1f}, new Color[]{new Color(236, 204, 110), new Color(176, 136, 50)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(new Color(140, 104, 36, 160));
        g.setStroke(new BasicStroke(0.9f));
        for (double k = 3; k < r; k += 3) g.draw(new Ellipse2D.Double(cx - k, cy - k, k * 2, k * 2));
    }

    /** Muro de pedras com portão em arco. */
    private static void desenharMuro(Graphics2D g, int px, int py, int pw, int ph) {
        Random r = new Random(31);
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new RoundRectangle2D.Double(px + 4, py + 8, pw, ph, 10, 10));
        g.setColor(new Color(74, 70, 64));
        g.fill(new RoundRectangle2D.Double(px, py, pw, ph, 10, 10));
        for (double y = py + 2; y < py + ph - 4; y += 11) {
            double x = px + 2 - r.nextDouble() * 8;
            while (x < px + pw - 4) {
                double w = 14 + r.nextDouble() * 14;
                double ww = Math.min(w, px + pw - 2 - x);
                if (ww > 4) {
                    Color c = mix(new Color(150, 144, 132), new Color(186, 180, 166), r.nextDouble());
                    g.setPaint(new GradientPaint(0, (float) y, c, 0, (float) y + 10, mix(c, new Color(60, 56, 50), 0.5)));
                    g.fill(new RoundRectangle2D.Double(Math.max(px + 2, x), y, ww - 1.5, 10, 6, 6));
                    if (r.nextInt(5) == 0) {
                        g.setColor(new Color(80, 130, 60, 150));
                        g.fill(new Ellipse2D.Double(x + 2, y + 6, 6, 4));
                    }
                }
                x += w;
            }
        }
        // Portão em arco com porta de madeira
        double ax = px + pw / 2.0 - 26, aw = 52;
        g.setColor(new Color(40, 36, 32));
        g.fill(new RoundRectangle2D.Double(ax - 4, py - 16, aw + 8, ph + 18, aw, 40));
        g.setPaint(new GradientPaint(0, py - 12, MADEIRA_C, 0, py + ph, MADEIRA_E));
        g.fill(new RoundRectangle2D.Double(ax, py - 12, aw, ph + 12, aw - 4, 36));
        g.setColor(new Color(60, 38, 18));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Line2D.Double(ax + aw / 2, py - 12, ax + aw / 2, py + ph));
        for (double k = ax + 8; k < ax + aw; k += 9) g.draw(new Line2D.Double(k, py - 4, k, py + ph));
        g.setColor(new Color(60, 60, 66));
        g.fill(new Rectangle2D.Double(ax + 4, py + 6, aw - 8, 4));
        g.fill(new Rectangle2D.Double(ax + 4, py + ph - 12, aw - 8, 4));
        g.setColor(new Color(220, 190, 80));
        g.fill(new Ellipse2D.Double(ax + aw / 2 - 6, py + ph / 2.0, 4, 4));
        g.fill(new Ellipse2D.Double(ax + aw / 2 + 2, py + ph / 2.0, 4, 4));
    }

    /** Cerca: dois trilhos de madeira com mourões, sem entrar na água. */
    private static void desenharCercas(Graphics2D g) {
        Area seco = new Area(new Rectangle2D.Double(-50, -50, W + 100, H + 100));
        Shape lago = new BasicStroke(30).createStrokedShape(lago());
        Area molhado = new Area(lago());
        molhado.add(new Area(lago));
        molhado.add(new Area(rio()));
        molhado.add(new Area(new Rectangle2D.Double(548, 96, 284, 236)));   // curral tem cerca própria
        seco.subtract(molhado);
        Graphics2D gc = (Graphics2D) g.create();
        gc.clip(seco);
        // Linhas da cerca, com abertura (porteira) onde passam os caminhos
        cerca(gc, 0, 240, W, 240);
        cerca(gc, 0, 1000, 580, 1000);
        cerca(gc, 660, 1000, W, 1000);
        cerca(gc, 200, 240, 200, 476);
        cerca(gc, 200, 534, 200, 1000);
        cerca(gc, 1400, 240, 1400, 476);
        cerca(gc, 1400, 534, 1400, 1000);
        gc.dispose();
        porteira(g, 580, 1000, 660, 1000);
        porteira(g, 200, 476, 200, 534);
        porteira(g, 1400, 476, 1400, 534);
    }

    private static void cerca(Graphics2D g, double x1, double y1, double x2, double y2) {
        double len = Math.hypot(x2 - x1, y2 - y1);
        if (len < 1) return;
        double ux = (x2 - x1) / len, uy = (y2 - y1) / len;
        boolean horizontal = Math.abs(ux) > Math.abs(uy);
        // Sombra dos trilhos
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0, 0, 0, 60));
        for (double t : new double[]{-9, -2}) {
            double ox = horizontal ? 0 : t + 12, oy = horizontal ? t + 12 : 4;
            g.draw(new Line2D.Double(x1 + ox, y1 + oy, x2 + ox, y2 + oy));
        }
        // Trilhos
        for (double t : new double[]{-10, -3}) {
            double ox = horizontal ? 0 : t + 4, oy = horizontal ? t : 0;
            g.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(MADEIRA);
            g.draw(new Line2D.Double(x1 + ox, y1 + oy, x2 + ox, y2 + oy));
            g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(MADEIRA_C);
            g.draw(new Line2D.Double(x1 + ox, y1 + oy - 1, x2 + ox, y2 + oy - 1));
        }
        // Mourões
        for (double d = 0; d <= len + 0.1; d += 40) {
            double px = x1 + ux * d, py = y1 + uy * d;
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new Ellipse2D.Double(px - 3, py - 1, 12, 6));
            g.setPaint(new GradientPaint((float) px - 3, 0, MADEIRA_C, (float) px + 4, 0, MADEIRA_E));
            g.fill(new RoundRectangle2D.Double(px - 3.5, py - 18, 7, 19, 3, 3));
            g.setColor(new Color(196, 160, 110));
            g.fill(new Ellipse2D.Double(px - 3.5, py - 20, 7, 4.5));
        }
    }

    private static void porteira(Graphics2D g, double x1, double y1, double x2, double y2) {
        boolean horizontal = Math.abs(x2 - x1) > Math.abs(y2 - y1);
        for (double[] p : new double[][]{{x1, y1}, {x2, y2}}) {
            g.setColor(new Color(0, 0, 0, 80));
            g.fill(new Ellipse2D.Double(p[0] - 5, p[1] - 1, 15, 7));
            g.setPaint(new GradientPaint((float) p[0] - 5, 0, MADEIRA_C, (float) p[0] + 5, 0, MADEIRA_E));
            g.fill(new RoundRectangle2D.Double(p[0] - 5, p[1] - 24, 10, 25, 4, 4));
            g.setColor(new Color(204, 170, 120));
            g.fill(new Ellipse2D.Double(p[0] - 5, p[1] - 27, 10, 6));
        }
        // Porteira aberta (folha encostada na cerca)
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(MADEIRA_C);
        if (horizontal) {
            for (int k = 0; k < 3; k++) g.draw(new Line2D.Double(x1 - 2, y1 - 6 - k * 5, x1 - 30, y1 - 30 - k * 3));
        } else {
            for (int k = 0; k < 3; k++) g.draw(new Line2D.Double(x1 + 2 + k * 4, y1 - 4, x1 + 24 + k * 3, y1 - 28));
        }
    }

    private static void desenharPedras(Graphics2D g) {
        int[][] pedras = {
            {260, 780, 16}, {300, 800, 11}, {520, 600, 10},
            {850, 730, 14}, {930, 740, 11}, {960, 770, 9},
            {1180, 560, 15}, {1220, 590, 10}, {1160, 600, 8},
            {520, 990, 15}, {570, 1015, 11}, {490, 1020, 9}, {1330, 920, 13}, {1010, 300, 10},
        };
        Random r = new Random(55);
        for (int[] p : pedras) {
            double x = p[0], y = p[1], s = p[2];
            Path2D pedra = new Path2D.Double();
            int lados = 7;
            for (int i = 0; i <= lados; i++) {
                double a = i * Math.PI * 2 / lados, rr = s * (0.75 + r.nextDouble() * 0.3);
                double px = x + Math.cos(a) * rr, py = y + Math.sin(a) * rr * 0.72;
                if (i == 0) pedra.moveTo(px, py); else pedra.lineTo(px, py);
            }
            pedra.closePath();
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(AffineTransform.getTranslateInstance(3, 4).createTransformedShape(pedra));
            g.setPaint(new GradientPaint((float) (x - s), (float) (y - s), new Color(196, 192, 182),
                (float) (x + s), (float) (y + s), new Color(92, 88, 82)));
            g.fill(pedra);
            g.setColor(new Color(255, 255, 255, 60));
            g.fill(new Ellipse2D.Double(x - s * 0.55, y - s * 0.5, s * 0.6, s * 0.3));
            if (r.nextBoolean()) {
                g.setColor(new Color(90, 140, 60, 170));
                g.fill(new Ellipse2D.Double(x + s * 0.1, y + s * 0.05, s * 0.5, s * 0.3));
            }
        }
    }

    private static void desenharArbustos(Graphics2D g) {
        int[][] arbustos = {
            {280, 560}, {740, 200}, {920, 300}, {1100, 470}, {380, 820},
            {820, 880}, {1300, 700}, {600, 980}, {1050, 920}, {450, 380},
            {1250, 400}, {700, 840}, {150, 420}, {1350, 350}, {990, 1150}, {300, 1160},
        };
        Random r = new Random(77);
        for (int[] p : arbustos) {
            double s = 12 + r.nextInt(9);
            boolean flor = r.nextInt(3) == 0;
            double[][] bolas = new double[6][];
            for (int i = 0; i < 6; i++) {
                double a = i * 1.1 + r.nextDouble(), d = i == 0 ? 0 : s * 0.55;
                bolas[i] = new double[]{p[0] + Math.cos(a) * d, p[1] + Math.sin(a) * d * 0.7, s * (0.55 + r.nextDouble() * 0.25)};
            }
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new Ellipse2D.Double(p[0] - s * 1.1 + 4, p[1] - s * 0.3 + 5, s * 2.3, s * 1.3));
            for (double[] b : bolas) {
                g.setColor(new Color(26, 70, 30));
                g.fill(new Ellipse2D.Double(b[0] - b[2] - 1, b[1] - b[2] - 1, b[2] * 2 + 2, b[2] * 2 + 2));
            }
            for (double[] b : bolas) {
                g.setPaint(new RadialGradientPaint(new Point2D.Double(b[0] - b[2] * 0.4, b[1] - b[2] * 0.5), (float) (b[2] * 1.4),
                    new float[]{0f, 0.6f, 1f},
                    new Color[]{new Color(132, 196, 86), new Color(58, 128, 52), new Color(36, 90, 40)}));
                g.fill(new Ellipse2D.Double(b[0] - b[2], b[1] - b[2], b[2] * 2, b[2] * 2));
            }
            if (flor) {
                Color c = r.nextBoolean() ? new Color(250, 120, 150) : new Color(255, 236, 120);
                for (int i = 0; i < 7; i++) {
                    double fx = p[0] + (r.nextDouble() - 0.5) * s * 1.6, fy = p[1] + (r.nextDouble() - 0.6) * s * 1.1;
                    g.setColor(c);
                    g.fill(new Ellipse2D.Double(fx - 2, fy - 2, 4, 4));
                    g.setColor(new Color(255, 255, 255, 150));
                    g.fill(new Ellipse2D.Double(fx - 1, fy - 1.5, 1.6, 1.6));
                }
            }
        }
    }

    private static void desenharFlores(Graphics2D g) {
        Color[] cores = {
            new Color(244, 90, 130), new Color(255, 214, 70), new Color(186, 120, 230),
            new Color(255, 140, 70), new Color(250, 250, 250), new Color(110, 170, 255),
        };
        Random r = new Random(88);
        for (int[] c : FLORES) {
            Color cor = cores[r.nextInt(cores.length)];
            Color cor2 = cores[r.nextInt(cores.length)];
            int n = 10 + r.nextInt(10);
            for (int i = 0; i < n; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * 34;
                double fx = c[0] + Math.cos(a) * d, fy = c[1] + Math.sin(a) * d * 0.7;
                Color pc = r.nextInt(4) == 0 ? cor2 : cor;
                g.setColor(new Color(40, 110, 40));
                g.setStroke(new BasicStroke(1f));
                g.draw(new Line2D.Double(fx, fy, fx, fy + 4));
                double s = 1.6 + r.nextDouble() * 0.9;
                g.setColor(new Color(0, 0, 0, 40));
                g.fill(new Ellipse2D.Double(fx - s * 1.8 + 1, fy - s * 1.8 + 2, s * 3.6, s * 3.6));
                for (int k = 0; k < 5; k++) {
                    double pa = k * Math.PI * 2 / 5 + a;
                    g.setColor(pc);
                    g.fill(new Ellipse2D.Double(fx + Math.cos(pa) * s - s * 0.8, fy + Math.sin(pa) * s - s * 0.8, s * 1.6, s * 1.6));
                }
                g.setColor(new Color(255, 210, 60));
                g.fill(new Ellipse2D.Double(fx - s * 0.6, fy - s * 0.6, s * 1.2, s * 1.2));
            }
        }
        // Florzinhas soltas
        for (int i = 0; i < 160; i++) {
            double fx = 220 + r.nextDouble() * 1160, fy = 260 + r.nextDouble() * 720;
            g.setColor(alfa(cores[r.nextInt(cores.length)], 200));
            g.fill(new Ellipse2D.Double(fx, fy, 2.6, 2.6));
        }
    }

    private static void desenharLimiteArea(Graphics2D g) {
        int m = 200;
        RoundRectangle2D rr = new RoundRectangle2D.Double(m, m, W - m * 2, H - m * 2, 28, 28);
        g.setStroke(new BasicStroke(8f));
        g.setColor(new Color(120, 230, 150, 26));
        g.draw(rr);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{14, 8}, 0));
        g.setColor(new Color(180, 255, 200, 110));
        g.draw(rr);
    }

    private static void desenharVinheta(Graphics2D g) {
        int b = 90;
        Color c0 = new Color(0, 0, 0, 90), c1 = new Color(0, 0, 0, 0);
        g.setPaint(new GradientPaint(0, 0, c0, 0, b, c1));          g.fillRect(0, 0, W, b);
        g.setPaint(new GradientPaint(0, H, c0, 0, H - b, c1));      g.fillRect(0, H - b, W, b);
        g.setPaint(new GradientPaint(0, 0, c0, b, 0, c1));          g.fillRect(0, 0, b, H);
        g.setPaint(new GradientPaint(W, 0, c0, W - b, 0, c1));      g.fillRect(W - b, 0, b, H);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 2. ÁRVORES VIVAS
    // ══════════════════════════════════════════════════════════════════════════

    public static final class Arvore {
        public final double x, y, tamanho, fase;
        final BufferedImage copa;
        final double raio;
        final int escala;
        /** Transparência atual da copa (fica meio transparente quando um animal passa embaixo). */
        public double opacidade = 1;
        BufferedImage troncoImg;
        double troncoDx, troncoDy;

        Arvore(double x, double y, double tamanho, double fase, BufferedImage copa, double raio, int escala) {
            this.x = x; this.y = y; this.tamanho = tamanho; this.fase = fase;
            this.copa = copa; this.raio = raio; this.escala = escala;
        }

        /** A mesma árvore (mesma copa) em outro lugar — usada para repetir o cenário nos lotes do mundo. */
        public Arvore em(double nx, double ny) {
            return new Arvore(nx, ny, tamanho, fase + nx * 0.001, copa, raio, escala);
        }

        /** Centro da copa no mapa. */
        public double copaX() { return x; }
        public double copaY() { return y - tamanho * 0.95; }
        public double raio()  { return raio; }
    }

    private static final int[][] POS_ARVORES = {
        {40, 40}, {110, 20}, {190, 50}, {20, 140}, {80, 160}, {150, 90},
        {1460, 40}, {1530, 80}, {1550, 160}, {1480, 20}, {1400, 60},
        {40, 1080}, {120, 1100}, {200, 1060}, {80, 1140}, {20, 1020},
        {1480, 1060}, {1540, 1100}, {1420, 1080}, {1560, 1020},
        {340, 140}, {440, 150}, {500, 200}, {380, 300},
        {1100, 140}, {1200, 80}, {1280, 200}, {1150, 300},
        {100, 950}, {150, 230}, {1500, 550}, {1530, 700}, {1490, 850},
        {440, 1060}, {600, 1100}, {740, 1080}, {860, 1060},
        {1000, 1100}, {1120, 1080}, {1250, 1060},
        {900, 420}, {1000, 700}, {1050, 750}, {1240, 640}, {560, 380},
    };

    public static List<Arvore> criarArvores(int escala) {
        return criarArvoresEm(POS_ARVORES, 13, escala);
    }

    /** Árvores nas posições dadas (a semente escolhe tamanhos e cores). */
    public static List<Arvore> criarArvoresEm(int[][] posicoes, long semente, int escala) {
        List<Arvore> lista = new ArrayList<>();
        Random r = new Random(semente);
        for (int[] p : posicoes) {
            double tam = 30 + r.nextInt(22);
            int tipo = r.nextInt(100);
            // A maioria verde; algumas são ipês amarelos ou roxos
            Color[] pal;
            if (tipo < 9)       pal = new Color[]{new Color(255, 236, 110), new Color(232, 186, 40), new Color(160, 110, 20)};
            else if (tipo < 16) pal = new Color[]{new Color(246, 170, 220), new Color(204, 96, 170), new Color(120, 50, 110)};
            else if (tipo < 40) pal = new Color[]{new Color(150, 206, 96), new Color(70, 140, 56), new Color(30, 84, 40)};
            else                pal = new Color[]{new Color(124, 188, 84), new Color(52, 120, 50), new Color(22, 70, 34)};
            double raio = tam * 0.78;
            lista.add(new Arvore(p[0], p[1], tam, r.nextDouble() * 6.28,
                criarCopa(raio, pal, r.nextLong(), escala), raio, escala));
        }
        return lista;
    }

    /** Copa feita de várias "bolas" de folhas, iluminadas de cima à esquerda. */
    private static BufferedImage criarCopa(double raio, Color[] pal, long semente, int escala) {
        Random r = new Random(semente);
        int lado = (int) Math.ceil((raio * 2 + 12) * escala);
        BufferedImage img = new BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(escala, escala);
        double c = raio + 6;
        int n = 8;
        double[][] bolas = new double[n + 1][];
        bolas[0] = new double[]{c, c, raio * 0.62};
        for (int i = 1; i <= n; i++) {
            double a = i * Math.PI * 2 / n + r.nextDouble() * 0.5;
            double d = raio * (0.42 + r.nextDouble() * 0.12);
            bolas[i] = new double[]{c + Math.cos(a) * d, c + Math.sin(a) * d, raio * (0.4 + r.nextDouble() * 0.16)};
        }
        Color contorno = mix(pal[2], Color.BLACK, 0.35);
        for (double[] b : bolas) {
            g.setColor(contorno);
            g.fill(new Ellipse2D.Double(b[0] - b[2] - 1.2, b[1] - b[2] - 1.2, b[2] * 2 + 2.4, b[2] * 2 + 2.4));
        }
        // Bolas de trás (de baixo) primeiro, para dar volume
        java.util.Arrays.sort(bolas, (a, b) -> Double.compare(b[1] - b[0] * 0.3, a[1] - a[0] * 0.3));
        for (double[] b : bolas) {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(b[0] - b[2] * 0.45, b[1] - b[2] * 0.5), (float) (b[2] * 1.5),
                new float[]{0f, 0.55f, 1f}, new Color[]{pal[0], pal[1], pal[2]}));
            g.fill(new Ellipse2D.Double(b[0] - b[2], b[1] - b[2], b[2] * 2, b[2] * 2));
        }
        // Folhinhas: claras em cima, escuras embaixo
        Shape copa = new Ellipse2D.Double(c - raio, c - raio, raio * 2, raio * 2);
        for (int i = 0; i < (int) (raio * 7); i++) {
            double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * raio * 0.95;
            double x = c + Math.cos(a) * d, y = c + Math.sin(a) * d;
            if (!copa.contains(x, y)) continue;
            boolean clara = (y - c) + (x - c) * 0.4 < (r.nextDouble() - 0.4) * raio;
            g.setColor(clara ? alfa(mix(pal[0], Color.WHITE, 0.25), 150) : alfa(pal[2], 120));
            double s = 1.6 + r.nextDouble() * 2;
            g.fill(new Ellipse2D.Double(x - s / 2, y - s / 2, s, s * 0.8));
        }
        g.dispose();
        return img;
    }

    /** Sombra da árvore no chão, apontando para o lado oposto ao sol. */
    public static void desenharSombraArvore(Graphics2D g, Arvore a, double solX, double solY, double forca) {
        if (forca <= 0.02) return;
        double alt = a.tamanho * 0.95;
        double cx = a.x + solX * alt, cy = a.y + solY * alt * 0.6 + 2;
        double rw = a.raio * (1.05 + Math.abs(solX) * 0.35), rh = a.raio * 0.62;
        g.setColor(new Color(10, 30, 10, (int) (95 * forca)));
        g.fill(new Ellipse2D.Double(cx - rw, cy - rh, rw * 2, rh * 2));
        // Sombra do tronco ligando a árvore à sombra da copa
        g.setStroke(new BasicStroke((float) (a.tamanho * 0.16), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(a.x, a.y, cx, cy));
    }

    /** Tronco (fica atrás dos animais). */
    public static void desenharTronco(Graphics2D g, Arvore a) {
        // O tronco não muda: desenha uma vez numa imagem e depois só copia
        if (a.troncoImg == null) {
            double w = Math.max(6, a.tamanho * 0.2), alt = a.tamanho * 0.65;
            int e = a.escala;
            int iw = (int) Math.ceil((w * 2 + 4) * e), ih = (int) Math.ceil((alt + 10) * e);
            BufferedImage img = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_ARGB);
            Graphics2D gi = img.createGraphics();
            gi.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            gi.scale(e, e);
            gi.translate(-(a.x - w - 2), -(a.y - alt - 2));
            desenharTroncoVetor(gi, a);
            gi.dispose();
            a.troncoImg = img;
            a.troncoDx = -(w + 2);
            a.troncoDy = -(alt + 2);
        }
        Graphics2D gc = (Graphics2D) g.create();
        gc.translate(a.x + a.troncoDx, a.y + a.troncoDy);
        gc.scale(1.0 / a.escala, 1.0 / a.escala);
        gc.drawImage(a.troncoImg, 0, 0, null);
        gc.dispose();
    }

    private static void desenharTroncoVetor(Graphics2D g, Arvore a) {
        double w = Math.max(6, a.tamanho * 0.2), alt = a.tamanho * 0.65;
        g.setColor(new Color(0, 0, 0, 50));
        g.fill(new Ellipse2D.Double(a.x - w * 0.9, a.y - 3, w * 1.8, 7));
        Path2D t = new Path2D.Double();
        t.moveTo(a.x - w * 0.75, a.y + 1);
        t.quadTo(a.x - w * 0.4, a.y - alt * 0.4, a.x - w * 0.35, a.y - alt);
        t.lineTo(a.x + w * 0.35, a.y - alt);
        t.quadTo(a.x + w * 0.4, a.y - alt * 0.4, a.x + w * 0.75, a.y + 1);
        t.closePath();
        g.setPaint(new GradientPaint((float) (a.x - w), 0, new Color(150, 106, 62), (float) (a.x + w), 0, new Color(70, 44, 22)));
        g.fill(t);
        g.setColor(new Color(50, 30, 14, 120));
        g.setStroke(new BasicStroke(0.8f));
        g.draw(new Line2D.Double(a.x - w * 0.1, a.y - 2, a.x - w * 0.05, a.y - alt * 0.7));
    }

    /** Copa balançando com o vento (fica na frente dos animais). */
    public static void desenharCopa(Graphics2D g, Arvore a, double tempo, double vento) {
        double balanco = Math.sin(tempo * 1.25 + a.fase) * 0.035 * vento + Math.sin(tempo * 2.9 + a.fase * 2) * 0.012 * vento;
        double desloc = Math.sin(tempo * 1.25 + a.fase) * 1.6 * vento;
        Graphics2D gc = (Graphics2D) g.create();
        if (a.opacidade < 0.99) gc.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) a.opacidade));
        gc.translate(a.x + desloc, a.y - a.tamanho * 0.55);
        gc.rotate(balanco);
        gc.translate(0, -a.tamanho * 0.4);
        gc.scale(1.0 / a.escala, 1.0 / a.escala);
        gc.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        gc.drawImage(a.copa, -a.copa.getWidth() / 2, -a.copa.getHeight() / 2, null);
        gc.dispose();
    }
}
