package jogo;
// Copiado do SIRATECH-SIMULADOR (mesmo desenho da fazenda no jogo e no sistema).



import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * EfeitosMapa — tudo que deixa o mapa "vivo", no estilo de jogo:
 *   ciclo de dia/noite com luzes, nuvens passando, brilho na água,
 *   grama balançando, vaga-lumes à noite e partículas (poeira, Zzz, gotas).
 *
 * Coordenadas de mapa, exceto {@link #desenharNoite}, que trabalha na tela.
 */
public class EfeitosMapa {

    // ── Relógio do jogo ──────────────────────────────────────────────────────
    /** Segundos reais por hora do jogo (um dia inteiro = 4 minutos). */
    public static final double SEG_POR_HORA = 10.0;
    private double tempo = 0;
    private double horaInicial = 8.0;

    // ── Elementos amostrados do mapa ─────────────────────────────────────────
    private final List<float[]> brilhosAgua = new ArrayList<>();
    private final List<float[]> tufos       = new ArrayList<>();
    private final List<double[]> nuvens     = new ArrayList<>();
    private final List<double[]> vagalumes  = new ArrayList<>();
    private BufferedImage sombraNuvem;
    private int mapW = 1600, mapH = 1200;

    // ── Partículas ───────────────────────────────────────────────────────────
    private final List<Particula> particulas = new ArrayList<>();
    private final Random rnd = new Random(11);

    // ── Camada de noite (reaproveitada entre quadros) ────────────────────────
    private BufferedImage camadaNoite;

    // ═════════════════════════════════════════════════════════════════════════
    // Preparação
    // ═════════════════════════════════════════════════════════════════════════

    /** Lê as cores do mapa pronto para saber onde há água e grama. */
    public void prepararDoMapa(BufferedImage mapa) { prepararDoMapa(mapa, 1); }

    /** @param escala quantas vezes a imagem é maior que o mapa (1 = mesmo tamanho). */
    public void prepararDoMapa(BufferedImage mapa, int escala) {
        mapW = mapa.getWidth() / escala;
        mapH = mapa.getHeight() / escala;
        brilhosAgua.clear();
        tufos.clear();
        Random r = new Random(5);
        int tentativas = 0;
        while ((brilhosAgua.size() < 160 || tufos.size() < 420) && tentativas++ < 60000) {
            int x = 8 + r.nextInt(mapW - 16), y = 8 + r.nextInt(mapH - 16);
            int rgb = mapa.getRGB(x * escala, y * escala);
            int rr = (rgb >> 16) & 255, gg = (rgb >> 8) & 255, bb = rgb & 255;
            if (bb > 140 && bb > rr + 50 && bb > gg + 10) {
                if (brilhosAgua.size() < 160) brilhosAgua.add(new float[]{x, y, r.nextFloat() * 6.28f, 0.6f + r.nextFloat()});
            } else if (gg > rr + 35 && gg > bb + 35 && gg > 110) {
                if (tufos.size() < 420) tufos.add(new float[]{x, y, r.nextFloat() * 6.28f, r.nextFloat()});
            }
        }

        nuvens.clear();
        for (int i = 0; i < 7; i++) {
            nuvens.add(new double[]{r.nextDouble() * mapW, r.nextDouble() * mapH, 0.7 + r.nextDouble() * 0.9, 6 + r.nextDouble() * 8});
        }
        vagalumes.clear();
        for (int i = 0; i < 45; i++) {
            vagalumes.add(new double[]{r.nextDouble() * mapW, r.nextDouble() * mapH, r.nextDouble() * 6.28, r.nextDouble() * 6.28});
        }
        sombraNuvem = criarSombraNuvem();
    }

    private BufferedImage criarSombraNuvem() {
        BufferedImage img = new BufferedImage(320, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double[][] bolhas = {{110, 110, 80}, {170, 90, 90}, {230, 115, 70}, {150, 130, 70}, {80, 120, 55}};
        for (double[] b : bolhas) {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(b[0], b[1]), (float) b[2],
                new float[]{0f, 1f}, new Color[]{new Color(10, 20, 30, 46), new Color(10, 20, 30, 0)}));
            g.fill(new Ellipse2D.Double(b[0] - b[2], b[1] - b[2], b[2] * 2, b[2] * 2));
        }
        g.dispose();
        return img;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Atualização (chamada a cada quadro)
    // ═════════════════════════════════════════════════════════════════════════

    /** Um animal visto pelos efeitos: posição no mapa, velocidade e o que está fazendo. */
    public record Bicho(double x, double y, double vel, String estado) {}

    public void atualizar(double dt, List<Bicho> animais) {
        tempo += dt;

        for (double[] n : nuvens) {
            n[0] += n[3] * dt;
            n[1] += n[3] * 0.25 * dt;
            if (n[0] > mapW + 200) { n[0] = -320; n[1] = rnd.nextDouble() * mapH; }
            if (n[1] > mapH + 200) n[1] = -200;
        }
        for (double[] v : vagalumes) {
            v[2] += dt * 0.9; v[3] += dt * 1.3;
            v[0] += Math.cos(v[2]) * 14 * dt;
            v[1] += Math.sin(v[3]) * 10 * dt;
        }

        // Partículas por animal
        for (Bicho a : animais) {
            double[] p = {a.x(), a.y()};
            double vel = a.vel();
            String e = a.estado() == null ? "" : a.estado();
            if (vel > 0.9 && rnd.nextDouble() < dt * (e.equals("FORA_DA_AREA") ? 14 : 6)) {
                particulas.add(Particula.poeira(p[0] + rnd.nextGaussian() * 4, p[1] + 10, rnd));
            }
            if (e.equals("DESCANSANDO") && rnd.nextDouble() < dt * 0.7) {
                particulas.add(Particula.zzz(p[0] + 8, p[1] - 18));
            }
            if (e.equals("COMENDO") && rnd.nextDouble() < dt * 3) {
                particulas.add(Particula.capim(p[0], p[1] - 20, rnd));
            }
            if (e.equals("BEBENDO") && rnd.nextDouble() < dt * 4) {
                particulas.add(Particula.gota(p[0], p[1] - 22, rnd));
            }
        }

        for (Iterator<Particula> it = particulas.iterator(); it.hasNext(); ) {
            Particula p = it.next();
            p.vida += dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += p.gravidade * dt;
            if (p.vida >= p.duracao) it.remove();
        }
        if (particulas.size() > 600) particulas.subList(0, particulas.size() - 600).clear();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Relógio do dia
    // ═════════════════════════════════════════════════════════════════════════

    public double getTempo() { return tempo; }

    /** Hora do jogo, de 0 a 24. */
    public double hora() {
        double h = (horaInicial + tempo / SEG_POR_HORA) % 24.0;
        return h < 0 ? h + 24 : h;
    }

    public void setHora(double h) {
        horaInicial = h - tempo / SEG_POR_HORA;
    }

    public String rotuloHora() {
        double h = hora();
        int hh = (int) h, mm = (int) ((h - hh) * 60);
        return String.format("%02d:%02d", hh, mm);
    }

    public String periodo() {
        double h = hora();
        if (h >= 5 && h < 7)   return "Amanhecer";
        if (h >= 7 && h < 12)  return "Manhã";
        if (h >= 12 && h < 17) return "Tarde";
        if (h >= 17 && h < 19.5) return "Entardecer";
        return "Noite";
    }

    public boolean isNoite() { return escuridao() > 0.3; }

    /**
     * Direção e força das sombras: {dx, dy, força}.
     * dx/dy = quanto a sombra anda por unidade de altura do objeto.
     * O sol nasce a leste (sombra para a esquerda), passa pelo norte ao meio-dia
     * (Brasil: sombra curta para o sul) e se põe a oeste (sombra para a direita).
     */
    public double[] sol() {
        double h = hora();
        if (h < 5.6 || h > 18.6) return new double[]{0.25, 0.35, 0.22};   // luar
        double t = Math.max(0, Math.min(1, (h - 6) / 12.0));
        double elev = Math.max(0.12, Math.sin(Math.PI * t));
        double comp = 0.3 + 1.1 * (1 - elev);
        double dx = -Math.cos(Math.PI * t) * comp;
        double dy = 0.28 + 0.2 * (1 - elev);
        double forca = Math.min(1, Math.min((h - 5.6) / 1.0, (18.6 - h) / 1.0));
        return new double[]{dx, dy, Math.max(0.22, forca)};
    }

    /** 0 = dia claro, ~0.62 = noite fechada. */
    public double escuridao() {
        double h = hora(), max = 0.62;
        if (h >= 7 && h < 17)  return 0;
        if (h >= 17 && h < 20) return max * suave((h - 17) / 3);
        if (h >= 20 || h < 5)  return max;
        return max * (1 - suave((h - 5) / 2));          // 5h às 7h
    }

    /** Intensidade do tom alaranjado do nascer/pôr do sol. */
    private double laranja() {
        double h = hora();
        double a = Math.max(0, 1 - Math.abs(h - 18.2) / 1.4);
        double b = Math.max(0, 1 - Math.abs(h - 6.1) / 1.1);
        return Math.max(a, b);
    }

    private static double suave(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Desenho — chão (antes dos animais)
    // ═════════════════════════════════════════════════════════════════════════

    public void desenharChao(Graphics2D g, Rectangle vis) {
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Grama balançando com o vento
        Stroke s0 = g.getStroke();
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Color c1 = new Color(46, 104, 36), c2 = new Color(122, 190, 84);
        for (float[] t : tufos) {
            if (!vis.contains(t[0], t[1])) continue;
            double vento = Math.sin(tempo * 1.7 + t[0] * 0.018 + t[1] * 0.007) * 2.2 + Math.sin(tempo * 4.1 + t[2]) * 0.5;
            g.setColor(t[3] < 0.5 ? c1 : c2);
            for (int i = -1; i <= 1; i++) {
                double bx = t[0] + i * 2.2;
                g.draw(new Line2D.Double(bx, t[1], bx + vento + i * 1.2, t[1] - 5.5 - Math.abs(i) * -1.2));
            }
        }
        g.setStroke(s0);

        // Brilhos na água
        for (float[] b : brilhosAgua) {
            if (!vis.contains(b[0], b[1])) continue;
            double a = Math.sin(tempo * 2.2 * b[3] + b[2]);
            if (a < 0.25) continue;
            int alfa = (int) (200 * (a - 0.25) / 0.75);
            g.setColor(new Color(235, 250, 255, alfa));
            double w = 3 + a * 4;
            g.fill(new RoundRectangle2D.Double(b[0] - w / 2, b[1] - 0.9, w, 1.8, 2, 2));
            if (a > 0.85) g.fill(new Rectangle2D.Double(b[0] - 0.8, b[1] - 3, 1.6, 6));
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Desenho — por cima dos animais
    // ═════════════════════════════════════════════════════════════════════════

    public void desenharParticulas(Graphics2D g, Rectangle vis) {
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Font fz = new Font("SansSerif", Font.BOLD, 11);
        for (Particula p : particulas) {
            if (!vis.contains(p.x, p.y)) continue;
            float f = (float) (p.vida / p.duracao);
            int alfa = (int) (255 * (f < 0.2 ? f / 0.2 : 1 - (f - 0.2) / 0.8));
            alfa = Math.max(0, Math.min(255, alfa));
            switch (p.tipo) {
                case POEIRA -> {
                    double r = p.tamanho * (0.6 + f * 1.6);
                    g.setColor(new Color(196, 166, 118, alfa / 2));
                    g.fill(new Ellipse2D.Double(p.x - r, p.y - r * 0.7, r * 2, r * 1.4));
                }
                case ZZZ -> {
                    g.setFont(fz.deriveFont((float) (9 + f * 6)));
                    g.setColor(new Color(230, 230, 255, alfa));
                    g.drawString("z", (float) (p.x + Math.sin(p.vida * 3) * 3), (float) p.y);
                }
                case CAPIM -> {
                    g.setColor(new Color(110, 180, 70, alfa));
                    g.fill(new Rectangle2D.Double(p.x, p.y, 2, 1.4));
                }
                case GOTA -> {
                    g.setColor(new Color(150, 210, 255, alfa));
                    g.fill(new Ellipse2D.Double(p.x - 1.3, p.y - 1.3, 2.6, 2.6));
                }
            }
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
    }

    public void desenharNuvens(Graphics2D g, Rectangle vis) {
        if (sombraNuvem == null) return;
        Composite c0 = g.getComposite();
        float forca = (float) (1 - escuridao() / 0.62 * 0.8);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0, forca)));
        for (double[] n : nuvens) {
            int w = (int) (320 * n[2]), h = (int) (200 * n[2]);
            Rectangle r = new Rectangle((int) n[0], (int) n[1], w, h);
            if (!r.intersects(vis)) continue;
            g.drawImage(sombraNuvem, r.x, r.y, w, h, null);
        }
        g.setComposite(c0);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Noite — trabalha em coordenadas de TELA
    // ═════════════════════════════════════════════════════════════════════════

    /** Uma luz: posição no mapa, raio no mapa e cor. */
    public record Luz(double x, double y, double raio, Color cor) {}

    private BufferedImage furoCache;
    private final java.util.Map<Integer, BufferedImage> brilhoCache = new java.util.HashMap<>();

    /** Círculo suave usado para "abrir" a escuridão onde há luz. */
    private BufferedImage carimboFuro() {
        if (furoCache == null) {
            int s = 96;
            furoCache = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = furoCache.createGraphics();
            g.setPaint(new RadialGradientPaint(new Point2D.Double(s / 2.0, s / 2.0), s / 2f,
                new float[]{0f, 0.45f, 1f},
                new Color[]{new Color(0, 0, 0, 255), new Color(0, 0, 0, 170), new Color(0, 0, 0, 0)}));
            g.fillRect(0, 0, s, s);
            g.dispose();
        }
        return furoCache;
    }

    /** Brilho colorido de uma luz (guardado por cor, para não recalcular). */
    private BufferedImage carimboBrilho(Color c) {
        return brilhoCache.computeIfAbsent(c.getRGB(), k -> {
            int s = 64;
            BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setPaint(new RadialGradientPaint(new Point2D.Double(s / 2.0, s / 2.0), s / 2f,
                new float[]{0f, 1f},
                new Color[]{new Color(c.getRed(), c.getGreen(), c.getBlue(), 70), new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)}));
            g.fillRect(0, 0, s, s);
            g.dispose();
            return img;
        });
    }

    public void desenharNoite(Graphics2D g, int w, int h, double zoom, double offX, double offY, List<Luz> luzes) {
        double esc = escuridao();
        double lar = laranja();

        if (lar > 0.01) {
            g.setColor(new Color(255, 120, 40, (int) (52 * lar)));
            g.fillRect(0, 0, w, h);
        }
        if (esc <= 0.01) return;

        // A camada escura é feita em meia resolução (luz é suave, não perde qualidade) = 4x mais rápido
        int nw = Math.max(1, (w + 1) / 2), nh = Math.max(1, (h + 1) / 2);
        if (camadaNoite == null || camadaNoite.getWidth() != nw || camadaNoite.getHeight() != nh) {
            camadaNoite = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D n = camadaNoite.createGraphics();
        n.setComposite(AlphaComposite.Src);
        n.setColor(new Color(6, 12, 38, (int) (255 * esc)));
        n.fillRect(0, 0, nw, nh);
        n.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        n.setComposite(AlphaComposite.DstOut);
        BufferedImage furo = carimboFuro();
        for (Luz l : luzes) {
            double sx = (l.x() - offX) * zoom, sy = (l.y() - offY) * zoom, r = l.raio() * zoom;
            if (sx < -r || sy < -r || sx > w + r || sy > h + r) continue;
            n.drawImage(furo, (int) ((sx - r) / 2), (int) ((sy - r) / 2), (int) Math.max(1, r), (int) Math.max(1, r), null);
        }
        n.dispose();
        Object interp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(camadaNoite, 0, 0, w, h, null);

        // Brilho colorido das luzes
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float k = (float) (esc / 0.62);
        Composite c0 = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, k))));
        for (Luz l : luzes) {
            double sx = (l.x() - offX) * zoom, sy = (l.y() - offY) * zoom, r = l.raio() * zoom * 0.7;
            if (sx < -r || sy < -r || sx > w + r || sy > h + r) continue;
            g.drawImage(carimboBrilho(l.cor()), (int) (sx - r), (int) (sy - r), (int) (r * 2), (int) (r * 2), null);
        }
        g.setComposite(c0);
        if (interp != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interp);

        // Vaga-lumes
        if (esc > 0.25) {
            for (double[] v : vagalumes) {
                double sx = (v[0] - offX) * zoom, sy = (v[1] - offY) * zoom;
                if (sx < 0 || sy < 0 || sx > w || sy > h) continue;
                double brilho = 0.5 + 0.5 * Math.sin(tempo * 3 + v[2] * 4);
                int a = (int) (220 * brilho * k);
                g.setColor(new Color(220, 255, 120, a / 3));
                g.fill(new Ellipse2D.Double(sx - 5, sy - 5, 10, 10));
                g.setColor(new Color(240, 255, 170, a));
                g.fill(new Ellipse2D.Double(sx - 1.6, sy - 1.6, 3.2, 3.2));
            }
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Partícula
    // ═════════════════════════════════════════════════════════════════════════

    enum Tipo { POEIRA, ZZZ, CAPIM, GOTA }

    static final class Particula {
        Tipo tipo; double x, y, vx, vy, gravidade, vida, duracao, tamanho;

        static Particula poeira(double x, double y, Random r) {
            Particula p = new Particula();
            p.tipo = Tipo.POEIRA; p.x = x; p.y = y;
            p.vx = r.nextGaussian() * 6; p.vy = -4 - r.nextDouble() * 6;
            p.duracao = 0.7 + r.nextDouble() * 0.5; p.tamanho = 2.5 + r.nextDouble() * 2.5;
            return p;
        }
        static Particula zzz(double x, double y) {
            Particula p = new Particula();
            p.tipo = Tipo.ZZZ; p.x = x; p.y = y; p.vx = 5; p.vy = -12; p.duracao = 2.2;
            return p;
        }
        static Particula capim(double x, double y, Random r) {
            Particula p = new Particula();
            p.tipo = Tipo.CAPIM; p.x = x + r.nextGaussian() * 3; p.y = y;
            p.vx = r.nextGaussian() * 12; p.vy = -18; p.gravidade = 60; p.duracao = 0.6;
            return p;
        }
        static Particula gota(double x, double y, Random r) {
            Particula p = new Particula();
            p.tipo = Tipo.GOTA; p.x = x + r.nextGaussian() * 3; p.y = y;
            p.vx = r.nextGaussian() * 10; p.vy = -22; p.gravidade = 80; p.duracao = 0.55;
            return p;
        }
    }
}
