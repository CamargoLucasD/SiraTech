package frontend;

import backend.*;
import java.awt.*;
import java.awt.geom.*;
import java.time.LocalDate;
import java.util.List;
import javax.swing.*;

/**
 * Ficha do animal no estilo "ficha de personagem" de jogo:
 * retrato animado da vaca (pelagem pela raça), nome, selos e barras de atributos.
 */
class FichaAnimal extends JPanel {

    private record Barra(String rotulo, String valor, double fracao, Color cor) {}

    private final Animal animal;
    private final VacaArtista.Pelagem pelagem;
    private final List<Barra> barras;
    private final boolean fora;
    private double t = 0;
    private final Timer anim;

    FichaAnimal(Animal animal, Backend backend, JComponent selos) {
        this.animal = animal;
        this.pelagem = VacaArtista.pelagemDaRaca(animal.getRaca() != null ? animal.getRaca() : "", animal.getId());
        setOpaque(false);
        setLayout(null);
        setPreferredSize(new Dimension(640, 168));

        // ── Atributos ────────────────────────────────────────────────────────
        double peso = animal.getPeso();
        Barra bPeso = new Barra("PESO", peso > 0 ? String.format("%.0f kg", peso) : "—",
                peso > 0 ? Math.min(1, peso / 800.0) : 0, new Color(250, 190, 60));

        Colar c = animal.getColar();
        int bat = c != null ? c.getBateria() : 0;
        Barra bBat = new Barra("BATERIA DO BRINCO", c != null ? bat + "%" : "sem brinco", bat / 100.0,
                bat > 50 ? new Color(72, 210, 90) : bat > 20 ? new Color(250, 190, 60) : new Color(235, 80, 70));

        List<Vacina> vacinas = backend.vacinaService.listarPorAnimal(animal.getId());
        LocalDate hoje = LocalDate.now();
        long emDia = vacinas.stream().filter(v -> v.getProximaDose() == null || !v.getProximaDose().isBefore(hoje)).count();
        Barra bVac = new Barra("VACINAS EM DIA", vacinas.isEmpty() ? "nenhuma" : emDia + " de " + vacinas.size(),
                vacinas.isEmpty() ? 0 : emDia / (double) vacinas.size(), new Color(0, 200, 220));

        long alertas = backend.alertaService.listarAtivos().stream()
                .filter(a -> a.getAnimal() != null && a.getAnimal().getId() == animal.getId()).count();
        fora = alertas > 0;
        Barra bAle = new Barra("ALERTAS ABERTOS", String.valueOf(alertas), Math.min(1, alertas / 10.0),
                alertas > 0 ? new Color(235, 80, 70) : new Color(72, 210, 90));
        barras = List.of(bPeso, bBat, bVac, bAle);

        if (selos != null) {
            selos.setOpaque(false);
            add(selos);
            selos.setBounds(150, 50, 470, 28);
        }

        anim = new Timer(33, e -> { t += 0.033; repaint(); });
        addHierarchyListener(e -> {
            if (isShowing()) anim.start(); else anim.stop();
        });
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();

        // Fundo da ficha
        g.setPaint(new GradientPaint(0, 0, new Color(22, 54, 26), w, h, new Color(12, 28, 16)));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(72, 199, 72, 70));
        g.fillRect(0, h - 2, w, 2);

        // ── Retrato: vaca girando devagar dentro de um círculo de grama ─────
        double cx = 76, cy = h / 2.0, r = 58;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (r * 1.5),
                new float[]{0f, 1f}, new Color[]{new Color(90, 255, 150, fora ? 0 : 60), new Color(90, 255, 150, 0)}));
        g.fill(new Ellipse2D.Double(cx - r * 1.5, cy - r * 1.5, r * 3, r * 3));
        if (fora) {
            double f = (t * 0.8) % 1.0;
            g.setColor(new Color(255, 70, 70, (int) (160 * (1 - f))));
            g.setStroke(new BasicStroke(3f));
            double rr = r + 4 + f * 14;
            g.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
        }
        Shape circulo = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - 14, cy - 18), (float) (r * 1.3),
                new float[]{0f, 1f}, new Color[]{new Color(126, 186, 78), new Color(52, 112, 44)}));
        g.fill(circulo);
        Shape clip0 = g.getClip();
        g.clip(circulo);
        java.util.Random rnd = new java.util.Random(animal.getId());
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i < 70; i++) {
            double x = cx - r + rnd.nextDouble() * r * 2, y = cy - r + rnd.nextDouble() * r * 2;
            g.setColor(rnd.nextBoolean() ? new Color(160, 214, 110, 150) : new Color(40, 92, 36, 150));
            g.draw(new Line2D.Double(x, y, x + (rnd.nextDouble() - 0.5) * 2, y - 3 - rnd.nextDouble() * 3));
        }
        double ang = Math.sin(t * 0.6) * 0.5 - 0.3;
        Graphics2D gs = (Graphics2D) g.create();
        gs.translate(cx + 4, cy + 10);
        gs.rotate(ang);
        gs.scale(1.45, 1.45);
        gs.setColor(new Color(0, 0, 0, 70));
        gs.fill(new Ellipse2D.Double(-11, -19, 22, 38));
        gs.dispose();
        Graphics2D gc = (Graphics2D) g.create();
        gc.translate(cx, cy + 4);
        gc.rotate(ang);
        gc.scale(1.45, 1.45);
        VacaArtista.desenhar(gc, pelagem, VacaArtista.Pose.COMENDO, t * 3, false, t, animal.getId());
        gc.dispose();
        g.setClip(clip0);
        g.setStroke(new BasicStroke(3f));
        g.setColor(fora ? new Color(235, 80, 70) : new Color(110, 230, 130));
        g.draw(circulo);

        // ── Nome e raça ──────────────────────────────────────────────────────
        int x0 = 150;
        g.setFont(new Font("Segoe UI", Font.BOLD, 22));
        g.setColor(Tema.GREENL);
        g.drawString(animal.getNome() != null ? animal.getNome() : "Animal", x0, 36);
        FontMetrics fmNome = g.getFontMetrics();
        int nw = fmNome.stringWidth(animal.getNome() != null ? animal.getNome() : "Animal");
        g.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        g.setColor(Tema.TEXT2);
        String sub = (animal.getRaca() != null ? animal.getRaca() : "") + (animal.getSexo() != null ? " · " + animal.getSexo() : "");
        g.drawString(sub, x0 + nw + 12, 35);

        // ── Barras de atributos (2 colunas) ──────────────────────────────────
        int colW = (w - x0 - 24) / 2;
        for (int i = 0; i < barras.size(); i++) {
            Barra b = barras.get(i);
            int bx = x0 + (i % 2) * (colW + 12), by = 92 + (i / 2) * 36;
            g.setFont(new Font("Segoe UI", Font.BOLD, 10));
            g.setColor(Tema.TEXT3);
            g.drawString(b.rotulo(), bx, by);
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Color.WHITE);
            g.drawString(b.valor(), bx + colW - fm.stringWidth(b.valor()), by);
            RoundRectangle2D trilho = new RoundRectangle2D.Double(bx, by + 5, colW, 10, 10, 10);
            g.setColor(new Color(0, 0, 0, 120));
            g.fill(trilho);
            double fr = Math.max(0, Math.min(1, b.fracao()));
            if (fr > 0) {
                RoundRectangle2D cheio = new RoundRectangle2D.Double(bx, by + 5, Math.max(10, colW * fr), 10, 10, 10);
                g.setPaint(new GradientPaint(bx, by + 5, Tema.misturar(b.cor(), Color.WHITE, 0.35), bx, by + 15, b.cor()));
                g.fill(cheio);
                // brilho correndo pela barra
                double f = ((t * 0.5) + i * 0.25) % 1.0;
                Shape c0 = g.getClip();
                g.clip(cheio);
                double gx = bx + f * (colW * fr + 60) - 30;
                g.setPaint(new GradientPaint((float) gx - 20, 0, new Color(255, 255, 255, 0), (float) gx, 0, new Color(255, 255, 255, 90), true));
                g.fill(new Rectangle2D.Double(gx - 20, by + 5, 40, 10));
                g.setClip(c0);
            }
            g.setColor(new Color(255, 255, 255, 40));
            g.setStroke(new BasicStroke(1f));
            g.draw(trilho);
        }
        g.dispose();
    }
}
