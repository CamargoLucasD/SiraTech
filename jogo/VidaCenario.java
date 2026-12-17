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
 * VidaCenario — o que dá vida ao mapa além dos animais:
 *  - bandos de pássaros voando (com sombra no chão);
 *  - borboletas perto das flores (só de dia, sem chuva);
 *  - chuva de vez em quando: pingos, respingos, chão molhado e poças;
 *  - neblina no começo da manhã.
 */
public class VidaCenario {

    private final Random rng = new Random(7);
    private double tempo = 0;

    // ── Pássaros ──────────────────────────────────────────────────────────────
    private static final class Bando {
        double x, y, vx, vy;
        final double[][] aves;   // deslocamento x, y, fase da batida de asa
        Bando(double x, double y, double vx, double vy, double[][] aves) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.aves = aves;
        }
    }
    private final List<Bando> bandos = new ArrayList<>();
    private double proximoBando = 6;

    // ── Borboletas ────────────────────────────────────────────────────────────
    private static final class Borboleta {
        double x, y, alvoX, alvoY, fase, troca;
        final int casa;
        final Color cor;
        Borboleta(int casa, Color cor, double x, double y, double fase) {
            this.casa = casa; this.cor = cor; this.x = x; this.y = y; this.alvoX = x; this.alvoY = y; this.fase = fase;
        }
    }
    private final List<Borboleta> borboletas = new ArrayList<>();
    private double visibBorboletas = 0;

    // ── Chuva ─────────────────────────────────────────────────────────────────
    private double chuva = 0, alvoChuva = 0;
    private double proximaTroca = 75;          // primeira chuva ~75 s depois de abrir
    private boolean chovendo = false;
    private double molhado = 0;                // chão molhado / poças (0..1)
    private final List<double[]> respingos = new ArrayList<>();   // x, y, vida
    private final float[][] gotas = new float[420][3];

    // ── Neblina ───────────────────────────────────────────────────────────────
    private final List<double[]> nevoas = new ArrayList<>();      // x, y, raio
    private BufferedImage bolhaNevoa;

    /** Qualidade alta (mais borboletas, neblina e gotas). */
    public boolean alta = true;
    /** Se falso, nunca chove sozinho (o sistema mostra a fazenda real, sem chuva inventada). */
    public boolean chuvaAutomatica = true;

    public VidaCenario() {
        Color[] cores = {
            new Color(255, 214, 60), new Color(255, 140, 40), new Color(90, 170, 255),
            new Color(250, 250, 250), new Color(240, 120, 200),
        };
        for (int i = 0; i < 16; i++) {
            int casa = i % CenarioArtista.FLORES.length;
            int[] f = CenarioArtista.FLORES[casa];
            borboletas.add(new Borboleta(casa, cores[i % cores.length], f[0] + rng.nextGaussian() * 20, f[1] + rng.nextGaussian() * 15, rng.nextDouble() * 6.28));
        }
        for (float[] g : gotas) { g[0] = rng.nextFloat(); g[1] = rng.nextFloat(); g[2] = 0.7f + rng.nextFloat() * 0.6f; }
        for (int i = 0; i < 9; i++) {
            nevoas.add(new double[]{rng.nextDouble() * CenarioArtista.W, rng.nextDouble() * CenarioArtista.H, 300 + rng.nextDouble() * 260});
        }
        bolhaNevoa = criarBolha();
    }

    private static BufferedImage criarBolha() {
        int s = 128;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(s / 2.0, s / 2.0), s / 2f,
            new float[]{0f, 0.5f, 1f},
            new Color[]{new Color(235, 240, 245, 200), new Color(235, 240, 245, 90), new Color(235, 240, 245, 0)}));
        g.fillRect(0, 0, s, s);
        g.dispose();
        return img;
    }

    /** Intensidade da chuva agora (0 = sem chuva, 1 = chuva forte). */
    public double chuva() { return chuva; }

    /** Liga ou desliga a chuva na hora (usado para testes e fotos). */
    public void forcarChuva(boolean sim) {
        chovendo = sim;
        alvoChuva = sim ? 0.9 : 0;
        chuva = alvoChuva;
        molhado = sim ? 0.8 : molhado;
        proximaTroca = sim ? 50 : 200;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Atualização
    // ══════════════════════════════════════════════════════════════════════════

    public void atualizar(double dt, double hora, Rectangle vis) {
        tempo += dt;
        boolean dia = hora >= 6.2 && hora <= 17.8;

        // Chuva: alterna entre períodos secos e chuvosos
        if (chuvaAutomatica) proximaTroca -= dt;
        if (proximaTroca <= 0) {
            chovendo = !chovendo;
            alvoChuva = chovendo ? 0.55 + rng.nextDouble() * 0.45 : 0;
            proximaTroca = chovendo ? 35 + rng.nextDouble() * 30 : 150 + rng.nextDouble() * 150;
        }
        chuva += (alvoChuva - chuva) * Math.min(1, dt * 0.35);
        if (chuva > 0.2) molhado = Math.min(1, molhado + dt * 0.04 * chuva);
        else             molhado = Math.max(0, molhado - dt * 0.008);

        // Respingos no chão
        if (chuva > 0.05) {
            int novos = (int) (dt * 140 * chuva * (alta ? 1 : 0.5)) + (rng.nextDouble() < 0.5 ? 1 : 0);
            for (int i = 0; i < novos; i++) {
                respingos.add(new double[]{vis.x + rng.nextDouble() * vis.width, vis.y + rng.nextDouble() * vis.height, 0});
            }
        }
        for (Iterator<double[]> it = respingos.iterator(); it.hasNext(); ) {
            double[] r = it.next();
            r[2] += dt;
            if (r[2] > 0.45) it.remove();
        }

        // Pássaros
        proximoBando -= dt;
        if (proximoBando <= 0 && dia && chuva < 0.3 && bandos.size() < 3) {
            criarBando();
            proximoBando = 14 + rng.nextDouble() * 22;
        }
        for (Iterator<Bando> it = bandos.iterator(); it.hasNext(); ) {
            Bando b = it.next();
            b.x += b.vx * dt;
            b.y += b.vy * dt + Math.sin(tempo * 0.7 + b.vx) * 4 * dt;
            if (b.x < -400 || b.x > CenarioArtista.W + 400 || b.y < -400 || b.y > CenarioArtista.H + 400) it.remove();
        }

        // Borboletas
        double alvoVis = (hora > 7 && hora < 17.5 && chuva < 0.2) ? 1 : 0;
        visibBorboletas += (alvoVis - visibBorboletas) * Math.min(1, dt * 0.5);
        for (Borboleta b : borboletas) {
            b.troca -= dt;
            if (b.troca <= 0) {
                int[] f = CenarioArtista.FLORES[b.casa];
                b.alvoX = f[0] + rng.nextGaussian() * 30;
                b.alvoY = f[1] + rng.nextGaussian() * 22;
                b.troca = 1.5 + rng.nextDouble() * 3;
            }
            b.x += (b.alvoX - b.x) * dt * 0.8 + Math.sin(tempo * 5 + b.fase) * dt * 14;
            b.y += (b.alvoY - b.y) * dt * 0.8 + Math.cos(tempo * 4.3 + b.fase) * dt * 12;
        }

        // Neblina se move devagar
        for (double[] n : nevoas) {
            n[0] += dt * 7;
            if (n[0] - n[2] > CenarioArtista.W) n[0] = -n[2];
        }
    }

    private void criarBando() {
        int lado = rng.nextInt(4);
        double x, y, ang;
        double W = CenarioArtista.W, H = CenarioArtista.H;
        switch (lado) {
            case 0 -> { x = -150; y = rng.nextDouble() * H; ang = (rng.nextDouble() - 0.5) * 0.8; }
            case 1 -> { x = W + 150; y = rng.nextDouble() * H; ang = Math.PI + (rng.nextDouble() - 0.5) * 0.8; }
            case 2 -> { x = rng.nextDouble() * W; y = -150; ang = Math.PI / 2 + (rng.nextDouble() - 0.5) * 0.8; }
            default -> { x = rng.nextDouble() * W; y = H + 150; ang = -Math.PI / 2 + (rng.nextDouble() - 0.5) * 0.8; }
        }
        double vel = 70 + rng.nextDouble() * 40;
        int n = 5 + rng.nextInt(5);
        double[][] aves = new double[n][3];
        // Formação em "V": cada ave atrás e ao lado da anterior
        for (int i = 0; i < n; i++) {
            int fila = (i + 1) / 2, lad = (i % 2 == 0) ? 1 : -1;
            double tras = -fila * 18, lateral = fila * 14 * lad;
            aves[i][0] = Math.cos(ang) * tras - Math.sin(ang) * lateral + rng.nextGaussian() * 2;
            aves[i][1] = Math.sin(ang) * tras + Math.cos(ang) * lateral + rng.nextGaussian() * 2;
            aves[i][2] = rng.nextDouble() * 6.28;
        }
        bandos.add(new Bando(x, y, Math.cos(ang) * vel, Math.sin(ang) * vel, aves));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Desenho
    // ══════════════════════════════════════════════════════════════════════════

    /** Chão molhado e poças (logo depois do mapa, antes de árvores e animais). */
    public void desenharChaoMolhado(Graphics2D g, Rectangle vis) {
        if (molhado < 0.02) return;
        g.setColor(new Color(10, 30, 40, (int) (45 * molhado)));
        g.fill(vis);
        for (double[] p : CenarioArtista.POCAS) {
            double rw = p[2] * (0.4 + molhado * 0.6), rh = p[3] * (0.4 + molhado * 0.6);
            if (!vis.intersects(p[0] - rw, p[1] - rh, rw * 2, rh * 2)) continue;
            int a = (int) (170 * molhado);
            g.setColor(new Color(70, 84, 86, a));
            g.fill(new Ellipse2D.Double(p[0] - rw, p[1] - rh, rw * 2, rh * 2));
            g.setColor(new Color(150, 180, 200, (int) (a * 0.7)));
            g.fill(new Ellipse2D.Double(p[0] - rw * 0.7, p[1] - rh * 0.75, rw * 0.9, rh * 0.5));
            if (chuva > 0.1) {
                double f = (tempo * 1.7 + p[0] * 0.01) % 1.0;
                g.setStroke(new BasicStroke(0.8f));
                g.setColor(new Color(220, 235, 245, (int) (150 * (1 - f) * chuva)));
                double rr = 1 + f * rh * 1.2;
                g.draw(new Ellipse2D.Double(p[0] + rw * 0.2 - rr, p[1] - rr * 0.5, rr * 2, rr));
            }
        }
    }

    /** Borboletas e pássaros (com sombra), em coordenadas do mapa. */
    public void desenharAr(Graphics2D g, Rectangle vis) {
        // Borboletas
        if (visibBorboletas > 0.02) {
            int max = alta ? borboletas.size() : 6;
            for (int i = 0; i < max; i++) {
                Borboleta b = borboletas.get(i);
                if (!vis.contains(b.x, b.y)) continue;
                double bat = Math.abs(Math.cos(tempo * 14 + b.fase));
                int a = (int) (230 * visibBorboletas);
                g.setColor(new Color(0, 0, 0, (int) (40 * visibBorboletas)));
                g.fill(new Ellipse2D.Double(b.x + 4, b.y + 8, 5, 2.5));
                Color c = new Color(b.cor.getRed(), b.cor.getGreen(), b.cor.getBlue(), a);
                double w = 3.4 * bat + 0.6;
                g.setColor(c);
                g.fill(new Ellipse2D.Double(b.x - w, b.y - 3, w, 3.6));
                g.fill(new Ellipse2D.Double(b.x, b.y - 3, w, 3.6));
                g.fill(new Ellipse2D.Double(b.x - w * 0.8, b.y + 0.2, w * 0.8, 2.6));
                g.fill(new Ellipse2D.Double(b.x, b.y + 0.2, w * 0.8, 2.6));
                g.setColor(new Color(40, 30, 30, a));
                g.fill(new Ellipse2D.Double(b.x - 0.6, b.y - 3, 1.2, 5.5));
            }
        }
        // Pássaros: sombra no chão (deslocada) e a ave em cima
        for (Bando b : bandos) {
            for (double[] ave : b.aves) {
                double x = b.x + ave[0], y = b.y + ave[1];
                double sx = x + 55, sy = y + 80;
                if (vis.contains(sx, sy)) {
                    g.setColor(new Color(0, 0, 0, 45));
                    desenharAve(g, sx, sy, ave[2], Math.atan2(b.vy, b.vx), true);
                }
            }
            for (double[] ave : b.aves) {
                double x = b.x + ave[0], y = b.y + ave[1];
                if (!vis.contains(x, y)) continue;
                desenharAve(g, x, y, ave[2], Math.atan2(b.vy, b.vx), false);
            }
        }
    }

    private void desenharAve(Graphics2D g, double x, double y, double fase, double ang, boolean sombra) {
        double bat = Math.sin(tempo * 9 + fase);
        Graphics2D ga = (Graphics2D) g.create();
        ga.translate(x, y);
        ga.rotate(ang + Math.PI / 2);
        double env = 8 * (0.55 + 0.45 * Math.abs(bat));
        double ponta = bat * 3;
        Path2D asa = new Path2D.Double();
        asa.moveTo(-env, ponta + 1);
        asa.quadTo(-env * 0.5, -3 + ponta * 0.3, 0, 0);
        asa.quadTo(env * 0.5, -3 + ponta * 0.3, env, ponta + 1);
        asa.quadTo(env * 0.5, -1 + ponta * 0.2, 0, 2.2);
        asa.quadTo(-env * 0.5, -1 + ponta * 0.2, -env, ponta + 1);
        asa.closePath();
        if (!sombra) ga.setColor(new Color(46, 44, 52));
        ga.fill(asa);
        if (!sombra) {
            ga.setColor(new Color(240, 240, 240));
            ga.fill(new Ellipse2D.Double(-1.2, -3.2, 2.4, 2.4));
            ga.setColor(new Color(250, 180, 60));
            ga.fill(new Ellipse2D.Double(-0.7, -4.6, 1.4, 1.8));
        }
        ga.dispose();
    }

    /** Respingos da chuva e neblina, em coordenadas do mapa (depois das nuvens). */
    public void desenharRespingosENeblina(Graphics2D g, Rectangle vis, double hora) {
        if (!respingos.isEmpty()) {
            g.setStroke(new BasicStroke(0.9f));
            for (double[] r : respingos) {
                double f = r[2] / 0.45;
                double rr = 1 + f * 5;
                g.setColor(new Color(220, 235, 250, (int) (170 * (1 - f))));
                g.draw(new Ellipse2D.Double(r[0] - rr, r[1] - rr * 0.45, rr * 2, rr * 0.9));
            }
        }
        double nevoa = Math.max(0, 1 - Math.abs(hora - 6.6) / 2.4) * 0.85 + chuva * 0.25;
        if (nevoa < 0.03) return;
        g.setColor(new Color(225, 232, 238, (int) (70 * Math.min(1, nevoa))));
        g.fill(vis);
        if (alta) {
            Composite c0 = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, nevoa * 0.8)));
            for (double[] n : nevoas) {
                if (!vis.intersects(n[0] - n[2], n[1] - n[2], n[2] * 2, n[2] * 2)) continue;
                g.drawImage(bolhaNevoa, (int) (n[0] - n[2]), (int) (n[1] - n[2] * 0.6), (int) (n[2] * 2), (int) (n[2] * 1.2), null);
            }
            g.setComposite(c0);
        }
    }

    /** Pingos caindo e céu escurecido, em coordenadas da tela. */
    public void desenharChuvaTela(Graphics2D g, int w, int h) {
        if (chuva < 0.03) return;
        g.setColor(new Color(30, 40, 60, (int) (80 * chuva)));
        g.fillRect(0, 0, w, h);
        int n = (int) (gotas.length * chuva * (alta ? 1 : 0.45));
        g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < n; i++) {
            float[] gt = gotas[i];
            double vel = 900 * gt[2];
            double x = ((gt[0] * (w + 200) + tempo * vel * 0.22) % (w + 200)) - 100;
            double y = ((gt[1] * (h + 200) + tempo * vel) % (h + 200)) - 100;
            double comp = 14 * gt[2];
            g.setColor(new Color(200, 215, 235, (int) (70 + 60 * gt[2])));
            g.draw(new Line2D.Double(x, y, x - comp * 0.22, y - comp));
        }
    }
}
