package frontend;

import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/**
 * Camada por cima da janela inteira (glass pane), estilo HUD de jogo. Nunca bloqueia cliques.
 *  - faixa brilhante no topo enquanto os dados chegam do banco;
 *  - troca de tela suave (a nova tela "acende");
 *  - avisos de alerta que entram deslizando no canto.
 */
class BarraCarregando extends JComponent {

    private int ativos = 0;
    private long inicio;
    private double t = 0;
    private long fadeInicio = 0;
    private static final long FADE_MS = 220;

    private record Aviso(String titulo, String texto, Color cor, long criado) {}
    private final List<Aviso> avisos = new ArrayList<>();
    private static final long AVISO_MS = 6500;

    private final Timer anim;

    BarraCarregando() {
        setOpaque(false);
        anim = new Timer(16, e -> {
            t += 0.016;
            repaint();
            if (ativos == 0 && !fadeAtivo() && avisos.isEmpty()) ((Timer) e.getSource()).stop();
        });
    }

    // ── Carregando ───────────────────────────────────────────────────────────
    void iniciar() {
        if (ativos++ == 0) {
            inicio = System.currentTimeMillis();
            anim.start();
        }
    }

    boolean ativa() { return ativos > 0; }

    void parar() {
        if (ativos > 0 && --ativos == 0) repaint();
    }

    // ── Troca de tela ────────────────────────────────────────────────────────
    void trocaDeTela() {
        fadeInicio = System.currentTimeMillis();
        anim.start();
    }

    private boolean fadeAtivo() { return System.currentTimeMillis() - fadeInicio < FADE_MS; }

    // ── Avisos ───────────────────────────────────────────────────────────────
    void aviso(String titulo, String texto, Color cor) {
        avisos.add(new Aviso(titulo, texto, cor, System.currentTimeMillis()));
        while (avisos.size() > 3) avisos.remove(0);
        anim.start();
    }

    @Override
    public boolean contains(int x, int y) {
        return false; // nunca intercepta o mouse
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        long agora = System.currentTimeMillis();

        // Tela nova acendendo (escuro -> claro)
        long df = agora - fadeInicio;
        if (df < FADE_MS) {
            float a = 1f - df / (float) FADE_MS;
            g.setColor(new Color(6, 14, 8, (int) (200 * a * a)));
            g.fillRect(0, 52, w, h - 52);
        }

        // Faixa de carregando (só se a espera passar de um instante, para não piscar)
        if (ativos > 0 && agora - inicio > 120) {
            g.setColor(new Color(20, 60, 30, 160));
            g.fillRect(0, 0, w, 3);
            double f = (t * 0.9) % 1.0;
            int seg = Math.max(120, w / 4);
            int x = (int) (-seg + f * (w + seg));
            g.setPaint(new LinearGradientPaint(x, 0, x + seg, 0, new float[]{0f, 0.7f, 1f},
                    new Color[]{new Color(90, 255, 150, 0), new Color(90, 255, 150, 230), new Color(200, 255, 220, 255)}));
            g.fillRect(x, 0, seg, 3);
            g.setColor(new Color(90, 255, 150, 60));
            g.fillRect(x, 3, seg, 3);
        }

        // Avisos no canto (entram deslizando, saem sumindo)
        avisos.removeIf(a -> agora - a.criado() > AVISO_MS);
        int y = 64;
        for (int i = avisos.size() - 1; i >= 0; i--) {
            Aviso a = avisos.get(i);
            long idade = agora - a.criado();
            double entra = Math.min(1, idade / 320.0);
            entra = 1 - Math.pow(1 - entra, 3);
            float alfa = idade > AVISO_MS - 600 ? Math.max(0, (AVISO_MS - idade) / 600f) : 1f;
            int aw = 340, ah = 62;
            int x = (int) (w - 16 - aw + (1 - entra) * (aw + 30));
            desenharAviso(g, a, x, y, aw, ah, alfa, idade);
            y += ah + 10;
        }
        g.dispose();
    }

    private void desenharAviso(Graphics2D g0, Aviso a, int x, int y, int aw, int ah, float alfa, long idade) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alfa));
        // sombra e brilho
        g.setColor(new Color(0, 0, 0, 110));
        g.fill(new RoundRectangle2D.Double(x + 3, y + 5, aw, ah, 14, 14));
        double pulso = 0.5 + 0.5 * Math.sin(idade / 140.0);
        g.setColor(new Color(a.cor().getRed(), a.cor().getGreen(), a.cor().getBlue(), (int) (40 + 40 * pulso)));
        g.setStroke(new BasicStroke(6f));
        g.draw(new RoundRectangle2D.Double(x, y, aw, ah, 14, 14));
        g.setPaint(new GradientPaint(x, y, new Color(30, 22, 22, 245), x, y + ah, new Color(16, 12, 12, 245)));
        g.fill(new RoundRectangle2D.Double(x, y, aw, ah, 14, 14));
        g.setColor(a.cor());
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new RoundRectangle2D.Double(x, y, aw, ah, 14, 14));
        // ícone
        int cx = x + 30, cy = y + ah / 2;
        g.setColor(new Color(a.cor().getRed(), a.cor().getGreen(), a.cor().getBlue(), 70));
        g.fill(new Ellipse2D.Double(cx - 17, cy - 17, 34, 34));
        g.setColor(a.cor());
        g.fill(new Ellipse2D.Double(cx - 11, cy - 11, 22, 22));
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI", Font.BOLD, 15));
        g.drawString("!", cx - 2, cy + 6);
        // textos
        g.setFont(new Font("Segoe UI", Font.BOLD, 12));
        g.setColor(a.cor());
        g.drawString(a.titulo(), x + 56, y + 24);
        g.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        g.setColor(new Color(235, 235, 235));
        String txt = a.texto();
        FontMetrics fm = g.getFontMetrics();
        while (fm.stringWidth(txt) > aw - 70 && txt.length() > 4) txt = txt.substring(0, txt.length() - 2);
        if (!txt.equals(a.texto())) txt = txt + "…";
        g.drawString(txt, x + 56, y + 43);
        // barra do tempo restante
        double resta = 1 - Math.min(1, idade / (double) AVISO_MS);
        g.setColor(new Color(a.cor().getRed(), a.cor().getGreen(), a.cor().getBlue(), 160));
        g.fill(new RoundRectangle2D.Double(x + 10, y + ah - 5, (aw - 20) * resta, 2.5, 2, 2));
        g.dispose();
    }
}
