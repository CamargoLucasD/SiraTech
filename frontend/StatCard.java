package frontend;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import javax.swing.*;

/**
 * StatCard — cartão de número do painel, com visual de jogo:
 *  - número que "conta" até o valor novo;
 *  - ícone dentro de um círculo brilhante;
 *  - brilho na borda quando o mouse passa;
 *  - anel pulsando quando o cartão é de alerta e o número é maior que zero.
 */
public class StatCard extends JPanel {

    private final String rotulo;
    private String sub;
    private final Color cor;
    private final FlatSVGIcon icone;
    private String valorTexto;
    private double mostrado = 0, alvo = 0;
    private boolean numerico;
    private float hover = 0;
    private double tempo = 0;
    private final Timer animacao;

    private static FlatSVGIcon ico(String name, int size) {
        try {
            FlatSVGIcon i = new FlatSVGIcon("icons/" + name + ".svg", size, size);
            return i.hasFound() ? i : null;
        } catch (Exception e) {
            return null;
        }
    }

    public StatCard(String label, String valor, Color corValor, String sub) {
        this(label, valor, corValor, sub, null);
    }

    public StatCard(String label, String valor, Color corValor, String sub, String nomeIcone) {
        this.rotulo = label;
        this.sub = sub;
        this.cor = corValor;
        FlatSVGIcon i = nomeIcone != null ? ico(nomeIcone, 22) : null;
        if (i != null) i.setColorFilter(new FlatSVGIcon.ColorFilter(c -> corValor));
        this.icone = i;
        setOpaque(false);
        setPreferredSize(new Dimension(220, 112));
        definirValor(valor, true);

        animacao = new Timer(33, e -> {
            tempo += 0.033;
            boolean mexendo = false;
            if (numerico && Math.abs(alvo - mostrado) > 0.01) {
                mostrado += (alvo - mostrado) * 0.12;
                if (Math.abs(alvo - mostrado) < 0.5) mostrado = alvo;
                mexendo = true;
            }
            if (alerta()) mexendo = true;
            repaint();
            if (!mexendo && !isShowing()) ((Timer) e.getSource()).stop();
        });
        animacao.start();

        addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { animarHover(1); }
            public void mouseExited(MouseEvent e)  { animarHover(0); }
        });
        addHierarchyListener(e -> { if (isShowing() && !animacao.isRunning()) animacao.start(); });
    }

    private void animarHover(float alvoH) {
        Timer t = new Timer(16, null);
        t.addActionListener(e -> {
            hover += (alvoH - hover) * 0.25f;
            if (Math.abs(alvoH - hover) < 0.02f) { hover = alvoH; t.stop(); }
            repaint();
        });
        t.start();
    }

    /** Cartões vermelhos (alertas) com número acima de zero ganham um anel pulsando. */
    private boolean alerta() {
        return cor.getRed() > 180 && cor.getGreen() < 120 && numerico && alvo > 0;
    }

    private void definirValor(String valor, boolean inicial) {
        valorTexto = valor;
        try {
            alvo = Double.parseDouble(valor.trim());
            numerico = true;
            if (inicial) mostrado = 0;     // conta do zero na primeira vez
        } catch (Exception ex) {
            numerico = false;
        }
    }

    /** Troca o texto pequeno de baixo. */
    public void setSub(String s) {
        if (!java.util.Objects.equals(s, sub)) { sub = s; repaint(); }
    }

    public void atualizar(String novoValor) {
        definirValor(novoValor, false);
        if (!animacao.isRunning()) animacao.start();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();

        // Brilho externo (hover)
        if (hover > 0.02f) {
            for (int i = 4; i >= 1; i--) {
                g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (16 * hover * (5 - i))));
                g.setStroke(new BasicStroke(i * 2f));
                g.drawRoundRect(2, 2, w - 5, h - 6, 18, 18);
            }
        }
        // Sombra + corpo
        g.setColor(new Color(0, 0, 0, 80));
        g.fillRoundRect(3, 5, w - 5, h - 6, 18, 18);
        g.setPaint(new GradientPaint(0, 0, Tema.misturar(Tema.CARD, cor, 0.10), w, h, Tema.misturar(Tema.CARD, Color.BLACK, 0.25)));
        g.fillRoundRect(1, 1, w - 4, h - 6, 18, 18);

        // Mancha de luz da cor do cartão no canto
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w - 40, 34), 90f,
            new float[]{0f, 1f}, new Color[]{new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 55), new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 0)}));
        g.fillRoundRect(1, 1, w - 4, h - 6, 18, 18);

        // Faixa de destaque no topo
        g.setPaint(new GradientPaint(16, 0, cor, w - 16, 0, new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 40)));
        g.fillRoundRect(16, 1, w - 36, 3, 3, 3);

        // Contorno
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (70 + 110 * hover)));
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(1, 1, w - 4, h - 7, 18, 18);

        // Ícone num círculo brilhante
        int cx = w - 40, cy = 38, r = 20;
        if (alerta()) {
            double f = (tempo * 0.8) % 1.0;
            double rr = r + f * 16;
            g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (150 * (1 - f))));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
        }
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 40));
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 140));
        g.setStroke(new BasicStroke(1.4f));
        g.drawOval(cx - r, cy - r, r * 2, r * 2);
        if (icone != null) {
            icone.paintIcon(this, g, cx - icone.getIconWidth() / 2, cy - icone.getIconHeight() / 2);
        } else {
            g.setColor(cor);
            g.fillOval(cx - 5, cy - 5, 10, 10);
        }

        // Rótulo
        g.setFont(new Font("Segoe UI", Font.BOLD, 11));
        g.setColor(Tema.TEXT2);
        g.drawString(rotulo, 20, 30);

        // Valor (contando)
        String txt = numerico ? String.valueOf((long) Math.round(mostrado)) : valorTexto;
        g.setFont(new Font("Segoe UI", Font.BOLD, 34));
        FontMetrics fm = g.getFontMetrics();
        int vy = 72;
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 60));
        g.drawString(txt, 21, vy + 2);
        g.setColor(Tema.misturar(cor, Color.WHITE, 0.15));
        g.drawString(txt, 20, vy);

        // Subtítulo
        g.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        g.setColor(Tema.TEXT3);
        g.drawString(sub, 22 + fm.stringWidth(txt) + 8, vy);

        // Barrinha decorativa embaixo (pulsa devagar)
        double puls = 0.5 + 0.5 * Math.sin(tempo * 2);
        g.setColor(new Color(255, 255, 255, 14));
        g.fillRoundRect(20, h - 20, w - 44, 4, 4, 4);
        g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int) (120 + 80 * puls)));
        int pw = numerico ? (int) ((w - 44) * Math.min(1, 0.25 + Math.min(1, mostrado / Math.max(1, alvo)) * 0.75)) : (w - 44);
        g.fillRoundRect(20, h - 20, pw, 4, 4, 4);
        g.dispose();
    }
}
