package frontend;

import backend.Animal;
import backend.Genealogia;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/**
 * Desenho da árvore da família (etapa 13): avós em cima, pai e mãe, o animal no meio
 * e os filhos embaixo. Clicar num parente põe ele no centro.
 *
 * Arquivo igual no jogo e no SiraTech (não depende do tema de nenhum dos dois).
 */
class ArvoreFamilia extends JComponent {

    static final Color FUNDO = new Color(14, 30, 18), CAIXA = new Color(28, 56, 34), CAIXA_FOCO = new Color(40, 92, 50),
        BORDA = new Color(90, 170, 100), BORDA_FORA = new Color(110, 120, 110), TEXTO = new Color(235, 245, 235),
        TEXTO_SEC = new Color(160, 190, 165), OURO = new Color(250, 200, 70), MACHO = new Color(110, 170, 255),
        FEMEA = new Color(255, 140, 190), ALERTA = new Color(255, 170, 60);
    static final int CW = 150, CH = 60, MAX_FILHOS = 5;

    private final Collection<Animal> todos;
    private Genealogia g;
    private final List<Object[]> alvos = new ArrayList<>();   // {Rectangle, Animal}
    private java.util.function.Consumer<Animal> aoMudar;

    ArvoreFamilia(Animal foco, Collection<Animal> todos) {
        this.todos = todos;
        setFoco(foco);
        setPreferredSize(new Dimension(4 * CW + 5 * 12, 4 * CH + 3 * 40 + 34));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                for (Object[] o : alvos)
                    if (((Rectangle) o[0]).contains(e.getPoint()) && o[1] != null && ((Animal) o[1]).getId() != g.animal.getId()) {
                        setFoco((Animal) o[1]);
                        if (aoMudar != null) aoMudar.accept(g.animal);
                        return;
                    }
            }
        });
    }

    void setFoco(Animal a) { g = Genealogia.de(a, todos); repaint(); }
    Genealogia genealogia() { return g; }
    void aoMudarFoco(java.util.function.Consumer<Animal> c) { aoMudar = c; }

    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D gr = (Graphics2D) g0.create();
        gr.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gr.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        gr.setColor(FUNDO);
        gr.fill(new RoundRectangle2D.Double(0, 0, w - 1, h - 1, 14, 14));
        alvos.clear();

        int gap = Math.max(22, Math.min(48, (h - 4 * CH - 30) / 3)), y0 = 14, y1 = y0 + CH + gap, y2 = y1 + CH + gap, y3 = y2 + CH + gap;   // espaço se ajusta à altura
        int cx = w / 2;
        // avós
        int passo = Math.min(CW + 14, (w - 20) / 4);
        int[] xa = new int[4];
        for (int i = 0; i < 4; i++) xa[i] = cx - 2 * passo + passo / 2 + i * passo;
        int xPai = (xa[0] + xa[1]) / 2, xMae = (xa[2] + xa[3]) / 2;

        gr.setStroke(new BasicStroke(1.6f));
        gr.setColor(new Color(90, 170, 100, 150));
        ligar(gr, xa[0], y0 + CH, xPai, y1);
        ligar(gr, xa[1], y0 + CH, xPai, y1);
        ligar(gr, xa[2], y0 + CH, xMae, y1);
        ligar(gr, xa[3], y0 + CH, xMae, y1);
        ligar(gr, xPai, y1 + CH, cx, y2);
        ligar(gr, xMae, y1 + CH, cx, y2);

        caixa(gr, xa[0], y0, g.avoPaterno, "avô paterno", semen(g.pai, g.avoPaterno));
        caixa(gr, xa[1], y0, g.avoPaterna, "avó paterna", null);
        caixa(gr, xa[2], y0, g.avoMaterno, "avô materno", semen(g.mae, g.avoMaterno));
        caixa(gr, xa[3], y0, g.avoMaterna, "avó materna", null);
        caixa(gr, xPai, y1, g.pai, "pai", g.pai == null && g.animal.getPaiNome() != null ? g.animal.getPaiNome() : null);
        caixa(gr, xMae, y1, g.mae, "mãe", null);
        caixa(gr, cx, y2, g.animal, null, null);

        // filhos
        List<Animal> fs = g.filhos;
        int n = Math.min(fs.size(), MAX_FILHOS);
        if (n == 0) {
            gr.setFont(new Font("SansSerif", Font.ITALIC, 12));
            gr.setColor(TEXTO_SEC);
            centro(gr, "sem filhos no cadastro", cx, y3 + CH / 2 + 4);
        } else {
            int pf = Math.min(CW + 10, (w - 20) / n);
            for (int i = 0; i < n; i++) {
                int xf = cx - (n - 1) * pf / 2 + i * pf;
                gr.setColor(new Color(90, 170, 100, 150));
                ligar(gr, cx, y2 + CH, xf, y3);
            }
            for (int i = 0; i < n; i++) {
                int xf = cx - (n - 1) * pf / 2 + i * pf;
                caixa(gr, xf, y3, fs.get(i), i == n - 1 && fs.size() > n ? "e mais " + (fs.size() - n) : null, null);
            }
        }
        if (g.filhoDeParentes()) {
            gr.setFont(new Font("SansSerif", Font.BOLD, 11));
            gr.setColor(ALERTA);
            centro(gr, "⚠ filho(a) de parentes — cria mais fraca", cx, y2 - 8);
        }
        gr.dispose();
    }

    /** Nome do pai de sêmen de um parente (quando o pai dele não está no cadastro). */
    private static String semen(Animal filho, Animal paiNoCadastro) {
        return filho != null && paiNoCadastro == null && filho.getPaiId() == null ? filho.getPaiNome() : null;
    }

    private static void ligar(Graphics2D g, int x1, int y1, int x2, int y2) {
        int ym = (y1 + y2) / 2;
        Path2D p = new Path2D.Double();
        p.moveTo(x1, y1);
        p.curveTo(x1, ym, x2, ym, x2, y2);
        g.draw(p);
    }

    private void caixa(Graphics2D g, int cx, int y, Animal a, String papel, String nomeFora) {
        int x = cx - CW / 2;
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y, CW, CH, 12, 12);
        boolean foco = a != null && a.getId() == this.g.animal.getId();
        boolean fora = a != null && a.getStatus() != null && !"Ativo".equalsIgnoreCase(a.getStatus());
        if (a == null && nomeFora == null) {
            g.setColor(new Color(255, 255, 255, 14));
            g.fill(r);
            g.setColor(new Color(150, 170, 150, 110));
            g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{5, 4}, 0));
            g.draw(r);
            g.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g.setColor(TEXTO_SEC);
            centro(g, papel != null ? papel : "", cx, y + 24);
            centro(g, "desconhecido", cx, y + 42);
            return;
        }
        g.setColor(foco ? CAIXA_FOCO : CAIXA);
        g.fill(r);
        g.setStroke(new BasicStroke(foco ? 2.4f : 1.3f));
        g.setColor(foco ? OURO : fora ? BORDA_FORA : BORDA);
        g.draw(r);
        if (a == null) {   // pai de fora (sêmen)
            g.setFont(new Font("SansSerif", Font.PLAIN, 10));
            g.setColor(TEXTO_SEC);
            centro(g, papel, cx, y + 15);
            g.setFont(new Font("SansSerif", Font.BOLD, 12));
            g.setColor(TEXTO);
            centro(g, cortar(g, nomeFora, CW - 12), cx, y + 33);
            g.setFont(new Font("SansSerif", Font.PLAIN, 10));
            g.setColor(TEXTO_SEC);
            centro(g, "touro de central", cx, y + 50);
            return;
        }
        alvos.add(new Object[]{r.getBounds(), a});
        boolean m = a.getSexo() != null && a.getSexo().toUpperCase().startsWith("M");
        g.setColor(m ? MACHO : FEMEA);
        g.fill(new Ellipse2D.Double(x + 8, y + 8, 8, 8));
        g.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g.setColor(TEXTO_SEC);
        String topo = (papel != null ? papel + " · " : "") + (a.getRaca() != null ? a.getRaca() : "");
        g.drawString(cortar(g, topo, CW - 26), x + 21, y + 16);
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.setColor(fora ? TEXTO_SEC : TEXTO);
        String nome = Genealogia.nome(a) + (fora ? " (" + a.getStatus().toLowerCase() + ")" : "");
        g.drawString(cortar(g, nome, CW - 14), x + 8, y + 33);
        // notas: três barrinhas (leite, peso, resistência)
        if (a.temNotas()) {
            int[] ns = {a.getNotaLeite(), a.getNotaPeso(), a.getNotaResistencia()};
            String[] rot = {"L", "P", "R"};
            Color[] cor = {new Color(240, 240, 255), new Color(250, 190, 60), new Color(90, 210, 120)};
            g.setFont(new Font("SansSerif", Font.BOLD, 9));
            for (int i = 0; i < 3; i++) {
                int bx = x + 8 + i * 46, by = y + 42;
                g.setColor(TEXTO_SEC);
                g.drawString(rot[i], bx, by + 9);
                for (int k = 0; k < 5; k++) {
                    g.setColor(k < ns[i] ? cor[i] : new Color(255, 255, 255, 35));
                    g.fillRect(bx + 8 + k * 6, by + 2, 4, 8);
                }
            }
        } else {
            g.setFont(new Font("SansSerif", Font.ITALIC, 10));
            g.setColor(TEXTO_SEC);
            g.drawString("sem notas", x + 8, y + 51);
        }
    }

    private static void centro(Graphics2D g, String s, int cx, int y) {
        g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, y);
    }

    private static String cortar(Graphics2D g, String s, int max) {
        if (s == null) return "";
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(s) <= max) return s;
        while (s.length() > 1 && fm.stringWidth(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }
}
