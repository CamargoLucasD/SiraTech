package jogo;
// Copiado do SIRATECH-SIMULADOR (mesmo mundo no jogo e no sistema).

import backend.Mundo;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * MundoArtista — o que existe ENTRE as fazendas: estradas, mato em volta,
 * a Vila (cidade com mercado, loja, veterinário e cooperativa), os terrenos
 * à venda e as placas com o nome de cada fazenda.
 *
 * Tudo desenhado em código (sem imagens de fora), no mesmo estilo pintado do CenarioArtista.
 */
public final class MundoArtista {

    private MundoArtista() {}

    public static final int W = Mundo.LOTE_W, H = Mundo.LOTE_H;
    /** Largura das estradas principais (as do meio das faixas). */
    public static final int LARG_ESTRADA = 64;

    private static final Color TERRA      = new Color(170, 134, 86);
    private static final Color TERRA_ESC  = new Color(120, 90, 54);
    private static final Color PEDRA      = new Color(176, 168, 152);
    private static final Color PEDRA_ESC  = new Color(120, 114, 104);

    // ══════════════════════════════════════════════════════════════════════════
    // Texturas que se repetem (grama do mato e terra das estradas)
    // ══════════════════════════════════════════════════════════════════════════

    private static TexturePaint grama, terra;

    /** Junta a imagem com as cópias espelhadas dela: a repetição fica sem emenda. */
    private static BufferedImage espelhar4(BufferedImage t) {
        int w = t.getWidth(), h = t.getHeight();
        BufferedImage o = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = o.createGraphics();
        g.drawImage(t, 0, 0, null);
        g.drawImage(t, w * 2, 0, -w, h, null);
        g.drawImage(t, 0, h * 2, w, -h, null);
        g.drawImage(t, w * 2, h * 2, -w, -h, null);
        g.dispose();
        return o;
    }

    public static synchronized TexturePaint grama() {
        if (grama != null) return grama;
        int s = 256;
        BufferedImage t = new BufferedImage(s, s, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = t.createGraphics();
        Color esc = new Color(50, 108, 42), med = new Color(78, 144, 54), cla = new Color(108, 166, 64);
        for (int y = 0; y < s; y += 2) {
            for (int x = 0; x < s; x += 2) {
                double n = CenarioArtista.fbm(x / 70.0, y / 70.0, 3);
                Color c = n < 0.5 ? CenarioArtista.mix(esc, med, n / 0.5) : CenarioArtista.mix(med, cla, (n - 0.5) / 0.5);
                g.setColor(c);
                g.fillRect(x, y, 2, 2);
            }
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Random r = new Random(4);
        for (int i = 0; i < s * s / 60; i++) {
            double x = r.nextDouble() * s, y = r.nextDouble() * s;
            boolean clara = r.nextDouble() < 0.45;
            g.setColor(clara ? new Color(150, 200, 96, 170) : new Color(34, 84, 32, 170));
            double alt = 3 + r.nextDouble() * 4, inc = (r.nextDouble() - 0.5) * 2.4;
            g.draw(new Line2D.Double(x, y, x + inc, y - alt));
        }
        g.dispose();
        BufferedImage img = espelhar4(t);
        grama = new TexturePaint(img, new Rectangle(0, 0, img.getWidth(), img.getHeight()));
        return grama;
    }

    public static synchronized TexturePaint terra() {
        if (terra != null) return terra;
        int s = 128;
        BufferedImage t = new BufferedImage(s, s, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = t.createGraphics();
        g.setColor(TERRA);
        g.fillRect(0, 0, s, s);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(9);
        for (int i = 0; i < 260; i++) {
            double x = r.nextDouble() * s, y = r.nextDouble() * s, z = 1.2 + r.nextDouble() * 2.6;
            g.setColor(r.nextBoolean() ? new Color(120, 92, 60, 170) : new Color(214, 190, 150, 170));
            g.fill(new Ellipse2D.Double(x, y, z, z * 0.8));
        }
        g.dispose();
        BufferedImage img = espelhar4(t);
        terra = new TexturePaint(img, new Rectangle(0, 0, img.getWidth(), img.getHeight()));
        return terra;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Estradas
    // ══════════════════════════════════════════════════════════════════════════

    /** Um trecho de estrada: retângulo + se é horizontal. */
    record Trecho(Rectangle2D r, boolean horizontal, boolean principal) {}

    private static Mundo estradasDe;
    private static List<Trecho> estradas = List.of();

    /** Estradas do mundo: um anel em volta, uma em cada faixa entre lotes e as entradas de cada lote. */
    static synchronized List<Trecho> estradas(Mundo m) {
        if (m == estradasDe) return estradas;
        List<Trecho> l = new ArrayList<>();
        int mw = m.largura(), mh = m.altura();
        double meia = LARG_ESTRADA / 2.0;
        List<Double> xs = new ArrayList<>(), ys = new ArrayList<>();
        double an = Mundo.ANEL;   // etapa 9: o mundo de antes fica dentro do anel de regiões
        xs.add(an + Mundo.MARGEM / 2.0);
        for (int c = 1; c < m.colunas(); c++) xs.add(an + Mundo.MARGEM + c * (double) (W + Mundo.VAO) - Mundo.VAO / 2.0);
        xs.add(mw - an - Mundo.MARGEM / 2.0);
        ys.add(an + Mundo.MARGEM / 2.0);
        for (int r = 1; r < m.linhas(); r++) ys.add(an + Mundo.MARGEM + r * (double) (H + Mundo.VAO) - Mundo.VAO / 2.0);
        ys.add(mh - an - Mundo.MARGEM / 2.0);
        double x1 = xs.get(0) - meia, x2 = xs.get(xs.size() - 1) + meia;
        double y1 = ys.get(0) - meia, y2 = ys.get(ys.size() - 1) + meia;
        for (double y : ys) l.add(new Trecho(new Rectangle2D.Double(x1, y - meia, x2 - x1, LARG_ESTRADA), true, true));
        for (double x : xs) l.add(new Trecho(new Rectangle2D.Double(x - meia, y1, LARG_ESTRADA, y2 - y1), false, true));

        for (Mundo.Lote lote : m.lotes()) {
            if (lote.tipo == Mundo.Tipo.LIVRE) continue;
            boolean vila = lote.tipo == Mundo.Tipo.CIDADE;
            double esq = xs.get(lote.col), dir = xs.get(lote.col + 1);
            double cima = ys.get(lote.lin), baixo = ys.get(lote.lin + 1);
            double yEntrada = lote.y0 + 504;
            double larg = vila ? 70 : 48;
            // Saídas para os lados, na altura do caminho de dentro da fazenda
            l.add(new Trecho(new Rectangle2D.Double(esq, yEntrada - larg / 2, lote.x0 - esq + 2, larg), true, false));
            l.add(new Trecho(new Rectangle2D.Double(lote.x0 + W - 2, yEntrada - larg / 2, dir - lote.x0 - W + 2, larg), true, false));
            // Saída para cima (porteira da fazenda) — na Vila também para baixo
            double xEntrada = vila ? lote.x0 + 800 : lote.mx(664);
            double lv = vila ? 70 : 46;
            l.add(new Trecho(new Rectangle2D.Double(xEntrada - lv / 2, cima, lv, lote.y0 - cima + 2), false, false));
            if (vila) l.add(new Trecho(new Rectangle2D.Double(xEntrada - lv / 2, lote.y0 + H - 2, lv, baixo - lote.y0 - H + 2), false, false));
        }
        estradas = l;
        estradasDe = m;
        return l;
    }

    /** Mato em volta + estradas (desenhado a cada quadro, só o que aparece na tela). */
    public static void desenharFundo(Graphics2D g, Mundo m, Rectangle vis) {
        // Fora do mundo: mata fechada escura
        g.setColor(new Color(22, 44, 24));
        g.fill(vis);
        Rectangle mundo = new Rectangle(0, 0, m.largura(), m.altura());
        Rectangle area = vis.intersection(mundo);
        if (area.isEmpty()) return;
        g.setPaint(grama());
        g.fill(area);

        // mundo aberto: as estradas de verdade são do Campo (as da grade antiga não batem mais com os lotes)
        List<Trecho> ts = List.of();
        // 1º as bordas escuras e a grama pisada, depois a terra (cruzamentos ficam limpos)
        for (Trecho t : ts) {
            if (!t.r().intersects(vis)) continue;
            Rectangle2D r = t.r();
            double b = t.principal() ? 9 : 6;
            g.setColor(new Color(110, 116, 60, 110));
            g.fill(new Rectangle2D.Double(r.getX() - b * 1.8, r.getY() - b * 1.8, r.getWidth() + b * 3.6, r.getHeight() + b * 3.6));
            g.setColor(TERRA_ESC);
            g.fill(new Rectangle2D.Double(r.getX() - b * 0.5, r.getY() - b * 0.5, r.getWidth() + b, r.getHeight() + b));
        }
        g.setPaint(terra());
        for (Trecho t : ts) if (t.r().intersects(vis)) g.fill(t.r());
        // Marcas de roda nas estradas principais
        g.setColor(new Color(132, 100, 62, 110));
        for (Trecho t : ts) {
            if (!t.principal() || !t.r().intersects(vis)) continue;
            Rectangle2D r = t.r();
            for (int lado = -1; lado <= 1; lado += 2) {
                if (t.horizontal()) g.fill(new Rectangle2D.Double(r.getX(), r.getCenterY() + lado * 13 - 2, r.getWidth(), 4));
                else g.fill(new Rectangle2D.Double(r.getCenterX() + lado * 13 - 2, r.getY(), 4, r.getHeight()));
            }
        }
        g.setColor(new Color(214, 190, 150, 70));
        for (Trecho t : ts) {
            if (!t.principal() || !t.r().intersects(vis)) continue;
            Rectangle2D r = t.r();
            if (t.horizontal()) g.fill(new Rectangle2D.Double(r.getX(), r.getCenterY() - 3, r.getWidth(), 6));
            else g.fill(new Rectangle2D.Double(r.getCenterX() - 3, r.getY(), 6, r.getHeight()));
        }
    }

    /** Escurece de leve a borda de cada lote, para o cenário "assentar" no mato em volta. */
    public static void desenharBordaLote(Graphics2D g, Mundo.Lote l) {
        double x = l.x0, y = l.y0;
        int b = 26;
        Color c0 = new Color(10, 30, 12, 70), c1 = new Color(10, 30, 12, 0);
        g.setPaint(new GradientPaint((float) x, (float) y, c0, (float) x, (float) (y + b), c1));
        g.fill(new Rectangle2D.Double(x, y, W, b));
        g.setPaint(new GradientPaint((float) x, (float) (y + H), c0, (float) x, (float) (y + H - b), c1));
        g.fill(new Rectangle2D.Double(x, y + H - b, W, b));
        g.setPaint(new GradientPaint((float) x, (float) y, c0, (float) (x + b), (float) y, c1));
        g.fill(new Rectangle2D.Double(x, y, b, H));
        g.setPaint(new GradientPaint((float) (x + W), (float) y, c0, (float) (x + W - b), (float) y, c1));
        g.fill(new Rectangle2D.Double(x + W - b, y, b, H));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // A VILA
    // ══════════════════════════════════════════════════════════════════════════

    /** Postes de luz da Vila (coordenadas locais do lote) — acendem à noite. */
    public static final double[][] POSTES_VILA = {
        {120, 452}, {360, 452}, {1240, 452}, {1480, 452},
        {120, 558}, {360, 558}, {1240, 558}, {1480, 558},
        {742, 120}, {858, 120}, {742, 300}, {858, 300},
        {742, 720}, {858, 720}, {742, 900}, {858, 900}, {742, 1080}, {858, 1080},
    };

    /** Janelas acesas à noite (centro de cada prédio). */
    public static final double[][] JANELAS_VILA = {
        {450, 330}, {1140, 330}, {420, 830}, {1150, 800},
        {125, 245}, {125, 395}, {1475, 255}, {1475, 395}, {135, 1045}, {295, 1075}, {1345, 1075}, {1495, 1045},
    };

    public static final int[][] ARVORES_VILA = {
        {40, 60}, {1560, 60}, {40, 1160}, {1560, 1160}, {560, 70}, {1050, 70},
        {660, 360}, {940, 360}, {660, 660}, {940, 660}, {560, 1150}, {1040, 1150},
        {250, 700}, {1350, 640},
    };

    public static void desenharVila(Graphics2D g, int escala) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        CenarioArtista.desenharGrama(g, escala);

        // Ruas de paralelepípedo
        rua(g, new Rectangle2D.Double(-4, 470, W + 8, 70), 1);
        rua(g, new Rectangle2D.Double(765, -4, 70, H + 8), 2);

        // Praça redonda no cruzamento
        double pcx = 800, pcy = 505, pr = 150;
        g.setColor(new Color(0, 0, 0, 50));
        g.fill(new Ellipse2D.Double(pcx - pr - 6, pcy - pr - 2, pr * 2 + 12, pr * 2 + 12));
        g.setColor(PEDRA_ESC);
        g.fill(new Ellipse2D.Double(pcx - pr - 5, pcy - pr - 5, pr * 2 + 10, pr * 2 + 10));
        Shape praca = new Ellipse2D.Double(pcx - pr, pcy - pr, pr * 2, pr * 2);
        pedras(g, praca, 3);
        // Canteiros de flores na praça
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2;
            canteiro(g, pcx + Math.cos(a) * 96, pcy + Math.sin(a) * 96, 26, k);
        }
        // Bancos
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2;
            banco(g, pcx + Math.cos(a) * 112, pcy + Math.sin(a) * 112, k % 2 == 0);
        }
        chafariz(g, pcx, pcy);

        // Prédios principais
        predio(g, 250, 170, 400, 230, new Color(240, 226, 196), new Color(214, 96, 64), new Color(160, 62, 42), "MERCADO", new Color(190, 50, 40));
        toldo(g, 262, 360, 376, 26);
        caixotes(g, 280, 410);
        caixotes(g, 560, 410);

        predio(g, 950, 190, 380, 210, new Color(222, 196, 150), new Color(92, 156, 78), new Color(58, 112, 52), "LOJA AGRO", new Color(50, 110, 50));
        sacos(g, 975, 410);
        sacos(g, 1270, 410);

        predio(g, 230, 660, 380, 200, new Color(244, 244, 240), new Color(90, 140, 200), new Color(56, 98, 156), "VETERINÁRIO", new Color(40, 100, 170));
        cruz(g, 420, 700);

        cooperativa(g, 960, 640);

        // Casinhas
        int[][] casas = {{70, 180}, {70, 330}, {1420, 190}, {1420, 330}, {80, 980}, {240, 1010}, {1290, 1010}, {1440, 980}};
        Color[] telhados = {new Color(196, 84, 60), new Color(70, 120, 170), new Color(200, 150, 60), new Color(120, 80, 150),
                            new Color(90, 150, 90), new Color(196, 84, 60), new Color(200, 150, 60), new Color(70, 120, 170)};
        for (int i = 0; i < casas.length; i++) {
            Color t = telhados[i];
            predio(g, casas[i][0], casas[i][1], 110, 92, new Color(236, 222, 200), t, CenarioArtista.mix(t, Color.BLACK, 0.3), null, null);
        }

        // Postes (o poste; a luz é acesa pelo mapa à noite)
        for (double[] p : POSTES_VILA) poste(g, p[0], p[1]);
    }

    private static void rua(Graphics2D g, Rectangle2D r, long semente) {
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(new Rectangle2D.Double(r.getX() - 8, r.getY() - 8, r.getWidth() + 16, r.getHeight() + 16));
        g.setColor(PEDRA_ESC);
        g.fill(new Rectangle2D.Double(r.getX() - 5, r.getY() - 5, r.getWidth() + 10, r.getHeight() + 10));
        pedras(g, r, semente);
    }

    /** Calçamento de pedrinhas dentro da forma. */
    private static void pedras(Graphics2D g, Shape forma, long semente) {
        Rectangle2D b = forma.getBounds2D();
        g.setColor(PEDRA);
        g.fill(forma);
        Graphics2D gc = (Graphics2D) g.create();
        gc.clip(forma);
        Random r = new Random(semente);
        for (double y = b.getY(); y < b.getMaxY(); y += 10) {
            double off = ((int) (y / 10) % 2) * 6;
            for (double x = b.getX() - off; x < b.getMaxX(); x += 12) {
                int v = r.nextInt(36) - 18;
                gc.setColor(new Color(176 + v, 168 + v, 150 + v));
                gc.fill(new RoundRectangle2D.Double(x + 1, y + 1, 10, 8, 4, 4));
                gc.setColor(new Color(255, 255, 255, 40));
                gc.fill(new RoundRectangle2D.Double(x + 2, y + 1.5, 6, 2.5, 2, 2));
            }
        }
        gc.dispose();
    }

    private static void chafariz(Graphics2D g, double cx, double cy) {
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(cx - 50, cy - 42, 104, 96));
        g.setColor(new Color(150, 146, 138));
        g.fill(new Ellipse2D.Double(cx - 50, cy - 48, 100, 96));
        g.setColor(new Color(200, 196, 186));
        g.fill(new Ellipse2D.Double(cx - 46, cy - 46, 92, 88));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - 10, cy - 12), 44f,
            new float[]{0f, 1f}, new Color[]{new Color(120, 200, 236), new Color(36, 110, 180)}));
        g.fill(new Ellipse2D.Double(cx - 38, cy - 38, 76, 72));
        g.setColor(new Color(220, 245, 255, 150));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Ellipse2D.Double(cx - 26, cy - 24, 52, 46));
        g.draw(new Ellipse2D.Double(cx - 16, cy - 14, 32, 27));
        g.setColor(new Color(184, 180, 170));
        g.fill(new Ellipse2D.Double(cx - 9, cy - 9, 18, 18));
        g.setColor(new Color(236, 250, 255, 200));
        g.fill(new Ellipse2D.Double(cx - 4, cy - 6, 8, 8));
    }

    private static void canteiro(Graphics2D g, double cx, double cy, double r, int k) {
        g.setColor(new Color(110, 84, 54));
        g.fill(new Ellipse2D.Double(cx - r - 3, cy - r - 3, r * 2 + 6, r * 2 + 6));
        g.setColor(new Color(64, 128, 52));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        Color[] cores = {new Color(244, 90, 130), new Color(255, 214, 70), new Color(186, 120, 230), new Color(255, 140, 70)};
        Random rr = new Random(40 + k);
        for (int i = 0; i < 26; i++) {
            double a = rr.nextDouble() * 6.28, d = Math.sqrt(rr.nextDouble()) * (r - 4);
            g.setColor(cores[(i + k) % cores.length]);
            g.fill(new Ellipse2D.Double(cx + Math.cos(a) * d - 2.5, cy + Math.sin(a) * d - 2.5, 5, 5));
        }
    }

    private static void banco(Graphics2D g, double cx, double cy, boolean deitado) {
        double w = deitado ? 14 : 34, h = deitado ? 34 : 14;
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Rectangle2D.Double(cx - w / 2 + 3, cy - h / 2 + 4, w, h));
        g.setColor(new Color(132, 90, 48));
        g.fill(new RoundRectangle2D.Double(cx - w / 2, cy - h / 2, w, h, 4, 4));
        g.setColor(new Color(168, 122, 70));
        if (deitado) for (int i = 0; i < 3; i++) g.fill(new Rectangle2D.Double(cx - w / 2 + 2 + i * 4, cy - h / 2 + 2, 2.4, h - 4));
        else for (int i = 0; i < 3; i++) g.fill(new Rectangle2D.Double(cx - w / 2 + 2, cy - h / 2 + 2 + i * 4, w - 4, 2.4));
    }

    /** Prédio visto de cima e de frente: telhado de duas águas + fachada com porta, janelas e placa. */
    static void predio(Graphics2D g, double x, double y, double w, double h, Color parede, Color telhado, Color telhadoEsc,
                       String nome, Color corPlaca) {
        double tH = h * 0.62, fy = y + tH, fH = h - tH;
        // Sombra
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new Rectangle2D.Double(x + 8, y + 10, w, h));
        // Fachada
        g.setColor(parede);
        g.fill(new Rectangle2D.Double(x, fy - 2, w, fH + 2));
        g.setColor(CenarioArtista.mix(parede, Color.BLACK, 0.25));
        g.fill(new Rectangle2D.Double(x, y + h - 5, w, 5));
        // Janelas e porta
        int nJ = Math.max(2, (int) (w / 70));
        double jw = Math.min(22, w / (nJ * 3.2)), jh = fH * 0.42;
        for (int i = 0; i < nJ; i++) {
            double jx = x + w * (i + 0.5) / nJ - jw / 2;
            if (Math.abs(jx + jw / 2 - (x + w / 2)) < w * 0.12) continue;   // a porta fica no meio
            g.setColor(new Color(86, 60, 34));
            g.fill(new Rectangle2D.Double(jx - 2, fy + fH * 0.2 - 2, jw + 4, jh + 4));
            g.setPaint(new GradientPaint((float) jx, (float) (fy + fH * 0.2), new Color(170, 214, 240),
                (float) (jx + jw), (float) (fy + fH * 0.2 + jh), new Color(70, 120, 170)));
            g.fill(new Rectangle2D.Double(jx, fy + fH * 0.2, jw, jh));
            g.setColor(new Color(255, 255, 255, 110));
            g.fill(new Rectangle2D.Double(jx + 2, fy + fH * 0.2 + 2, jw * 0.35, jh * 0.4));
        }
        double pw = Math.min(30, w * 0.16), ph = fH * 0.72;
        g.setColor(new Color(70, 44, 22));
        g.fill(new RoundRectangle2D.Double(x + w / 2 - pw / 2 - 2, y + h - ph - 4, pw + 4, ph + 2, 6, 6));
        g.setColor(new Color(124, 80, 42));
        g.fill(new RoundRectangle2D.Double(x + w / 2 - pw / 2, y + h - ph - 2, pw, ph, 5, 5));
        g.setColor(new Color(230, 190, 90));
        g.fill(new Ellipse2D.Double(x + w / 2 + pw * 0.22, y + h - ph * 0.5, 3.5, 3.5));
        // Telhado
        double meio = y + tH * 0.46;
        g.setPaint(new GradientPaint(0, (float) y, CenarioArtista.mix(telhado, Color.WHITE, 0.12), 0, (float) meio, telhado));
        g.fill(new Rectangle2D.Double(x - 6, y, w + 12, meio - y));
        g.setPaint(new GradientPaint(0, (float) meio, telhadoEsc, 0, (float) fy, CenarioArtista.mix(telhadoEsc, Color.BLACK, 0.2)));
        g.fill(new Rectangle2D.Double(x - 6, meio, w + 12, fy - meio));
        g.setStroke(new BasicStroke(1f));
        Color linha = CenarioArtista.alfa(CenarioArtista.mix(telhadoEsc, Color.BLACK, 0.4), 90);
        for (double ty = y + 7; ty < fy; ty += 7) {
            g.setColor(linha);
            g.draw(new Line2D.Double(x - 6, ty, x + w + 6, ty));
            double off = ((int) (ty / 7) % 2) * 6;
            for (double tx = x - 6 + off; tx < x + w + 6; tx += 12) g.draw(new Line2D.Double(tx, ty - 7, tx, ty));
        }
        g.setColor(CenarioArtista.mix(telhadoEsc, Color.BLACK, 0.35));
        g.fill(new Rectangle2D.Double(x - 6, meio - 2.5, w + 12, 5));
        g.setColor(CenarioArtista.alfa(Color.WHITE, 60));
        g.fill(new Rectangle2D.Double(x - 6, meio - 2.5, w + 12, 1.5));
        // Placa com o nome
        if (nome != null) {
            g.setFont(new Font("SansSerif", Font.BOLD, 22));
            FontMetrics fm = g.getFontMetrics();
            double tw = fm.stringWidth(nome) + 30, th = 34;
            double px = x + w / 2 - tw / 2, py = fy - th / 2 - 4;
            g.setColor(new Color(0, 0, 0, 90));
            g.fill(new RoundRectangle2D.Double(px + 3, py + 4, tw, th, 10, 10));
            g.setColor(new Color(250, 244, 230));
            g.fill(new RoundRectangle2D.Double(px - 3, py - 3, tw + 6, th + 6, 12, 12));
            g.setColor(corPlaca);
            g.fill(new RoundRectangle2D.Double(px, py, tw, th, 10, 10));
            g.setColor(Color.WHITE);
            g.drawString(nome, (float) (px + 15), (float) (py + th / 2 + fm.getAscent() / 2.0 - 3));
        }
    }

    private static void toldo(Graphics2D g, double x, double y, double w, double h) {
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Rectangle2D.Double(x + 4, y + h, w, 8));
        int n = (int) (w / 22);
        for (int i = 0; i < n; i++) {
            g.setColor(i % 2 == 0 ? new Color(214, 58, 48) : new Color(250, 244, 232));
            Path2D p = new Path2D.Double();
            double sx = x + i * w / n, ex = x + (i + 1) * w / n;
            p.moveTo(sx, y); p.lineTo(ex, y); p.lineTo(ex, y + h - 6);
            p.quadTo((sx + ex) / 2, y + h + 4, sx, y + h - 6); p.closePath();
            g.fill(p);
        }
    }

    private static void caixotes(Graphics2D g, double x, double y) {
        Color[] frutas = {new Color(230, 60, 40), new Color(255, 170, 30), new Color(120, 190, 60), new Color(250, 220, 60)};
        for (int i = 0; i < 3; i++) {
            double cx = x + i * 26;
            g.setColor(new Color(0, 0, 0, 60));
            g.fill(new Rectangle2D.Double(cx + 3, y + 4, 24, 18));
            g.setColor(new Color(150, 104, 56));
            g.fill(new Rectangle2D.Double(cx, y, 24, 18));
            g.setColor(new Color(110, 74, 38));
            g.draw(new Rectangle2D.Double(cx, y, 24, 18));
            g.setColor(frutas[(i + (int) x) % frutas.length]);
            for (int k = 0; k < 5; k++) g.fill(new Ellipse2D.Double(cx + 2 + (k % 3) * 7, y + 2 + (k / 3) * 6, 7, 7));
        }
    }

    private static void sacos(Graphics2D g, double x, double y) {
        for (int i = 0; i < 3; i++) {
            double cx = x + (i % 2) * 14, cy = y - (i / 2) * 10 + (i % 2) * 4;
            g.setColor(new Color(0, 0, 0, 60));
            g.fill(new Ellipse2D.Double(cx + 3, cy + 4, 22, 16));
            g.setColor(new Color(222, 206, 166));
            g.fill(new RoundRectangle2D.Double(cx, cy, 22, 16, 8, 8));
            g.setColor(new Color(170, 150, 110));
            g.draw(new RoundRectangle2D.Double(cx, cy, 22, 16, 8, 8));
        }
    }

    private static void cruz(Graphics2D g, double cx, double cy) {
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(cx - 22, cy - 22, 44, 44));
        g.setColor(new Color(210, 50, 50));
        g.fill(new Rectangle2D.Double(cx - 5, cy - 15, 10, 30));
        g.fill(new Rectangle2D.Double(cx - 15, cy - 5, 30, 10));
    }

    private static void cooperativa(Graphics2D g, double x, double y) {
        predio(g, x, y + 60, 260, 210, new Color(216, 210, 196), new Color(150, 156, 164), new Color(104, 110, 120), "COOPERATIVA", new Color(176, 120, 30));
        // Silos
        for (int i = 0; i < 3; i++) {
            double cx = x + 300 + (i % 2) * 74, cy = y + 90 + i * 74;
            double r = 32;
            g.setColor(new Color(0, 0, 0, 80));
            g.fill(new Ellipse2D.Double(cx - r + 8, cy - r + 10, r * 2, r * 2));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.35, cy - r * 0.4), (float) (r * 1.4),
                new float[]{0f, 0.6f, 1f}, new Color[]{new Color(236, 238, 240), new Color(176, 182, 190), new Color(120, 126, 136)}));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            g.setColor(new Color(100, 106, 116));
            g.setStroke(new BasicStroke(1.2f));
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                g.draw(new Line2D.Double(cx, cy, cx + Math.cos(a) * r, cy + Math.sin(a) * r));
            }
            g.setColor(new Color(90, 96, 104));
            g.fill(new Ellipse2D.Double(cx - 6, cy - 6, 12, 12));
        }
        CenarioArtista.desenharFardo(g, x + 30, y + 300, 14);
        CenarioArtista.desenharFardo(g, x + 58, y + 306, 14);
    }

    private static void poste(Graphics2D g, double x, double y) {
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(x - 5, y + 2, 12, 6));
        g.setColor(new Color(52, 54, 60));
        g.fill(new Rectangle2D.Double(x - 2, y - 26, 4, 30));
        g.setColor(new Color(40, 42, 48));
        g.fill(new RoundRectangle2D.Double(x - 7, y - 34, 14, 10, 4, 4));
        g.setColor(new Color(255, 236, 170));
        g.fill(new Ellipse2D.Double(x - 4, y - 31, 8, 6));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // TERRENO À VENDA
    // ══════════════════════════════════════════════════════════════════════════

    public static void desenharTerrenoLivre(Graphics2D g, int escala) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        CenarioArtista.desenharGrama(g, escala);
        Random r = new Random(55);
        // Mato alto e pedras soltas
        for (int i = 0; i < 70; i++) {
            double x = 60 + r.nextDouble() * (W - 120), y = 60 + r.nextDouble() * (H - 120);
            double s = 8 + r.nextDouble() * 12;
            g.setColor(new Color(0, 0, 0, 50));
            g.fill(new Ellipse2D.Double(x - s + 3, y - s * 0.5 + 4, s * 2, s));
            g.setColor(r.nextBoolean() ? new Color(70, 130, 52) : new Color(96, 150, 60));
            g.fill(new Ellipse2D.Double(x - s, y - s * 0.6, s * 2, s * 1.2));
        }
        for (int i = 0; i < 26; i++) {
            double x = 60 + r.nextDouble() * (W - 120), y = 60 + r.nextDouble() * (H - 120), s = 5 + r.nextDouble() * 8;
            g.setColor(new Color(0, 0, 0, 60));
            g.fill(new Ellipse2D.Double(x + 2, y + 3, s * 1.5, s));
            g.setColor(new Color(150, 146, 138));
            g.fill(new Ellipse2D.Double(x, y, s * 1.5, s));
        }
        // Estacas com fita marcando o terreno
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{18, 12}, 0));
        g.setColor(new Color(255, 214, 70, 200));
        g.draw(new RoundRectangle2D.Double(120, 120, W - 240, H - 240, 30, 30));
        g.setStroke(new BasicStroke(1f));
        for (double[] p : new double[][]{{120, 120}, {W - 120, 120}, {120, H - 120}, {W - 120, H - 120}}) {
            g.setColor(new Color(110, 74, 38));
            g.fill(new Rectangle2D.Double(p[0] - 3, p[1] - 14, 6, 18));
            g.setColor(new Color(230, 60, 40));
            g.fill(new Rectangle2D.Double(p[0] - 4, p[1] - 16, 8, 5));
        }
        // Placa grande
        double cx = W / 2.0, cy = H / 2.0;
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new Rectangle2D.Double(cx - 150 + 8, cy - 60 + 12, 300, 120));
        g.setColor(new Color(92, 60, 28));
        g.fill(new Rectangle2D.Double(cx - 120, cy + 20, 12, 70));
        g.fill(new Rectangle2D.Double(cx + 108, cy + 20, 12, 70));
        g.setPaint(new GradientPaint((float) cx, (float) (cy - 60), new Color(188, 140, 82), (float) cx, (float) (cy + 60), new Color(140, 96, 52)));
        g.fill(new RoundRectangle2D.Double(cx - 150, cy - 60, 300, 120, 16, 16));
        g.setColor(new Color(96, 62, 30));
        g.setStroke(new BasicStroke(4f));
        g.draw(new RoundRectangle2D.Double(cx - 150, cy - 60, 300, 120, 16, 16));
        g.setFont(new Font("SansSerif", Font.BOLD, 36));
        FontMetrics fm = g.getFontMetrics();
        String t = "À VENDA";
        g.setColor(new Color(60, 34, 12));
        g.drawString(t, (float) (cx - fm.stringWidth(t) / 2.0 + 2), (float) (cy + 4));
        g.setColor(new Color(255, 236, 190));
        g.drawString(t, (float) (cx - fm.stringWidth(t) / 2.0), (float) (cy + 2));
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        fm = g.getFontMetrics();
        t = "terreno para nova fazenda";
        g.drawString(t, (float) (cx - fm.stringWidth(t) / 2.0), (float) (cy + 36));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // PLACA DA FAZENDA (na beira da estrada, desenhada a cada quadro)
    // ══════════════════════════════════════════════════════════════════════════

    public static void placaFazenda(Graphics2D g, double cx, double y, String nome, boolean foco) {
        g.setFont(new Font("SansSerif", Font.BOLD, 18));
        FontMetrics fm = g.getFontMetrics();
        double tw = fm.stringWidth(nome) + 36, th = 34;
        double x = cx - tw / 2;
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new Rectangle2D.Double(x + 6, y + 8, tw, th));
        g.setColor(new Color(84, 54, 26));
        g.fill(new Rectangle2D.Double(x + 14, y + th - 4, 7, 26));
        g.fill(new Rectangle2D.Double(x + tw - 21, y + th - 4, 7, 26));
        g.setPaint(new GradientPaint((float) x, (float) y, new Color(186, 136, 80), (float) x, (float) (y + th), new Color(138, 94, 50)));
        g.fill(new RoundRectangle2D.Double(x, y, tw, th, 10, 10));
        g.setStroke(new BasicStroke(foco ? 3f : 2f));
        g.setColor(foco ? new Color(255, 214, 70) : new Color(92, 60, 28));
        g.draw(new RoundRectangle2D.Double(x, y, tw, th, 10, 10));
        g.setColor(new Color(60, 34, 12, 160));
        g.drawString(nome, (float) (x + 19), (float) (y + 24));
        g.setColor(new Color(255, 240, 206));
        g.drawString(nome, (float) (x + 18), (float) (y + 23));
    }
}
