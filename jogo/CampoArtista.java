package jogo;
// Copiado do SIRATECH-SIMULADOR (mesmo campo no jogo e no sistema).

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * CampoArtista — desenha o Campo (o interior entre os lotes) no chão do mundo.
 * Tudo aqui é parado: é desenhado uma vez em pedaços (azulejos) e guardado. As árvores
 * ficam de fora (balançam e fazem sombra), como no resto do mapa.
 * Copiado igual no SIRATECH (sistema), pacote jogo.
 */
public final class CampoArtista {

    private CampoArtista() {}

    private static final Color TERRA      = new Color(170, 134, 86);
    private static final Color TERRA_ESC  = new Color(120, 90, 54);
    private static final Color ARADA      = new Color(122, 88, 56);
    private static final Color ARADA_ESC  = new Color(92, 64, 40);
    private static final Color AGUA_FUN   = new Color(30, 92, 160);
    private static final Color AGUA_RASA  = new Color(86, 170, 210);
    private static final Color AREIA      = new Color(196, 174, 124);
    private static final Color MADEIRA    = new Color(132, 90, 48);
    private static final Color MADEIRA_C  = new Color(170, 124, 72);
    private static final Color MADEIRA_E  = new Color(84, 54, 28);

    /**
     * Desenha o campo na área dada (coordenadas do mundo; g já com a escala certa).
     * As cores de grama saem "de verão": quem chama tinge a imagem com a estação depois.
     */
    public static void desenhar(Graphics2D g, Campo c, Rectangle area, Estacao est) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Shape clip0 = g.getClip();
        g.clip(area);
        Rectangle2D vis = area;

        // Grama + manchas grandes (claras/escuras) para o campo não ficar liso
        g.setPaint(MundoArtista.grama());
        g.fill(area);
        BufferedImage var = variacao(c);
        Object interp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(var, 0, 0, c.largura, c.altura, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interp == null ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : interp);

        chaoDosBiomas(g, c, vis);
        for (Campo.Coisa k : c.coisas) if (k.tipo() == Campo.COLINA && perto(vis, k.x(), k.y(), k.tam() * 1.3)) colina(g, k);
        for (Campo.Coisa k : c.coisas) if (k.tipo() == Campo.FOLHAS && perto(vis, k.x(), k.y(), 40)) folhas(g, k);
        for (Campo.Coisa k : c.coisas) if (k.tipo() == Campo.MATO && perto(vis, k.x(), k.y(), 40)) mato(g, k, c);
        for (Campo.Coisa k : c.coisas) if (k.tipo() == Campo.CAPIM && perto(vis, k.x(), k.y(), 40)) capimBaixo(g, k);
        for (Campo.Coisa k : c.coisas) if (k.tipo() == Campo.BREJO && perto(vis, k.x(), k.y(), 40)) brejo(g, k);
        for (Campo.Coisa k : c.coisas) if (k.tipo() == Campo.FLORES && perto(vis, k.x(), k.y(), 40)) flores(g, k, est);

        for (Campo.Pasto p : c.pastos) if (p.r().intersects(vis.getX() - 40, vis.getY() - 40, vis.getWidth() + 80, vis.getHeight() + 80)) pastoChao(g, p);
        for (Campo.Lavoura l : c.lavouras) if (l.r().intersects(vis.getX() - 20, vis.getY() - 20, vis.getWidth() + 40, vis.getHeight() + 40)) lavoura(g, l, est);

        for (Campo.Lagoa l : c.lagoas) if (l.forma().getBounds2D().intersects(expandir(vis, 60))) lagoa(g, l);
        if (c.rio != null && c.rio.intersects(expandir(vis, 60))) rio(g, c.rio, vis);
        lagoGrande(g, c, vis);

        estradas(g, c, vis);
        for (Campo.Ponte p : c.pontes) if (perto(vis, p.cx(), p.cy(), p.comprimento())) ponte(g, p);
        for (Rectangle2D p : c.piers) if (p.intersects(expandir(vis, 120))) pier(g, p);

        for (Campo.Pasto p : c.pastos) if (p.r().intersects(expandir(vis, 60))) pastoCerca(g, p);
        for (Campo.Coisa k : c.coisas) {
            if (!perto(vis, k.x(), k.y(), k.tipo() == Campo.ROCHA ? k.tam() * 1.3 : k.tipo() == Campo.CUPIM || k.tipo() == Campo.CACTO ? 90 : 60)) continue;
            switch (k.tipo()) {
                case Campo.PEDRA -> { if (!k.pedregulho()) pedra(g, k); }
                case Campo.TOCO -> toco(g, k);
                case Campo.FENO -> feno(g, k);
                case Campo.ESPANTALHO -> espantalho(g, k);
                case Campo.MOITA -> moita(g, k);
                case Campo.CUPIM -> cupim(g, k);
                case Campo.ROCHA -> rocha(g, k);
                case Campo.CACTO -> cacto(g, k);
                default -> { }
            }
        }
        if (c.mirante != null && perto(vis, c.mirante[0], c.mirante[1], 160)) mirante(g, c.mirante);
        if (c.colmeia != null && perto(vis, c.colmeia[0], c.colmeia[1], 90)) colmeia(g, c.colmeia);
        for (Campo.Casa k : c.casas) if (perto(vis, k.x() + k.w() / 2, k.y() + k.h() / 2, 160)) casa(g, k);

        mata(g, c, vis);
        g.setClip(clip0);
    }

    private static boolean perto(Rectangle2D v, double x, double y, double m) {
        return x + m > v.getX() && x - m < v.getMaxX() && y + m > v.getY() && y - m < v.getMaxY();
    }

    private static Rectangle2D expandir(Rectangle2D r, double m) {
        return new Rectangle2D.Double(r.getX() - m, r.getY() - m, r.getWidth() + m * 2, r.getHeight() + m * 2);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Chão
    // ══════════════════════════════════════════════════════════════════════════

    private static Campo variacaoDe;
    private static BufferedImage variacao;

    /** Imagem pequena (1 px = 32 px do mundo) com manchas suaves, esticada por cima da grama. */
    private static synchronized BufferedImage variacao(Campo c) {
        if (variacaoDe == c) return variacao;
        int w = c.largura / 32 + 2, h = c.altura / 32 + 2;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double n = CenarioArtista.fbm(x / 9.0, y / 9.0, 41);
                double s = CenarioArtista.fbm(x / 4.0 + 50, y / 4.0, 77);
                int a;
                int cor;
                if (n > 0.56) { a = (int) Math.min(90, (n - 0.56) * 420); cor = 0xb4c862; }        // capim mais claro/seco
                else if (n < 0.42) { a = (int) Math.min(90, (0.42 - n) * 420); cor = 0x2a5a26; }   // verde fechado
                else { a = 0; cor = 0; }
                if (s > 0.66) { a = Math.max(a, (int) Math.min(70, (s - 0.66) * 400)); cor = 0x8a7a4a; }   // terra aparecendo
                img.setRGB(x, y, (a << 24) | cor);
            }
        }
        variacao = img;
        variacaoDe = c;
        return img;
    }

    private static void colina(Graphics2D g, Campo.Coisa k) {
        double r = k.tam();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(k.x() - r * 0.25, k.y() - r * 0.3), (float) r,
            new float[]{0f, 0.6f, 1f}, new Color[]{new Color(255, 255, 210, 46), new Color(255, 255, 210, 12), new Color(255, 255, 210, 0)}));
        g.fill(new Ellipse2D.Double(k.x() - r, k.y() - r * 0.8, r * 2, r * 1.6));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(k.x() + r * 0.35, k.y() + r * 0.4), (float) (r * 0.9),
            new float[]{0f, 1f}, new Color[]{new Color(10, 40, 10, 40), new Color(10, 40, 10, 0)}));
        g.fill(new Ellipse2D.Double(k.x() - r * 0.6, k.y() - r * 0.4, r * 2, r * 1.6));
    }

    private static void mato(Graphics2D g, Campo.Coisa k, Campo c) {
        backend.Mundo.Bioma b = c.biomaEm(k.x(), k.y());
        if (b == backend.Mundo.Bioma.CAATINGA) { matoSeco(g, k); return; }
        Random r = new Random(k.semente());
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int n = (int) (k.tam() * 1.1);
        for (int i = 0; i < n; i++) {
            double x = k.x() + (r.nextDouble() - 0.5) * k.tam() * 1.6, y = k.y() + (r.nextDouble() - 0.5) * k.tam() * 0.8;
            double alt = 6 + r.nextDouble() * 9, inc = (r.nextDouble() - 0.5) * 6;
            g.setColor(r.nextInt(3) == 0 ? new Color(150, 196, 90, 210) : new Color(52, 112, 44, 210));
            g.draw(new QuadCurve2D.Double(x, y, x + inc * 0.3, y - alt * 0.6, x + inc, y - alt));
        }
    }

    private static void flores(Graphics2D g, Campo.Coisa k, Estacao est) {
        Random r = new Random(k.semente());
        int n = (int) (k.tam() * 0.7 * est.flores());
        Color[] cores = {new Color(250, 236, 120), new Color(250, 250, 250), new Color(244, 120, 160),
            new Color(186, 140, 240), new Color(255, 160, 80)};
        Color cor = cores[r.nextInt(cores.length)];
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * k.tam();
            double x = k.x() + Math.cos(a) * d, y = k.y() + Math.sin(a) * d * 0.6, s = 2.2 + r.nextDouble() * 1.8;
            g.setColor(new Color(0, 0, 0, 40));
            g.fill(new Ellipse2D.Double(x - s / 2 + 0.8, y - s / 2 + 1.2, s, s));
            g.setColor(r.nextInt(5) == 0 ? cores[r.nextInt(cores.length)] : cor);
            g.fill(new Ellipse2D.Double(x - s / 2, y - s / 2, s, s));
            g.setColor(new Color(255, 214, 60));
            g.fill(new Ellipse2D.Double(x - 0.6, y - 0.6, 1.2, 1.2));
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Lavouras
    // ══════════════════════════════════════════════════════════════════════════

    private static void lavoura(Graphics2D g, Campo.Lavoura l, Estacao est) {
        Rectangle2D b = l.r();
        Random r = new Random(l.semente());
        RoundRectangle2D forma = new RoundRectangle2D.Double(b.getX(), b.getY(), b.getWidth(), b.getHeight(), 24, 24);
        // borda de capim pisado e a terra arada
        g.setColor(new Color(120, 120, 60, 90));
        g.fill(new RoundRectangle2D.Double(b.getX() - 8, b.getY() - 8, b.getWidth() + 16, b.getHeight() + 16, 30, 30));
        g.setColor(ARADA);
        g.fill(forma);
        Shape clip0 = g.getClip();
        g.clip(forma);
        double fase = est.lavoura();
        boolean deitada = l.deitada();
        double passoFileira = switch (l.cultura()) { case CAFE -> 30; case CANA -> 14; case MILHO -> 18; default -> 15; };
        double comp = deitada ? b.getWidth() : b.getHeight(), larg = deitada ? b.getHeight() : b.getWidth();
        // sulcos
        g.setColor(ARADA_ESC);
        g.setStroke(new BasicStroke(2.2f));
        for (double f = passoFileira / 2; f < larg; f += passoFileira) {
            if (deitada) g.draw(new Line2D.Double(b.getX(), b.getY() + f + 4, b.getMaxX(), b.getY() + f + 4));
            else g.draw(new Line2D.Double(b.getX() + f + 4, b.getY(), b.getX() + f + 4, b.getMaxY()));
        }
        // inverno nas lavouras de ciclo curto: palha da colheita
        boolean colhida = fase < 0.05 && (l.cultura() == Campo.Cultura.MILHO || l.cultura() == Campo.Cultura.SOJA);
        double passoPlanta = switch (l.cultura()) { case CAFE -> 26; case CANA -> 6; case MILHO -> 11; default -> 9; };
        for (double f = passoFileira / 2; f < larg; f += passoFileira) {
            for (double p = passoPlanta / 2; p < comp; p += passoPlanta) {
                double x = deitada ? b.getX() + p : b.getX() + f, y = deitada ? b.getY() + f : b.getY() + p;
                x += (r.nextDouble() - 0.5) * 2; y += (r.nextDouble() - 0.5) * 2;
                if (colhida) { palha(g, x, y, r); continue; }
                switch (l.cultura()) {
                    case MILHO -> milho(g, x, y, fase, est, r);
                    case SOJA -> soja(g, x, y, fase, est, r);
                    case CANA -> cana(g, x, y, est, r);
                    case CAFE -> cafe(g, x, y, est, r);
                }
            }
        }
        g.setClip(clip0);
        g.setColor(new Color(70, 50, 30, 90));
        g.setStroke(new BasicStroke(2f));
        g.draw(forma);
    }

    private static void palha(Graphics2D g, double x, double y, Random r) {
        g.setColor(new Color(206, 180, 110, 200));
        g.setStroke(new BasicStroke(1.1f));
        double a = r.nextDouble() * Math.PI;
        g.draw(new Line2D.Double(x, y, x + Math.cos(a) * 4, y + Math.sin(a) * 2));
    }

    private static void milho(Graphics2D g, double x, double y, double fase, Estacao est, Random r) {
        if (fase < 0.05) return;
        double alt = 6 + fase * 12;
        boolean seco = est == Estacao.OUTONO;
        Color folha = seco ? new Color(214, 184, 92) : new Color(70, 150, 52);
        Color folhaC = seco ? new Color(240, 214, 130) : new Color(126, 196, 84);
        g.setColor(new Color(0, 0, 0, 50));
        g.fill(new Ellipse2D.Double(x - 4, y - 1, 9, 4));
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(folha);
        g.draw(new Line2D.Double(x, y, x, y - alt));
        g.draw(new QuadCurve2D.Double(x, y - alt * 0.5, x - 5, y - alt * 0.7, x - 7, y - alt * 0.4));
        g.setColor(folhaC);
        g.draw(new QuadCurve2D.Double(x, y - alt * 0.7, x + 5, y - alt * 0.95, x + 7, y - alt * 0.6));
        if (fase > 0.8) {   // pendão
            g.setColor(new Color(236, 214, 140));
            g.fill(new Ellipse2D.Double(x - 1.5, y - alt - 3, 3, 4));
        }
    }

    private static void soja(Graphics2D g, double x, double y, double fase, Estacao est, Random r) {
        if (fase < 0.05) return;
        double s = 2.5 + fase * 4.5;
        Color c = est == Estacao.OUTONO ? new Color(206, 172, 70) : new Color(82, 160, 60);
        g.setColor(new Color(0, 0, 0, 45));
        g.fill(new Ellipse2D.Double(x - s + 1, y - s * 0.4 + 2, s * 2, s));
        g.setColor(c);
        g.fill(new Ellipse2D.Double(x - s, y - s * 0.7, s * 2, s * 1.3));
        g.setColor(CenarioArtista.mix(c, Color.WHITE, 0.3));
        g.fill(new Ellipse2D.Double(x - s * 0.6, y - s * 0.7, s, s * 0.6));
    }

    private static void cana(Graphics2D g, double x, double y, Estacao est, Random r) {
        double alt = est == Estacao.INVERNO ? 10 : 18;
        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(est == Estacao.INVERNO ? new Color(168, 168, 88) : new Color(84, 160, 70));
        double inc = (r.nextDouble() - 0.5) * 5;
        g.draw(new QuadCurve2D.Double(x, y, x + inc * 0.3, y - alt * 0.6, x + inc, y - alt));
        g.setColor(new Color(150, 206, 110, 180));
        g.draw(new QuadCurve2D.Double(x, y - alt * 0.6, x - 4, y - alt * 0.8, x - 6, y - alt * 0.5));
    }

    private static void cafe(Graphics2D g, double x, double y, Estacao est, Random r) {
        double s = 9;
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(x - s + 2, y - s * 0.3 + 3, s * 2, s * 1.2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - 3, y - 4), (float) (s * 1.3),
            new float[]{0f, 1f}, new Color[]{new Color(70, 140, 60), new Color(24, 74, 34)}));
        g.fill(new Ellipse2D.Double(x - s, y - s, s * 2, s * 1.8));
        // grãos: brancos (flor) na primavera, vermelhos no outono/inverno (colheita)
        Color grao = est == Estacao.PRIMAVERA ? new Color(250, 250, 245) : est == Estacao.VERAO ? new Color(120, 180, 70) : new Color(200, 40, 40);
        g.setColor(grao);
        for (int i = 0; i < 4; i++) g.fill(new Ellipse2D.Double(x - s * 0.6 + r.nextDouble() * s * 1.2, y - s * 0.6 + r.nextDouble() * s, 2.2, 2.2));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Pastos
    // ══════════════════════════════════════════════════════════════════════════

    private static void pastoChao(Graphics2D g, Campo.Pasto p) {
        Rectangle2D b = p.r();
        g.setColor(new Color(150, 196, 96, 40));
        g.fill(b);
        // trilhas de gado
        Random r = new Random(p.semente());
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(150, 124, 80, 70));
        double[] port = Campo.porteira(p);
        for (int i = 0; i < 2; i++) {
            double tx = b.getX() + 60 + r.nextDouble() * (b.getWidth() - 120), ty = b.getY() + 60 + r.nextDouble() * (b.getHeight() - 120);
            g.draw(new QuadCurve2D.Double(port[0], port[1], (port[0] + tx) / 2 + (r.nextDouble() - 0.5) * 120, (port[1] + ty) / 2, tx, ty));
        }
        // bebedouro
        double bx = b.getX() + b.getWidth() * 0.75, by = b.getY() + b.getHeight() * 0.3;
        g.setColor(MADEIRA_E);
        g.fill(new RoundRectangle2D.Double(bx - 26, by - 10, 52, 20, 8, 8));
        g.setColor(AGUA_RASA);
        g.fill(new RoundRectangle2D.Double(bx - 22, by - 7, 44, 13, 6, 6));
    }

    private static void pastoCerca(Graphics2D g, Campo.Pasto p) {
        Rectangle2D b = p.r();
        double[] port = Campo.porteira(p);
        double abre = 70;
        double[][] lados = {
            {b.getX(), b.getY(), b.getMaxX(), b.getY()}, {b.getMaxX(), b.getY(), b.getMaxX(), b.getMaxY()},
            {b.getX(), b.getMaxY(), b.getMaxX(), b.getMaxY()}, {b.getX(), b.getY(), b.getX(), b.getMaxY()}};
        for (int i = 0; i < 4; i++) {
            double[] s = lados[i];
            double comp = Math.hypot(s[2] - s[0], s[3] - s[1]);
            double dx = (s[2] - s[0]) / comp, dy = (s[3] - s[1]) / comp;
            // arames
            List<double[]> trechos = new ArrayList<>();
            if (i == p.ladoPorteira()) {
                double t0 = Math.hypot(port[0] - s[0], port[1] - s[1]);
                trechos.add(new double[]{0, t0 - abre / 2});
                trechos.add(new double[]{t0 + abre / 2, comp});
            } else trechos.add(new double[]{0, comp});
            for (double[] t : trechos) {
                g.setStroke(new BasicStroke(1.1f));
                for (int f = 0; f < 2; f++) {
                    double off = -5 - f * 5;
                    g.setColor(f == 0 ? new Color(70, 70, 70, 200) : new Color(160, 160, 160, 200));
                    g.draw(new Line2D.Double(s[0] + dx * t[0], s[1] + dy * t[0] + off, s[0] + dx * t[1], s[1] + dy * t[1] + off));
                }
                for (double d = t[0]; d <= t[1] + 0.1; d += 42) {
                    double x = s[0] + dx * d, y = s[1] + dy * d;
                    g.setColor(new Color(0, 0, 0, 60));
                    g.fill(new Ellipse2D.Double(x - 3, y - 1, 7, 4));
                    g.setColor(MADEIRA);
                    g.fill(new RoundRectangle2D.Double(x - 2.5, y - 14, 5, 15, 2, 2));
                    g.setColor(MADEIRA_C);
                    g.fill(new Rectangle2D.Double(x - 2.5, y - 14, 2, 15));
                }
            }
            if (i == p.ladoPorteira()) {   // porteira aberta (folha de madeira encostada)
                double t0 = Math.hypot(port[0] - s[0], port[1] - s[1]) - abre / 2;
                double x = s[0] + dx * t0, y = s[1] + dy * t0;
                double ang = Math.atan2(dy, dx) - 1.1;
                Graphics2D gp = (Graphics2D) g.create();
                gp.translate(x, y);
                gp.rotate(ang);
                gp.setColor(MADEIRA_E);
                gp.setStroke(new BasicStroke(3f));
                for (int k = 0; k < 3; k++) gp.draw(new Line2D.Double(0, -4 - k * 5, 44, -4 - k * 5));
                gp.draw(new Line2D.Double(0, -4, 44, -14));
                gp.dispose();
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Água
    // ══════════════════════════════════════════════════════════════════════════

    private static void lagoa(Graphics2D g, Campo.Lagoa l) {
        Shape f = l.forma();
        Rectangle2D b = f.getBounds2D();
        g.setStroke(new BasicStroke(18f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(AREIA.getRed(), AREIA.getGreen(), AREIA.getBlue(), 200));
        g.draw(f);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(b.getCenterX(), b.getCenterY()), (float) (Math.max(b.getWidth(), b.getHeight()) * 0.55),
            new float[]{0f, 0.7f, 1f}, new Color[]{AGUA_FUN, new Color(48, 128, 186), AGUA_RASA}));
        g.fill(f);
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(255, 255, 255, 70));
        Random r = new Random((long) (b.getX() * 31 + b.getY()));
        for (int i = 0; i < 6; i++) {
            double x = b.getX() + b.getWidth() * (0.25 + r.nextDouble() * 0.5), y = b.getY() + b.getHeight() * (0.25 + r.nextDouble() * 0.5);
            g.draw(new Arc2D.Double(x - 14, y - 4, 28, 8, 20, 140, Arc2D.OPEN));
        }
        // vitórias-régias e taboas
        for (int i = 0; i < 5; i++) {
            double x = b.getX() + b.getWidth() * (0.2 + r.nextDouble() * 0.6), y = b.getY() + b.getHeight() * (0.2 + r.nextDouble() * 0.6);
            if (!f.contains(x, y)) continue;
            g.setColor(new Color(70, 150, 70));
            g.fill(new Arc2D.Double(x - 7, y - 5, 14, 10, 30, 320, Arc2D.PIE));
        }
        for (int i = 0; i < 10; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double x = b.getCenterX() + Math.cos(a) * b.getWidth() * 0.5, y = b.getCenterY() + Math.sin(a) * b.getHeight() * 0.5;
            taboa(g, x, y, r);
        }
    }

    private static void taboa(Graphics2D g, double x, double y, Random r) {
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int k = 0; k < 4; k++) {
            double dx = (r.nextDouble() - 0.5) * 8, alt = 12 + r.nextDouble() * 10;
            g.setColor(new Color(62 + r.nextInt(30), 124 + r.nextInt(30), 52));
            g.draw(new QuadCurve2D.Double(x + dx, y, x + dx, y - alt * 0.6, x + dx * 1.4, y - alt));
            if (k == 0) { g.setColor(new Color(110, 70, 36)); g.fill(new RoundRectangle2D.Double(x + dx * 1.4 - 1.5, y - alt - 5, 3, 7, 2, 2)); }
        }
    }

    private static void rio(Graphics2D g, Shape rio, Rectangle2D vis) {
        g.setStroke(new BasicStroke(22f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(150, 128, 86, 210));
        g.draw(rio);
        g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(AREIA);
        g.draw(rio);
        Rectangle2D b = rio.getBounds2D();
        g.setPaint(new GradientPaint((float) b.getX(), 0, AGUA_RASA, (float) b.getCenterX(), 0, AGUA_FUN, true));
        g.fill(rio);
        // correnteza
        Shape clip0 = g.getClip();
        g.clip(rio);
        g.setColor(new Color(255, 255, 255, 60));
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Random r = new Random(5);
        for (double y = Math.floor(vis.getY() / 40) * 40; y < vis.getMaxY(); y += 40) {
            for (double x = b.getX(); x < b.getMaxX(); x += 30) {
                if (!rio.contains(x, y)) continue;
                double dx = ((int) (x * 7 + y * 13) % 11) - 5;
                g.draw(new QuadCurve2D.Double(x + dx, y, x + dx + 4, y + 10, x + dx, y + 20));
            }
        }
        g.setClip(clip0);
        for (double y = Math.floor(vis.getY() / 90) * 90; y < vis.getMaxY(); y += 90) {
            for (int lado = 0; lado < 2; lado++) {
                double x = lado == 0 ? b.getX() : b.getMaxX();
                // acha a margem varrendo a linha
                double passo = lado == 0 ? 3 : -3;
                for (int k = 0; k < 200; k++, x += passo) if (rio.contains(x, y)) break;
                taboa(g, x - passo * 3, y + 4, r);
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Estradas e pontes
    // ══════════════════════════════════════════════════════════════════════════

    private static void estradas(Graphics2D g, Campo c, Rectangle2D vis) {
        List<Campo.Estrada> vistas = new ArrayList<>();
        for (Campo.Estrada e : c.estradas) if (e.caminho().getBounds2D().intersects(expandir(vis, 80))) vistas.add(e);
        for (Campo.Estrada e : vistas) {   // capim pisado em volta
            g.setStroke(new BasicStroke((float) (e.largura() + 26), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(120, 120, 64, 100));
            g.draw(e.caminho());
        }
        for (Campo.Estrada e : vistas) {   // beirada escura
            g.setStroke(new BasicStroke((float) (e.largura() + 7), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(TERRA_ESC);
            g.draw(e.caminho());
        }
        g.setPaint(MundoArtista.terra());
        for (Campo.Estrada e : vistas) {
            g.setStroke(new BasicStroke((float) e.largura(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(e.caminho());
        }
        // marcas de roda (duas trilhas) e o capim do meio nas principais
        for (Campo.Estrada e : vistas) {
            if (!e.principal()) continue;
            g.setStroke(new BasicStroke(34f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(132, 100, 62, 120));
            g.draw(e.caminho());
            g.setStroke(new BasicStroke(20f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setPaint(MundoArtista.terra());
            g.draw(e.caminho());
            g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{14, 9}, 0));
            g.setColor(new Color(110, 150, 70, 150));
            g.draw(e.caminho());
        }
    }

    private static void ponte(Graphics2D g, Campo.Ponte p) {
        Graphics2D d = (Graphics2D) g.create();
        d.translate(p.cx(), p.cy());
        d.rotate(p.angulo());
        double c = p.comprimento(), w = p.largura();
        d.setColor(new Color(0, 0, 0, 70));
        d.fill(new Rectangle2D.Double(-c / 2 + 3, -w / 2 + 6, c, w));
        d.setColor(MADEIRA);
        d.fill(new Rectangle2D.Double(-c / 2, -w / 2, c, w));
        d.setStroke(new BasicStroke(1.2f));
        for (double x = -c / 2 + 6; x < c / 2; x += 11) {
            d.setColor(MADEIRA_E);
            d.draw(new Line2D.Double(x, -w / 2, x, w / 2));
            d.setColor(new Color(MADEIRA_C.getRed(), MADEIRA_C.getGreen(), MADEIRA_C.getBlue(), 110));
            d.draw(new Line2D.Double(x + 2, -w / 2, x + 2, w / 2));
        }
        for (int lado = -1; lado <= 1; lado += 2) {   // corrimão
            double y = lado * (w / 2 - 3);
            d.setColor(MADEIRA_E);
            d.fill(new Rectangle2D.Double(-c / 2, y - 3, c, 6));
            d.setColor(MADEIRA_C);
            d.fill(new Rectangle2D.Double(-c / 2, y - 3, c, 2));
            for (double x = -c / 2; x <= c / 2; x += c / 4) {
                d.setColor(MADEIRA_E);
                d.fill(new Rectangle2D.Double(x - 3, y - 4, 6, 8));
            }
        }
        d.dispose();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Coisas
    // ══════════════════════════════════════════════════════════════════════════

    private static void pedra(Graphics2D g, Campo.Coisa k) {
        double s = k.tam(), x = k.x(), y = k.y();
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(x - s * 0.9 + 3, y - s * 0.3 + 3, s * 1.9, s * 0.9));
        Path2D p = new Path2D.Double();
        Random r = new Random(k.semente());
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2 / 9, rr = s * (0.75 + r.nextDouble() * 0.3);
            double px = x + Math.cos(a) * rr, py = y - s * 0.25 + Math.sin(a) * rr * 0.6;
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.closePath();
        g.setPaint(new GradientPaint((float) (x - s), (float) (y - s), new Color(196, 192, 182), (float) (x + s), (float) (y + s * 0.5), new Color(110, 106, 98)));
        g.fill(p);
        g.setColor(new Color(80, 78, 72));
        g.setStroke(new BasicStroke(1f));
        g.draw(p);
        g.setColor(new Color(100, 140, 70, 120));
        g.fill(new Ellipse2D.Double(x - s * 0.5, y - s * 0.75, s * 0.6, s * 0.3));
    }

    private static void moita(Graphics2D g, Campo.Coisa k) {
        Random r = new Random(k.semente());
        double s = k.tam(), x = k.x(), y = k.y();
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(x - s * 1.1 + 4, y - s * 0.3 + 4, s * 2.3, s * 1.1));
        int n = 3 + r.nextInt(3);
        Color[] cor = MATA_CORES[r.nextInt(MATA_CORES.length)];
        for (int i = 0; i < n; i++) {
            double bx = x + (r.nextDouble() - 0.5) * s * 1.2, by = y - s * 0.4 + (r.nextDouble() - 0.5) * s * 0.6;
            double br = s * (0.45 + r.nextDouble() * 0.3);
            g.setColor(cor[2]);
            g.fill(new Ellipse2D.Double(bx - br - 1, by - br - 1, br * 2 + 2, br * 2 + 2));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(bx - br * 0.4, by - br * 0.5), (float) (br * 1.4),
                new float[]{0f, 0.55f, 1f}, cor));
            g.fill(new Ellipse2D.Double(bx - br, by - br, br * 2, br * 2));
        }
        if (r.nextInt(4) == 0) {   // frutinhas
            g.setColor(r.nextBoolean() ? new Color(220, 40, 60) : new Color(250, 220, 90));
            for (int i = 0; i < 5; i++) g.fill(new Ellipse2D.Double(x + (r.nextDouble() - 0.5) * s * 1.4, y - s * 0.7 + r.nextDouble() * s * 0.6, 2.6, 2.6));
        }
    }

    private static void toco(Graphics2D g, Campo.Coisa k) {
        double s = k.tam(), x = k.x(), y = k.y();
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(x - s * 0.8 + 2, y - s * 0.2 + 2, s * 1.7, s * 0.8));
        g.setColor(new Color(110, 72, 38));
        g.fill(new Rectangle2D.Double(x - s * 0.7, y - s * 0.6, s * 1.4, s * 0.6));
        g.setColor(new Color(196, 156, 104));
        g.fill(new Ellipse2D.Double(x - s * 0.7, y - s * 0.95, s * 1.4, s * 0.7));
        g.setColor(new Color(150, 110, 66));
        g.setStroke(new BasicStroke(0.9f));
        g.draw(new Ellipse2D.Double(x - s * 0.4, y - s * 0.8, s * 0.8, s * 0.4));
    }

    private static void feno(Graphics2D g, Campo.Coisa k) {
        double s = k.tam(), x = k.x(), y = k.y();
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(x - s + 4, y - s * 0.3 + 4, s * 2, s * 1.1));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - s * 0.3, y - s * 0.6), (float) (s * 1.3),
            new float[]{0f, 1f}, new Color[]{new Color(246, 220, 140), new Color(190, 150, 70)}));
        g.fill(new Ellipse2D.Double(x - s, y - s, s * 2, s * 1.6));
        g.setColor(new Color(160, 120, 50));
        g.setStroke(new BasicStroke(1.1f));
        for (int i = 1; i < 4; i++) g.draw(new Ellipse2D.Double(x - s * i / 4.0, y - s * 0.2 - s * i * 0.2, s * i / 2.0, s * i * 0.4));
    }

    private static void espantalho(Graphics2D g, Campo.Coisa k) {
        double x = k.x(), y = k.y();
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(x - 12, y - 3, 26, 8));
        g.setColor(MADEIRA_E);
        g.setStroke(new BasicStroke(3f));
        g.draw(new Line2D.Double(x, y, x, y - 34));
        g.draw(new Line2D.Double(x - 16, y - 24, x + 16, y - 24));
        g.setColor(new Color(60, 100, 170));
        g.fill(new RoundRectangle2D.Double(x - 9, y - 28, 18, 16, 5, 5));
        g.setColor(new Color(200, 70, 50));
        g.fill(new Rectangle2D.Double(x - 9, y - 22, 18, 3));
        g.setColor(new Color(232, 200, 130));
        g.fill(new Ellipse2D.Double(x - 6, y - 40, 12, 12));
        g.setColor(new Color(186, 150, 70));
        g.fill(new Ellipse2D.Double(x - 11, y - 41, 22, 6));
        g.fill(new Ellipse2D.Double(x - 6, y - 46, 12, 8));
        g.setColor(new Color(236, 214, 130));
        g.setStroke(new BasicStroke(1f));
        for (int i = -1; i <= 1; i += 2) g.draw(new Line2D.Double(x + i * 16, y - 24, x + i * 19, y - 20));
    }

    private static void casa(Graphics2D g, Campo.Casa k) {
        double x = k.x(), y = k.y(), w = k.w(), h = k.h();
        Random r = new Random(k.semente());
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Rectangle2D.Double(x + 8, y + 10, w, h));
        // terreirinho de terra na frente
        g.setColor(new Color(170, 140, 96, 150));
        g.fill(new Ellipse2D.Double(x + w * 0.2, y + h - 10, w * 0.6, 34));
        // parede (fachada)
        double parede = h * 0.42;
        g.setColor(new Color(214, 196, 160));
        g.fill(new Rectangle2D.Double(x + 4, y + h - parede, w - 8, parede));
        g.setColor(new Color(170, 150, 116));
        g.fill(new Rectangle2D.Double(x + 4, y + h - parede, w - 8, 4));
        // telhado de duas águas (cerâmica velha)
        double th = h - parede + 4;
        Color telha = r.nextBoolean() ? new Color(176, 84, 54) : new Color(150, 96, 70);
        g.setColor(telha);
        g.fill(new Rectangle2D.Double(x, y, w, th / 2));
        g.setColor(CenarioArtista.mix(telha, Color.BLACK, 0.25));
        g.fill(new Rectangle2D.Double(x, y + th / 2, w, th / 2));
        g.setColor(CenarioArtista.mix(telha, Color.BLACK, 0.4));
        g.setStroke(new BasicStroke(1f));
        for (double ty = y + 6; ty < y + th; ty += 7) g.draw(new Line2D.Double(x, ty, x + w, ty));
        g.setColor(CenarioArtista.mix(telha, Color.WHITE, 0.2));
        g.fill(new Rectangle2D.Double(x, y + th / 2 - 2, w, 4));
        // telhas faltando / musgo
        for (int i = 0; i < 4; i++) {
            g.setColor(r.nextBoolean() ? new Color(90, 120, 60, 150) : new Color(60, 40, 30, 150));
            g.fill(new Rectangle2D.Double(x + r.nextDouble() * (w - 14), y + r.nextDouble() * (th - 8), 12, 6));
        }
        // chaminé
        g.setColor(new Color(130, 110, 96));
        g.fill(new Rectangle2D.Double(x + w * 0.72, y + 6, 12, 16));
        // porta e janelas
        g.setColor(MADEIRA_E);
        g.fill(new Rectangle2D.Double(x + w / 2 - 9, y + h - parede + 10, 18, parede - 10));
        g.setColor(new Color(60, 80, 100));
        g.fill(new Rectangle2D.Double(x + 14, y + h - parede + 10, 18, 14));
        g.fill(new Rectangle2D.Double(x + w - 32, y + h - parede + 10, 18, 14));
        g.setColor(MADEIRA);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Rectangle2D.Double(x + 14, y + h - parede + 10, 18, 14));
        g.draw(new Rectangle2D.Double(x + w - 32, y + h - parede + 10, 18, 14));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Etapa 9: as regiões do anel
    // ══════════════════════════════════════════════════════════════════════════

    /** Número "ao acaso" fixo para a célula (i, j): o mesmo em qualquer azulejo. */
    private static double h(long i, long j, int s) {
        long x = i * 73856093L ^ j * 19349663L ^ s * 83492791L;
        x ^= (x >>> 13); x *= 0x5bd1e995L; x ^= (x >>> 15);
        return (x & 0xffffff) / (double) 0x1000000;
    }

    // Cor de cada bioma por cima da grama: {r, g, b, alfa} (na ordem de Mundo.Bioma)
    private static final int[][] COR_BIOMA = {
        {212, 180, 86, 125},   // cerrado: capim dourado
        {22, 60, 30, 150},     // mata atlântica: chão escuro e úmido
        {46, 122, 104, 100},   // pantanal: verde molhado
        {150, 130, 100, 145},  // serra: cascalho
        {170, 216, 100, 85},   // pampa: campo verde-claro
        {204, 178, 128, 160},  // caatinga: chão seco
    };

    private static Campo corBiomaDe;
    private static BufferedImage corBioma;

    /**
     * Imagem pequena (1 px = 1 célula do mapa de biomas) com a cor de cada bioma, borrada para
     * a passagem de um bioma para o outro ficar suave. É esticada por cima da grama.
     */
    private static synchronized BufferedImage corDosBiomas(Campo c) {
        if (corBiomaDe == c) return corBioma;
        int w = c.biomaLargura(), h = c.biomaAltura();
        float[][] ch = new float[4][w * h];   // pré-multiplicado: r*a, g*a, b*a, a
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) {
                int cod = c.codigoBioma(i, j);
                if (cod == 0) continue;
                int[] k = COR_BIOMA[cod - 1];
                float a = k[3] / 255f;
                int p = j * w + i;
                ch[0][p] = k[0] * a; ch[1][p] = k[1] * a; ch[2][p] = k[2] * a; ch[3][p] = a;
            }
        for (int passada = 0; passada < 3; passada++) for (float[] v : ch) borrar(v, w, h, 3);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int p = 0; p < w * h; p++) {
            float a = ch[3][p];
            if (a <= 0.004f) continue;
            int r = Math.min(255, Math.round(ch[0][p] / a)), g = Math.min(255, Math.round(ch[1][p] / a)), b = Math.min(255, Math.round(ch[2][p] / a));
            img.setRGB(p % w, p / w, (Math.min(255, Math.round(a * 255)) << 24) | (r << 16) | (g << 8) | b);
        }
        corBioma = img;
        corBiomaDe = c;
        return img;
    }

    /** Borrão simples (média numa caixa de lado 2r+1), na horizontal e na vertical. */
    private static void borrar(float[] v, int w, int h, int r) {
        float[] t = new float[v.length];
        for (int j = 0; j < h; j++) {
            float soma = 0; int n = 0;
            for (int i = -r; i <= r; i++) if (i >= 0 && i < w) { soma += v[j * w + i]; n++; }
            for (int i = 0; i < w; i++) {
                t[j * w + i] = soma / n;
                int sai = i - r, entra = i + r + 1;
                if (sai >= 0) { soma -= v[j * w + sai]; n--; }
                if (entra < w) { soma += v[j * w + entra]; n++; }
            }
        }
        for (int i = 0; i < w; i++) {
            float soma = 0; int n = 0;
            for (int j = -r; j <= r; j++) if (j >= 0 && j < h) { soma += t[j * w + i]; n++; }
            for (int j = 0; j < h; j++) {
                v[j * w + i] = soma / n;
                int sai = j - r, entra = j + r + 1;
                if (sai >= 0) { soma -= t[sai * w + i]; n--; }
                if (entra < h) { soma += t[entra * w + i]; n++; }
            }
        }
    }

    /**
     * Chão de cada bioma: a cor (suave) e os detalhes miúdos — folhas na mata, capim dourado no
     * cerrado, cascalho na serra, poças e capim molhado no pantanal, capim baixo no pampa e chão
     * rachado com pedrinhas na caatinga. Perto da fronteira os detalhes se misturam.
     */
    private static void chaoDosBiomas(Graphics2D g, Campo c, Rectangle2D vis) {
        BufferedImage cor = corDosBiomas(c);
        Object interp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(cor, 0, 0, cor.getWidth() * Campo.BC, cor.getHeight() * Campo.BC, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interp == null ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : interp);

        Rectangle2D a = expandir(vis, 40);
        int p = 28;
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (long j = (long) Math.floor(a.getY() / p); j * p < a.getMaxY(); j++)
            for (long i = (long) Math.floor(a.getX() / p); i * p < a.getMaxX(); i++) {
                double q = h(i, j, 1);
                double x = i * p + h(i, j, 2) * p, y = j * p + h(i, j, 3) * p;
                // tremida na consulta: na fronteira os detalhes dos dois biomas se misturam
                backend.Mundo.Bioma b = c.biomaEm(x + (h(i, j, 12) - 0.5) * 120, y + (h(i, j, 13) - 0.5) * 120);
                if (b == null) continue;
                switch (b) {
                    case MATA -> {
                        if (q > 0.55) continue;
                        int k = (int) (q * 100) % 4;
                        g.setColor(k == 0 ? new Color(120, 86, 40, 150) : k == 1 ? new Color(150, 110, 50, 130) : k == 2 ? new Color(70, 100, 40, 140) : new Color(96, 70, 34, 140));
                        g.fill(new Ellipse2D.Double(x - 3, y - 1.5, 6 + q * 4, 3 + q * 2));
                    }
                    case CERRADO -> {
                        if (q > 0.62) continue;
                        g.setColor(q < 0.2 ? new Color(160, 130, 50, 160) : new Color(232, 204, 110, 150));
                        g.draw(new Line2D.Double(x, y, x - 3 + q * 6, y - 7));
                        g.draw(new Line2D.Double(x + 2, y, x + 4, y - 6));
                    }
                    case SERRA -> {
                        if (q < 0.16) {   // laje de pedra aparecendo
                            g.setColor(new Color(128, 122, 112, 120));
                            g.fill(new Ellipse2D.Double(x - 14, y - 6, 28 + q * 40, 12 + q * 16));
                        } else if (q < 0.7) {   // cascalho
                            g.setColor(q < 0.45 ? new Color(110, 100, 88, 170) : new Color(186, 176, 160, 160));
                            g.fill(new Ellipse2D.Double(x, y, 3 + q * 3, 2 + q * 2));
                        }
                    }
                    case PANTANAL -> {
                        if (q < 0.07) {   // poça rasa
                            double w = 14 + q * 160, hh = 6 + q * 60;
                            g.setColor(new Color(70, 110, 80, 120));
                            g.fill(new Ellipse2D.Double(x - w / 2 - 2, y - hh / 2 - 1, w + 4, hh + 2));
                            g.setColor(new Color(96, 160, 196, 170));
                            g.fill(new Ellipse2D.Double(x - w / 2, y - hh / 2, w, hh));
                            g.setColor(new Color(210, 236, 250, 120));
                            g.fill(new Ellipse2D.Double(x - w / 4, y - hh / 3, w / 3, hh / 4));
                        } else if (q < 0.5) {
                            g.setColor(q < 0.25 ? new Color(40, 104, 70, 170) : new Color(84, 150, 92, 150));
                            g.draw(new Line2D.Double(x, y, x - 2 + q * 4, y - 8));
                            g.draw(new Line2D.Double(x + 2, y, x + 3, y - 6));
                        }
                    }
                    case PAMPA -> {
                        if (q < 0.5) {
                            g.setColor(q < 0.18 ? new Color(120, 176, 70, 150) : new Color(196, 232, 130, 140));
                            g.draw(new Line2D.Double(x, y, x - 1 + q * 2, y - 4));
                        } else if (q < 0.53) {
                            g.setColor(q < 0.515 ? new Color(250, 250, 246, 200) : new Color(250, 226, 90, 200));
                            g.fill(new Ellipse2D.Double(x - 1.5, y - 1.5, 3, 3));
                        }
                    }
                    case CAATINGA -> {
                        if (q < 0.09) {   // chão rachado
                            g.setColor(new Color(130, 104, 70, 150));
                            double ang = q * 70;
                            double x2 = x + Math.cos(ang) * 14, y2 = y + Math.sin(ang) * 8;
                            g.draw(new Line2D.Double(x, y, x2, y2));
                            g.draw(new Line2D.Double(x2, y2, x2 + 7, y2 - 5));
                            g.draw(new Line2D.Double(x2, y2, x2 + 4, y2 + 7));
                        } else if (q < 0.45) {   // pedrinhas
                            g.setColor(q < 0.25 ? new Color(150, 128, 100, 170) : new Color(226, 210, 176, 160));
                            g.fill(new Ellipse2D.Double(x, y, 2.5 + q * 3, 2 + q * 2));
                        } else if (q < 0.56) {   // capim seco
                            g.setColor(new Color(196, 166, 104, 160));
                            g.draw(new Line2D.Double(x, y, x - 2, y - 6));
                            g.draw(new Line2D.Double(x + 2, y, x + 3, y - 5));
                        }
                    }
                }
            }
        g.setStroke(new BasicStroke(1f));
    }

    /** Mandacaru: o cacto da caatinga (tronco e braços para cima). */
    private static void cacto(Graphics2D g, Campo.Coisa k) {
        Random r = new Random(k.semente());
        double x = k.x(), y = k.y(), alt = k.tam() * 2.6, w = Math.max(6, k.tam() * 0.42);
        g.setColor(new Color(0, 0, 0, 55));
        g.fill(new Ellipse2D.Double(x - w * 1.6 + 6, y - 4, w * 3.2, 9));
        Color esc = new Color(40, 98, 64), med = new Color(64, 136, 84), cla = new Color(120, 182, 120);
        int bracos = 1 + r.nextInt(3);
        for (int b = 0; b < bracos; b++) {
            int lado = b % 2 == 0 ? 1 : -1;
            double by = y - alt * (0.35 + r.nextDouble() * 0.25), bx = x + lado * w * 1.5, topo = by - alt * (0.25 + r.nextDouble() * 0.2);
            Path2D br = new Path2D.Double();
            br.moveTo(x, by + w * 0.4);
            br.lineTo(bx - lado * w * 0.1, by + w * 0.4);
            br.quadTo(bx + lado * w * 0.4, by + w * 0.4, bx + lado * w * 0.4, by - w * 0.2);
            br.lineTo(bx + lado * w * 0.4, topo);
            br.quadTo(bx, topo - w * 0.6, bx - lado * w * 0.4, topo);
            br.lineTo(bx - lado * w * 0.4, by - w * 0.4);
            br.lineTo(x, by - w * 0.4);
            br.closePath();
            g.setColor(esc);
            g.fill(br);
            g.setColor(med);
            g.fill(new RoundRectangle2D.Double(bx - w * 0.22, topo + 2, w * 0.36, by - topo - 2, w * 0.3, w * 0.3));
        }
        RoundRectangle2D tronco = new RoundRectangle2D.Double(x - w / 2, y - alt, w, alt, w, w);
        g.setColor(esc);
        g.fill(new RoundRectangle2D.Double(x - w / 2 - 1, y - alt - 1, w + 2, alt + 2, w, w));
        g.setColor(med);
        g.fill(tronco);
        g.setColor(cla);
        g.fill(new RoundRectangle2D.Double(x - w * 0.3, y - alt + 3, w * 0.22, alt - 6, w * 0.2, w * 0.2));
        g.setColor(new Color(30, 70, 44, 160));
        g.setStroke(new BasicStroke(0.8f));
        g.draw(new Line2D.Double(x + w * 0.1, y - alt + 4, x + w * 0.1, y - 2));
        if (r.nextInt(3) == 0) {   // florzinha no topo
            g.setColor(new Color(240, 240, 236));
            g.fill(new Ellipse2D.Double(x - 3, y - alt - 4, 6, 5));
        }
        g.setStroke(new BasicStroke(1f));
    }

    /** Touceira de brejo (pantanal): terra molhada e taboas. */
    private static void brejo(Graphics2D g, Campo.Coisa k) {
        Random r = new Random(k.semente());
        double s = k.tam();
        g.setColor(new Color(50, 90, 60, 90));
        g.fill(new Ellipse2D.Double(k.x() - s * 0.8, k.y() - s * 0.3, s * 1.6, s * 0.6));
        int n = 1 + r.nextInt(2);
        for (int i = 0; i < n; i++) taboa(g, k.x() + (r.nextDouble() - 0.5) * s, k.y() + (r.nextDouble() - 0.5) * s * 0.3, r);
    }

    /** Capim baixo e fofo do pampa. */
    private static void capimBaixo(Graphics2D g, Campo.Coisa k) {
        Random r = new Random(k.semente());
        g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int n = (int) (k.tam() * 0.9);
        for (int i = 0; i < n; i++) {
            double x = k.x() + (r.nextDouble() - 0.5) * k.tam() * 1.6, y = k.y() + (r.nextDouble() - 0.5) * k.tam() * 0.7;
            double alt = 3 + r.nextDouble() * 4, inc = (r.nextDouble() - 0.5) * 4;
            g.setColor(r.nextInt(3) == 0 ? new Color(206, 236, 140, 200) : new Color(110, 170, 66, 200));
            g.draw(new Line2D.Double(x, y, x + inc, y - alt));
        }
    }

    /** Mato seco da caatinga (cor de palha). */
    private static void matoSeco(Graphics2D g, Campo.Coisa k) {
        Random r = new Random(k.semente());
        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int n = (int) (k.tam() * 0.9);
        for (int i = 0; i < n; i++) {
            double x = k.x() + (r.nextDouble() - 0.5) * k.tam() * 1.6, y = k.y() + (r.nextDouble() - 0.5) * k.tam() * 0.8;
            double alt = 5 + r.nextDouble() * 7, inc = (r.nextDouble() - 0.5) * 6;
            g.setColor(r.nextInt(3) == 0 ? new Color(214, 190, 130, 210) : new Color(156, 126, 80, 210));
            g.draw(new QuadCurve2D.Double(x, y, x + inc * 0.3, y - alt * 0.6, x + inc, y - alt));
        }
    }

    /** O lago grande: areia em volta, água funda no meio, ondinhas e vitórias-régias. */
    private static void lagoGrande(Graphics2D g, Campo c, Rectangle2D vis) {
        Shape f = c.lagoGrande;
        if (f == null || !f.getBounds2D().intersects(expandir(vis, 160))) return;
        g.setStroke(new BasicStroke(130f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(AREIA.getRed(), AREIA.getGreen(), AREIA.getBlue(), 120));
        g.draw(f);
        g.setStroke(new BasicStroke(70f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(214, 192, 140));
        g.draw(f);
        g.setStroke(new BasicStroke(22f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(150, 128, 86, 220));
        g.draw(f);
        Rectangle2D b = f.getBounds2D();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(b.getCenterX(), b.getCenterY()), (float) (Math.max(b.getWidth(), b.getHeight()) * 0.5),
            new float[]{0f, 0.75f, 1f}, new Color[]{new Color(18, 66, 130), AGUA_FUN, AGUA_RASA}));
        g.fill(f);
        Shape clip0 = g.getClip();
        g.clip(f);
        g.setColor(new Color(255, 255, 255, 70));
        g.setStroke(new BasicStroke(2f));
        int p = 70;
        for (long j = (long) Math.floor(vis.getY() / p); j * p < vis.getMaxY(); j++)
            for (long i = (long) Math.floor(vis.getX() / p); i * p < vis.getMaxX(); i++) {
                double q = h(i, j, 11);
                double x = i * p + h(i, j, 12) * p, y = j * p + h(i, j, 13) * p;
                if (q < 0.5) g.draw(new Arc2D.Double(x - 14, y - 4, 28, 8, 20, 140, Arc2D.OPEN));
                else if (q > 0.97) {   // vitória-régia
                    g.setColor(new Color(70, 150, 70));
                    g.fill(new Arc2D.Double(x - 12, y - 8, 24, 16, 30, 320, Arc2D.PIE));
                    g.setColor(new Color(255, 255, 255, 70));
                }
            }
        g.setClip(clip0);
        Random r = new Random(9);
        for (int i = 0; i < 90; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double x = b.getCenterX() + Math.cos(ang) * b.getWidth() * 0.5, y = b.getCenterY() + Math.sin(ang) * b.getHeight() * 0.5;
            if (perto(vis, x, y, 40)) taboa(g, x, y, r);
        }
    }

    /** Píer de tábuas entrando no lago, com estacas e uma canoa amarrada. */
    private static void pier(Graphics2D g, Rectangle2D p) {
        double x = p.getX(), y = p.getY(), w = p.getWidth(), hh = p.getHeight();
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Rectangle2D.Double(x + 4, y + 8, w, hh));
        for (double sx = x + 20; sx < x + w; sx += 60) {
            g.setColor(MADEIRA_E);
            g.fill(new Rectangle2D.Double(sx - 3, y + hh - 2, 6, 12));
            g.fill(new Rectangle2D.Double(sx - 3, y - 6, 6, 8));
        }
        g.setColor(MADEIRA);
        g.fill(new Rectangle2D.Double(x, y, w, hh));
        g.setStroke(new BasicStroke(1.2f));
        for (double sx = x + 8; sx < x + w; sx += 12) {
            g.setColor(MADEIRA_E);
            g.draw(new Line2D.Double(sx, y, sx, y + hh));
            g.setColor(new Color(MADEIRA_C.getRed(), MADEIRA_C.getGreen(), MADEIRA_C.getBlue(), 110));
            g.draw(new Line2D.Double(sx + 2, y, sx + 2, y + hh));
        }
        // canoa amarrada do lado de baixo, na ponta
        double cx = x + w - 70, cy = y + hh + 26;
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(cx - 46, cy - 6, 96, 22));
        g.setColor(new Color(150, 84, 44));
        g.fill(new Ellipse2D.Double(cx - 48, cy - 13, 96, 24));
        g.setColor(new Color(96, 54, 28));
        g.fill(new Ellipse2D.Double(cx - 40, cy - 8, 80, 14));
        g.setColor(new Color(176, 110, 60));
        g.fill(new Rectangle2D.Double(cx - 18, cy - 9, 5, 16));
        g.fill(new Rectangle2D.Double(cx + 14, cy - 9, 5, 16));
        g.setColor(new Color(220, 200, 150));
        g.setStroke(new BasicStroke(1f));
        g.draw(new QuadCurve2D.Double(cx + 30, cy - 6, cx + 40, y + hh + 4, x + w - 20, y + hh - 4));
    }

    /** Cupinzeiro: monte de barro vermelho, alto e cheio de furinhos. */
    private static void cupim(Graphics2D g, Campo.Coisa k) {
        double s = k.tam(), x = k.x(), y = k.y();
        Random r = new Random(k.semente());
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(x - s + 4, y - s * 0.3 + 3, s * 2.1, s * 0.8));
        Path2D p = new Path2D.Double();
        p.moveTo(x - s, y);
        p.curveTo(x - s * 0.9, y - s * 1.2, x - s * 0.4, y - s * 2.4, x - s * 0.1, y - s * 2.6);
        p.curveTo(x + s * 0.3, y - s * 2.3, x + s * 0.5, y - s * 1.6, x + s * 0.55, y - s * 1.4);
        p.curveTo(x + s * 0.9, y - s * 1.2, x + s, y - s * 0.5, x + s, y);
        p.closePath();
        g.setPaint(new GradientPaint((float) (x - s), (float) (y - s), new Color(206, 128, 82), (float) (x + s), (float) y, new Color(140, 76, 44)));
        g.fill(p);
        g.setColor(new Color(110, 60, 34));
        g.setStroke(new BasicStroke(1f));
        g.draw(p);
        for (int i = 0; i < 6; i++) {
            g.setColor(new Color(80, 40, 22, 160));
            g.fill(new Ellipse2D.Double(x - s * 0.6 + r.nextDouble() * s * 1.1, y - s * 2 + r.nextDouble() * s * 1.8, 2.4, 2));
        }
        g.setColor(new Color(110, 140, 60, 140));
        g.fill(new Ellipse2D.Double(x - s * 0.8, y - s * 0.25, s * 0.5, s * 0.25));
    }

    /** Rochedo da serra: blocos de pedra empilhados com musgo. */
    private static void rocha(Graphics2D g, Campo.Coisa k) {
        double s = k.tam(), x = k.x(), y = k.y();
        Random r = new Random(k.semente());
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(x - s * 1.05 + 8, y - s * 0.45 + 8, s * 2.2, s * 1.0));
        int n = 3 + r.nextInt(3);
        double[][] blocos = new double[n][];
        for (int i = 0; i < n; i++) {
            double bx = x + (r.nextDouble() - 0.5) * s * 1.1, by = y - s * 0.2 - r.nextDouble() * s * 0.5;
            blocos[i] = new double[]{bx, by, s * (0.45 + r.nextDouble() * 0.35)};
        }
        java.util.Arrays.sort(blocos, (p1, p2) -> Double.compare(p1[1], p2[1]));
        for (double[] b : blocos) {
            Path2D p = new Path2D.Double();
            Random rb = new Random((long) (b[0] * 13 + b[1]));
            for (int i = 0; i < 7; i++) {
                double ang = i * Math.PI * 2 / 7, rr = b[2] * (0.8 + rb.nextDouble() * 0.3);
                double px = b[0] + Math.cos(ang) * rr, py = b[1] + Math.sin(ang) * rr * 0.75;
                if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
            }
            p.closePath();
            g.setPaint(new GradientPaint((float) (b[0] - b[2]), (float) (b[1] - b[2]), new Color(190, 184, 172), (float) (b[0] + b[2]), (float) (b[1] + b[2] * 0.6), new Color(102, 96, 88)));
            g.fill(p);
            g.setColor(new Color(76, 72, 66));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(p);
            g.setColor(new Color(255, 255, 255, 50));
            g.draw(new Line2D.Double(b[0] - b[2] * 0.5, b[1] - b[2] * 0.4, b[0] + b[2] * 0.1, b[1] - b[2] * 0.55));
            g.setColor(new Color(96, 130, 64, 150));
            g.fill(new Ellipse2D.Double(b[0] - b[2] * 0.6, b[1] - b[2] * 0.7, b[2] * 0.6, b[2] * 0.22));
        }
    }

    /** Folhas secas no chão da mata. */
    private static void folhas(Graphics2D g, Campo.Coisa k) {
        Random r = new Random(k.semente());
        double s = k.tam();
        for (int i = 0; i < 5; i++) {
            double x = k.x() + (r.nextDouble() - 0.5) * s * 2, y = k.y() + (r.nextDouble() - 0.5) * s;
            g.setColor(r.nextBoolean() ? new Color(166, 112, 50, 200) : new Color(130, 96, 44, 200));
            AffineTransform t0 = g.getTransform();
            g.rotate(r.nextDouble() * Math.PI, x, y);
            g.fill(new Ellipse2D.Double(x - 4, y - 2, 8, 4));
            g.setTransform(t0);
        }
    }

    /** Mirante da serra: deque de madeira em cima das pedras, com corrimão e luneta. */
    private static void mirante(Graphics2D g, double[] m) {
        double x = m[0], y = m[1];
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(x - 120, y - 40, 250, 110));
        g.setPaint(new GradientPaint((float) (x - 110), (float) (y - 60), new Color(180, 174, 160), (float) (x + 110), (float) (y + 50), new Color(100, 94, 86)));
        g.fill(new Ellipse2D.Double(x - 118, y - 56, 236, 110));
        g.setColor(new Color(76, 72, 66));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Ellipse2D.Double(x - 118, y - 56, 236, 110));
        // deque
        g.setColor(MADEIRA);
        g.fill(new RoundRectangle2D.Double(x - 80, y - 40, 160, 70, 10, 10));
        g.setStroke(new BasicStroke(1.1f));
        g.setColor(MADEIRA_E);
        for (double sx = x - 74; sx < x + 80; sx += 12) g.draw(new Line2D.Double(sx, y - 40, sx, y + 30));
        // corrimão do lado de baixo (de frente para a vista)
        g.setStroke(new BasicStroke(3f));
        g.setColor(MADEIRA_E);
        g.draw(new Line2D.Double(x - 80, y + 24, x + 80, y + 24));
        g.draw(new Line2D.Double(x - 80, y - 40, x - 80, y + 24));
        g.draw(new Line2D.Double(x + 80, y - 40, x + 80, y + 24));
        for (double sx = x - 80; sx <= x + 80; sx += 32) { g.setColor(MADEIRA_E); g.fill(new Rectangle2D.Double(sx - 3, y + 16, 6, 14)); }
        // luneta
        g.setColor(new Color(60, 60, 66));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Line2D.Double(x + 40, y + 8, x + 34, y - 10));
        g.draw(new Line2D.Double(x + 40, y + 8, x + 46, y - 10));
        g.setColor(new Color(180, 150, 70));
        AffineTransform t0 = g.getTransform();
        g.rotate(-0.4, x + 40, y - 12);
        g.fill(new RoundRectangle2D.Double(x + 26, y - 17, 30, 9, 4, 4));
        g.setTransform(t0);
        // placa
        g.setColor(new Color(150, 104, 58));
        g.fill(new RoundRectangle2D.Double(x - 60, y - 34, 56, 16, 5, 5));
        g.setColor(new Color(250, 236, 200));
        g.setFont(new Font("SansSerif", Font.BOLD, 9));
        g.drawString("MIRANTE", (float) (x - 56), (float) (y - 22.5));
    }

    /** Colmeia do mato: tronco oco com abelhas e o mel escorrendo. */
    private static void colmeia(Graphics2D g, double[] m) {
        double x = m[0], y = m[1];
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(x - 22, y - 6, 48, 14));
        g.setColor(new Color(96, 66, 40));
        g.fill(new RoundRectangle2D.Double(x - 16, y - 58, 32, 60, 10, 10));
        g.setColor(new Color(126, 90, 56));
        g.fill(new RoundRectangle2D.Double(x - 16, y - 58, 10, 60, 6, 6));
        g.setColor(new Color(150, 110, 70));
        g.fill(new Ellipse2D.Double(x - 16, y - 64, 32, 12));
        g.setColor(new Color(60, 36, 20));
        g.fill(new Ellipse2D.Double(x - 7, y - 40, 14, 12));
        g.setColor(new Color(240, 170, 40));
        g.fill(new RoundRectangle2D.Double(x - 4, y - 31, 5, 14, 4, 4));
        g.setColor(new Color(250, 210, 80));
        for (double[] p : new double[][]{{-20, -48}, {22, -36}, {-12, -70}, {14, -62}, {26, -56}}) {
            g.fill(new Ellipse2D.Double(x + p[0] - 2, y + p[1] - 1.5, 4, 3));
            g.setColor(new Color(40, 30, 10)); g.fill(new Rectangle2D.Double(x + p[0] - 0.5, y + p[1] - 1.5, 1, 3));
            g.setColor(new Color(250, 210, 80));
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Mata fechada da borda
    // ══════════════════════════════════════════════════════════════════════════

    private static Campo mataDe;
    private static List<double[]> mataBolas;

    private static synchronized List<double[]> bolasDaMata(Campo c) {
        if (mataDe == c) return mataBolas;
        List<double[]> l = new ArrayList<>();
        Random r = new Random(17);
        // A mata é uma forma enorme: pinta numa imagem pequena (1 px = 8 px) e consulta ela, bem mais rápido
        int q = 8, mw = (c.largura + 160) / q + 1, mh = (c.altura + 160) / q + 1;
        java.awt.image.BufferedImage mascara = new java.awt.image.BufferedImage(mw, mh, java.awt.image.BufferedImage.TYPE_BYTE_BINARY);
        Graphics2D gm = mascara.createGraphics();
        gm.scale(1.0 / q, 1.0 / q);
        gm.translate(80, 80);
        gm.setColor(Color.WHITE);
        gm.fill(c.mata);
        gm.dispose();
        for (double y = -60; y < c.altura + 60; y += 34) {
            for (double x = -60; x < c.largura + 60; x += 34) {
                double px = x + r.nextDouble() * 24, py = y + r.nextDouble() * 24;
                int mx = (int) ((px + 80) / q), my = (int) ((py + 80) / q);
                if (mx < 0 || my < 0 || mx >= mw || my >= mh || (mascara.getRGB(mx, my) & 0xffffff) == 0) continue;
                l.add(new double[]{px, py, 24 + r.nextDouble() * 16, r.nextInt(5)});
            }
        }
        l.sort((a, b) -> Double.compare(a[1], b[1]));
        mataBolas = l;
        mataDe = c;
        return l;
    }

    private static final Color[][] MATA_CORES = {
        {new Color(84, 150, 66), new Color(40, 98, 44), new Color(18, 58, 26)},
        {new Color(104, 166, 72), new Color(52, 112, 46), new Color(22, 64, 28)},
        {new Color(70, 136, 70), new Color(34, 90, 46), new Color(14, 50, 26)},
        {new Color(120, 170, 78), new Color(62, 118, 48), new Color(26, 68, 30)},
        {new Color(92, 156, 84), new Color(44, 104, 56), new Color(18, 56, 30)},
    };

    private static void mata(Graphics2D g, Campo c, Rectangle2D vis) {
        if (c.mata == null || !c.mata.intersects(expandir(vis, 60))) return;
        g.setColor(new Color(20, 50, 24));
        g.fill(c.mata);
        for (double[] b : bolasDaMata(c)) {
            if (!perto(vis, b[0], b[1], b[2] + 4)) continue;
            Color[] cor = MATA_CORES[(int) b[3]];
            double rr = b[2];
            g.setColor(new Color(0, 0, 0, 60));
            g.fill(new Ellipse2D.Double(b[0] - rr + 5, b[1] - rr + 8, rr * 2, rr * 2));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(b[0] - rr * 0.4, b[1] - rr * 0.5), (float) (rr * 1.4),
                new float[]{0f, 0.55f, 1f}, cor));
            g.fill(new Ellipse2D.Double(b[0] - rr, b[1] - rr, rr * 2, rr * 2));
        }
    }
}
