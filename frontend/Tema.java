package frontend;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.util.*;
import java.util.List;

public class Tema {

    // ── Cores ─────────────────────────────────────────────────────────────────
    public static final Color BG     = new Color(10,  20,  12);
    public static final Color BG2    = new Color(15,  28,  17);
    public static final Color BG3    = new Color(20,  35,  22);
    public static final Color CARD   = new Color(24,  40,  26);
    public static final Color GREEN  = new Color(34,  139, 34);
    public static final Color GREEN2 = new Color(46,  160, 46);
    public static final Color GREEN3 = new Color(72,  199, 72);
    public static final Color GREENL = new Color(120, 230, 120);
    public static final Color CYAN   = new Color(0,   220, 200);
    public static final Color CYAN2  = new Color(0,   240, 220);   // hover do cyan
    public static final Color TEXT   = new Color(230, 245, 232);
    public static final Color TEXT2  = new Color(160, 200, 165);
    public static final Color TEXT3  = new Color(100, 150, 105);
    public static final Color RED    = new Color(220, 50,  50);
    public static final Color AMBER  = new Color(240, 160, 30);
    public static final Color BORDER = new Color(32,  58,  35);
    public static final Color PURPLE = new Color(150, 80,  220);
    public static final Color BLUE   = new Color(60,  140, 220);

    // ── Fontes ────────────────────────────────────────────────────────────────
    public static final Font F_TITLE = new Font("Segoe UI", Font.BOLD,  15);
    public static final Font F_LABEL = new Font("Segoe UI", Font.BOLD,  11);
    public static final Font F_BODY  = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font F_BIG   = new Font("Segoe UI", Font.BOLD,  28);
    public static final Font F_SMALL = new Font("Segoe UI", Font.PLAIN, 10);
    public static final Font F_MONO  = new Font("Courier New", Font.BOLD, 13);
    public static final Font F_H2    = new Font("Segoe UI", Font.BOLD,  13);

    // ── Utilitário de foco ────────────────────────────────────────────────────
    public static void semFoco(JButton b) {
        b.setFocusPainted(false);
        b.setBorderPainted(true);
        b.setContentAreaFilled(true);
        b.setOpaque(true);
    }

    // ── Campos de texto ───────────────────────────────────────────────────────
    public static JTextField criarCampo(String ph) {
        JTextField f = new JTextField(ph);
        f.setBackground(BG3);
        f.setForeground(TEXT);
        f.setCaretColor(GREENL);
        arredondar(f, 7, 12);
        f.setFont(F_BODY);
        return f;
    }

    public static JPasswordField criarSenha() {
        JPasswordField f = new JPasswordField();
        f.setBackground(BG3);
        f.setForeground(TEXT);
        f.setCaretColor(GREENL);
        arredondar(f, 7, 12);
        f.setFont(F_BODY);
        return f;
    }

    // ── ComboBox ──────────────────────────────────────────────────────────────
    public static JComboBox<String> criarCombo(String... ops) {
        JComboBox<String> c = new JComboBox<>(ops);
        c.setBackground(BG3);
        c.setForeground(TEXT);
        c.setFont(F_BODY);
        // borda arredondada do próprio FlatLaf (cantos definidos em frontend.java)
        return c;
    }

    // ── Botões ────────────────────────────────────────────────────────────────

    /** Verde — ações principais: salvar, cadastrar, confirmar */
    public static JButton criarBotaoPrimario(String t) {
        JButton b = new Botao(t);
        b.setBackground(GREEN);
        b.setForeground(Color.WHITE);
        b.setFont(F_LABEL);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(90, 220, 110), 1),
                BorderFactory.createEmptyBorder(8, 20, 8, 20)));
        semFoco(b);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { b.setBackground(GREEN2); }
            public void mouseExited(MouseEvent e)  { b.setBackground(GREEN);  }
        });
        return b;
    }

    /** Cinza escuro — ações comuns: cancelar, exportar, filtrar */
    public static JButton criarBotaoSecundario(String t) {
        JButton b = new Botao(t);
        b.setBackground(BG3);
        b.setForeground(TEXT2);
        b.setFont(F_LABEL);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));
        semFoco(b);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // hover: borda e texto ficam mais claros
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                b.setBackground(new Color(28, 48, 30));
                b.setForeground(GREENL);
                b.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(50, 90, 54), 1),
                        BorderFactory.createEmptyBorder(8, 18, 8, 18)));
            }
            public void mouseExited(MouseEvent e) {
                b.setBackground(BG3);
                b.setForeground(TEXT2);
                b.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER, 1),
                        BorderFactory.createEmptyBorder(8, 18, 8, 18)));
            }
        });
        return b;
    }

    /** Vermelho — SOMENTE exclusão/remoção permanente */
    public static JButton criarBotaoPerigo(String t) {
        JButton b = new Botao(t);
        b.setBackground(new Color(80, 20, 20));
        b.setForeground(RED);
        b.setFont(F_LABEL);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(RED, 1),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));
        semFoco(b);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // hover: fundo fica um pouco mais aceso
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { b.setBackground(new Color(110, 25, 25)); }
            public void mouseExited(MouseEvent e)  { b.setBackground(new Color(80,  20, 20)); }
        });
        return b;
    }

    /** Ciano — ações de detalhe/edição secundária */
    public static JButton criarBotaoCyan(String t) {
        JButton b = new Botao(t);
        b.setBackground(new Color(0, 60, 58));
        b.setForeground(CYAN);
        b.setFont(F_LABEL);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0, 120, 110), 1),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)));
        semFoco(b);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // hover: fundo e texto mais claros
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                b.setBackground(new Color(0, 80, 76));
                b.setForeground(CYAN2);
            }
            public void mouseExited(MouseEvent e) {
                b.setBackground(new Color(0, 60, 58));
                b.setForeground(CYAN);
            }
        });
        return b;
    }

    /** Botão de refresh — recebe ícone SVG nas telas via setIcon() */
    public static JButton criarBotaoRefresh() {
        JButton b = new Botao();
        b.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        b.setBackground(BG2);
        b.setForeground(TEXT3);
        b.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        semFoco(b);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setToolTipText("Atualizar dados");
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                b.setBackground(new Color(20, 42, 22));
                b.setForeground(GREENL);
            }
            public void mouseExited(MouseEvent e) {
                b.setBackground(BG2);
                b.setForeground(TEXT3);
            }
        });
        return b;
    }

    // ── Card ──────────────────────────────────────────────────────────────────
    public static JPanel criarCard() {
        JPanel p = new Cartao();
        p.setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));
        return p;
    }

    // ── Separador horizontal ──────────────────────────────────────────────────
    /** Linha divisória fina para separar seções dentro de cards */
    public static JSeparator criarSeparador() {
        JSeparator sep = new JSeparator();
        sep.setForeground(BORDER);
        sep.setBackground(CARD);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return sep;
    }

    // ── Label ─────────────────────────────────────────────────────────────────
    public static JLabel criarLabel(String t, Font f, Color c) {
        JLabel l = new JLabel(t);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }

    // ── Tabela ────────────────────────────────────────────────────────────────
    public static JTable criarTabela(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setBackground(BG3);
        t.setForeground(TEXT2);
        t.setGridColor(new Color(30, 52, 32));
        t.setShowHorizontalLines(false);
        t.setShowVerticalLines(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFont(F_BODY);
        t.setRowHeight(34);
        t.setSelectionBackground(new Color(36, 92, 40));
        t.setSelectionForeground(Color.WHITE);
        t.setDefaultRenderer(Object.class, new RendererLinha());
        t.setDefaultRenderer(Number.class, new RendererLinha());
        t.getTableHeader().setDefaultRenderer(new RendererCabecalho());
        t.getTableHeader().setBackground(new Color(16, 30, 18));
        t.getTableHeader().setForeground(GREENL);
        t.getTableHeader().setFont(F_LABEL);
        t.getTableHeader().setPreferredSize(new Dimension(0, 36));
        t.getTableHeader().setReorderingAllowed(false);
        // Coluna "STATUS" ganha a pílula colorida automaticamente
        for (int i = 0; i < m.getColumnCount(); i++) {
            String nome = String.valueOf(m.getColumnName(i)).toUpperCase();
            if (nome.equals("STATUS") || nome.equals("SITUAÇÃO") || nome.equals("SITUACAO")) {
                t.getColumnModel().getColumn(i).setCellRenderer(new RendererStatus());
            }
        }
        return t;
    }

    // ── ScrollPane ────────────────────────────────────────────────────────────
    public static JScrollPane criarScroll(JTable tb) {
        JScrollPane s = new JScrollPane(tb);
        s.getViewport().setBackground(BG3);
        s.setBorder(BorderFactory.createLineBorder(new Color(36, 66, 40), 1));
        return s;
    }

    // ── TabbedPane ────────────────────────────────────────────────────────────
    public static JTabbedPane criarAbas() {
        JTabbedPane tp = new JTabbedPane();
        tp.setBackground(BG);
        tp.setForeground(TEXT2);
        tp.setFont(F_LABEL);
        tp.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        return tp;
    }

    // ── Layouts de formulário ─────────────────────────────────────────────────

    /** Dois campos lado a lado com labels acima */
    public static JPanel par(String l1, JComponent c1, String l2, JComponent c2) {
        JPanel p = new JPanel(new GridLayout(1, 2, 8, 0));
        p.setBackground(CARD);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));

        JPanel p1 = new JPanel(new BorderLayout(0, 4));
        p1.setBackground(CARD);
        p1.add(criarLabel(l1, F_SMALL, TEXT3), BorderLayout.NORTH);
        p1.add(c1, BorderLayout.CENTER);

        JPanel p2 = new JPanel(new BorderLayout(0, 4));
        p2.setBackground(CARD);
        p2.add(criarLabel(l2, F_SMALL, TEXT3), BorderLayout.NORTH);
        p2.add(c2, BorderLayout.CENTER);

        p.add(p1);
        p.add(p2);
        return p;
    }

    /** Campo único com label acima */
    public static JPanel campo(String label, JComponent c) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setBackground(CARD);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        p.add(criarLabel(label, F_SMALL, TEXT3), BorderLayout.NORTH);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // VISUAL DE JOGO — componentes arredondados com brilho
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Botão arredondado: pinta o fundo com degradê e a borda arredondada.
     * Funciona com o código antigo: setBackground / setBorder(LineBorder) continuam valendo
     * (a cor da LineBorder vira a cor do contorno arredondado).
     */
    public static class Botao extends JButton {
        private boolean preencher = true;
        private float brilho = 0f;
        private final javax.swing.Timer animacao;

        public Botao() { this(""); }

        public Botao(String texto) {
            super(texto);
            super.setContentAreaFilled(false);
            super.setBorderPainted(false);
            super.setOpaque(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            animacao = new javax.swing.Timer(16, e -> {
                float alvo = getModel().isRollover() && isEnabled() ? 1f : 0f;
                brilho += (alvo - brilho) * 0.25f;
                if (Math.abs(alvo - brilho) < 0.02f) { brilho = alvo; ((javax.swing.Timer) e.getSource()).stop(); }
                repaint();
            });
            getModel().addChangeListener(e -> { if (!animacao.isRunning()) animacao.start(); });
        }

        @Override public void setContentAreaFilled(boolean b) { preencher = b; repaint(); }
        @Override public void setOpaque(boolean b) { super.setOpaque(false); }
        @Override public void setBorderPainted(boolean b) { super.setBorderPainted(false); }

        private Color corContorno() {
            Border b = getBorder();
            if (b instanceof CompoundBorder cb) b = cb.getOutsideBorder();
            if (b instanceof LineBorder lb) return lb.getLineColor();
            return null;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            int arco = Math.min(14, h);
            Color bg = getBackground();
            Color contorno = corContorno();
            if (preencher && bg != null) {
                // Brilho em volta quando o mouse passa
                if (brilho > 0.02f) {
                    Color gl = contorno != null ? contorno : bg;
                    for (int i = 3; i >= 1; i--) {
                        g.setColor(new Color(gl.getRed(), gl.getGreen(), gl.getBlue(), (int) (22 * brilho * (4 - i))));
                        g.setStroke(new BasicStroke(i * 2f));
                        g.drawRoundRect(1, 1, w - 3, h - 3, arco, arco);
                    }
                }
                Color topo = misturar(bg, Color.WHITE, 0.12 + 0.08 * brilho);
                Color base = misturar(bg, Color.BLACK, 0.12);
                if (getModel().isPressed()) { Color t = topo; topo = base; base = t; }
                g.setPaint(new GradientPaint(0, 0, topo, 0, h, base));
                g.fillRoundRect(1, 1, w - 2, h - 2, arco, arco);
                g.setColor(new Color(255, 255, 255, 28));
                g.drawLine(arco / 2, 2, w - arco / 2, 2);
            }
            if (contorno != null) {
                g.setColor(contorno);
                g.setStroke(new BasicStroke(1f));
                g.drawRoundRect(1, 1, w - 3, h - 3, arco, arco);
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** Cartão arredondado com degradê suave e contorno brilhante. */
    public static class Cartao extends JPanel {
        private Color destaque;
        public Cartao() { this(null); }
        public Cartao(Color destaque) {
            this.destaque = destaque;
            setOpaque(false);
            setBackground(CARD);
        }
        public void setDestaque(Color c) { destaque = c; repaint(); }

        /** Painéis internos da cor do cartão ficam transparentes (sem "quadrados" dentro do cartão). */
        @Override
        public void doLayout() {
            super.doLayout();
            transparente(this);
        }

        private static void transparente(Container c) {
            for (Component k : c.getComponents()) {
                if (k instanceof JPanel p && !(p instanceof Cartao) && p.isOpaque()) {
                    Color b = p.getBackground();
                    if (b != null && (b.equals(CARD) || b.equals(BG2) || b.equals(BG3) || b.equals(BG))) {
                        p.setOpaque(false);
                    }
                }
                if (k instanceof Container ct && !(k instanceof JScrollPane) && !(k instanceof JTable)) transparente(ct);
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            // sombra
            g.setColor(new Color(0, 0, 0, 70));
            g.fillRoundRect(2, 4, w - 3, h - 4, 18, 18);
            // corpo
            g.setPaint(new GradientPaint(0, 0, misturar(getBackground(), Color.WHITE, 0.05), 0, h, misturar(getBackground(), Color.BLACK, 0.18)));
            g.fillRoundRect(0, 0, w - 1, h - 3, 16, 16);
            // contorno
            Color c = destaque != null ? destaque : new Color(60, 110, 64);
            g.setPaint(new GradientPaint(0, 0, new Color(c.getRed(), c.getGreen(), c.getBlue(), 150), 0, h,
                new Color(c.getRed(), c.getGreen(), c.getBlue(), 30)));
            g.setStroke(new BasicStroke(1.2f));
            g.drawRoundRect(0, 0, w - 2, h - 4, 16, 16);
            // brilho no topo
            g.setColor(new Color(255, 255, 255, 18));
            g.drawLine(14, 1, w - 16, 1);
            g.dispose();
        }
    }

    /** Borda arredondada para campos de texto e combos (acende quando o campo está em foco). */
    public static class BordaRedonda extends AbstractBorder {
        private final Insets margem;
        public BordaRedonda(int v, int hz) { margem = new Insets(v, hz, v, hz); }
        @Override
        public void paintBorder(Component c, Graphics g0, int x, int y, int w, int h) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean foco = c.hasFocus();
            if (foco) {
                g.setColor(new Color(72, 199, 72, 50));
                g.setStroke(new BasicStroke(3f));
                g.drawRoundRect(x + 1, y + 1, w - 3, h - 3, 12, 12);
            }
            g.setColor(foco ? GREEN3 : new Color(46, 84, 50));
            g.setStroke(new BasicStroke(1f));
            g.drawRoundRect(x, y, w - 1, h - 1, 12, 12);
            g.dispose();
        }
        @Override public Insets getBorderInsets(Component c) { return new Insets(margem.top, margem.left, margem.bottom, margem.right); }
    }

    /** Liga a borda arredondada e faz ela acender no foco. */
    public static <T extends JComponent> T arredondar(T campo, int v, int hz) {
        campo.setBorder(new BordaRedonda(v, hz));
        campo.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) { campo.repaint(); }
            public void focusLost(FocusEvent e)   { campo.repaint(); }
        });
        return campo;
    }

    /** Desenha uma "pílula" colorida de status dentro da célula da tabela. */
    public static class RendererStatus extends DefaultTableCellRenderer {
        private final java.util.function.Function<String, Color> corFn;
        public RendererStatus() { this(Tema::corDoStatus); }
        public RendererStatus(java.util.function.Function<String, Color> corFn) { this.corFn = corFn; }
        private Color cor = GREEN3;
        private String texto = "";
        private boolean selecionada;
        private Color fundo;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            texto = v == null ? "" : v.toString();
            cor = corFn.apply(texto);
            texto = texto.replace('_', ' ');
            selecionada = sel;
            fundo = sel ? t.getSelectionBackground() : (row % 2 == 0 ? BG3 : LINHA_ALT);
            setText("");
            return this;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(fundo);
            g.fillRect(0, 0, getWidth(), getHeight());
            if (!texto.isEmpty()) {
                g.setFont(new Font("Segoe UI", Font.BOLD, 11));
                FontMetrics fm = g.getFontMetrics();
                int tw = fm.stringWidth(texto), pw = tw + 26, ph = 20;
                int px = 8, py = (getHeight() - ph) / 2;
                g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), selecionada ? 70 : 45));
                g.fillRoundRect(px, py, pw, ph, ph, ph);
                g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), 160));
                g.drawRoundRect(px, py, pw - 1, ph - 1, ph, ph);
                g.setColor(cor);
                g.fillOval(px + 8, py + ph / 2 - 3, 6, 6);
                g.drawString(texto, px + 18, py + (ph + fm.getAscent()) / 2 - 2);
            }
            g.dispose();
        }
    }

    public static final Color LINHA_ALT = new Color(24, 42, 26);

    /** Bateria: barrinha que enche e muda de cor (verde, amarelo, vermelho). */
    public static class RendererBateria extends DefaultTableCellRenderer {
        private int pct = -1;
        private String texto = "";
        private Color fundo;
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            texto = v == null ? "" : v.toString();
            try { pct = Integer.parseInt(texto.replace("%", "").trim()); } catch (Exception e) { pct = -1; }
            fundo = sel ? t.getSelectionBackground() : (row % 2 == 0 ? BG3 : LINHA_ALT);
            setText("");
            return this;
        }
        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(fundo);
            g.fillRect(0, 0, getWidth(), getHeight());
            int x = 10, h = 12, y = (getHeight() - h) / 2, w = Math.min(90, getWidth() - 60);
            if (pct >= 0 && w > 20) {
                Color c = pct <= Preferencias.limiteBateria() ? RED : pct <= 50 ? AMBER : GREEN3;
                g.setColor(new Color(255, 255, 255, 18));
                g.fillRoundRect(x, y, w, h, 5, 5);
                g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 140));
                g.drawRoundRect(x, y, w, h, 5, 5);
                g.fillRect(x + w + 1, y + 3, 3, h - 6);
                g.setPaint(new GradientPaint(0, y, misturar(c, Color.WHITE, 0.2), 0, y + h, misturar(c, Color.BLACK, 0.3)));
                g.fillRoundRect(x + 2, y + 2, Math.max(2, (w - 4) * pct / 100), h - 4, 3, 3);
                g.setFont(new Font("Segoe UI", Font.BOLD, 11));
                g.setColor(c);
                g.drawString(pct + "%", x + w + 10, y + h - 1);
            } else {
                g.setColor(TEXT2);
                g.drawString(texto, x, getHeight() / 2 + 4);
            }
            g.dispose();
        }
    }

    /** Cor padrão para cada palavra de status usada no sistema. */
    public static Color corDoStatus(String s) {
        String t = s == null ? "" : s.toLowerCase();
        if (t.contains("ativo") && !t.contains("inativ")) return GREEN3;
        if (t.contains("dentro") || t.contains("ok") || t.contains("resolvid") || t.contains("conectad")
            || t.contains("pago") || t.contains("receita") || t.contains("online") || t.contains("aplicad")) return GREEN3;
        if (t.contains("feita")) return GREEN3;
        if (t.contains("andamento")) return CYAN;
        if (t.contains("falhou")) return RED;
        if (t.contains("cancelad")) return TEXT3;
        if (t.contains("abatid")) return RED;
        if (t.contains("vendid") || t.contains("bateria") || t.contains("pendente")
            || t.contains("aviso") || t.contains("agendad") || t.contains("manuten")) return AMBER;
        if (t.contains("fora") || t.contains("sem sinal") || t.contains("inativ") || t.contains("despesa")
            || t.contains("crít") || t.contains("crit") || t.contains("morto") || t.contains("offline") || t.contains("atrasad")) return RED;
        if (t.contains("dispon") || t.contains("livre") || t.contains("estoque")) return CYAN;
        return TEXT2;
    }

    /** Linhas alternadas (efeito "zebra") e texto com respiro. */
    public static class RendererLinha extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, false, row, col);
            l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            if (!sel) {
                l.setBackground(row % 2 == 0 ? BG3 : LINHA_ALT);
                l.setForeground(TEXT);
            }
            return l;
        }
    }

    /** Cabeçalho da tabela: escuro, texto verde e linha brilhante embaixo. */
    public static class RendererCabecalho extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, row, col);
            l.setText(v == null ? "" : v.toString().toUpperCase());
            l.setFont(new Font("Segoe UI", Font.BOLD, 11));
            l.setForeground(GREENL);
            l.setHorizontalAlignment(SwingConstants.LEFT);
            l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 2, 0, new Color(46, 160, 46, 160)),
                BorderFactory.createEmptyBorder(0, 10, 0, 10)));
            l.setBackground(new Color(16, 30, 18));
            l.setOpaque(true);
            return l;
        }
    }

    public static Color misturar(Color a, Color b, double f) {
        f = Math.max(0, Math.min(1, f));
        return new Color(
            (int) (a.getRed() + (b.getRed() - a.getRed()) * f),
            (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * f),
            (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * f));
    }
}
