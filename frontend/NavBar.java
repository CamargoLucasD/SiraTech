package frontend;

import backend.*;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

public class NavBar extends JPanel {

    private static final String[] ABAS = {
        "DASHBOARD","ANIMAIS","BRINCOS","FAZENDAS",
        "ALERTAS","RELATÓRIOS","SAÚDE","FINANCEIRO","JOGO","CONFIG"
    };

    // Ícones correspondentes a cada aba (mesma ordem de ABAS)
    private static final String[] ABAS_ICONS = {
        "layout","tag","radio","database",
        "alert-triangle","bar-chart-2","heart","dollar-sign","zap","settings"
    };

    private final MainFrame mainFrame;
    private final List<JButton> abas = new ArrayList<>();

    private void ajustarLargura(JPanel esq, JPanel dir) {
        if (getWidth() <= 0) return;
        for (int i = 0; i < abas.size(); i++) abas.get(i).setIcon(ico(ABAS_ICONS[i], 13));
        boolean cabe = esq.getPreferredSize().width + dir.getPreferredSize().width <= getWidth();
        if (!cabe) for (JButton b : abas) b.setIcon(null);
        revalidate();
    }
    private final Backend   backend;
    private       JLabel    lblAlerta;

    // ── Ícone SVG helper ──────────────────────────────────────────────────────
    private static FlatSVGIcon ico(String name, int size) {
        try {
            return new FlatSVGIcon("icons/" + name + ".svg", size, size);
        } catch (Exception e) {
            return null;
        }
    }

    public NavBar(MainFrame frame, Backend backend, int abaAtiva) {
        this.mainFrame = frame;
        this.backend   = backend;

        setBackground(Tema.BG2);
        setOpaque(false);   // fundo pintado em paintComponent (HUD do jogo)
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(0, 52));

        // ── Esquerda: brand + abas ────────────────────────────────────────────
        JPanel esq = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 9));
        esq.setOpaque(false);

        // Brand com ícone
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        brand.setOpaque(false);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 12));
        JComponent icoB = new LogoSiratech();   // o mesmo logo do jogo (simulador)
        JLabel lblB = Tema.criarLabel("SIRATECH", new Font("Segoe UI", Font.BOLD, 15), Tema.GREENL);
        brand.add(icoB);
        brand.add(lblB);
        esq.add(brand);

        // Separador visual entre brand e abas
        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setForeground(Tema.BORDER);
        sep.setPreferredSize(new Dimension(1, 28));
        esq.add(sep);

        // Botões de navegação com ícones
        for (int i = 0; i < ABAS.length; i++) {
            final int idx = i;
            JButton btn = new Tema.Botao(ABAS[i]);
            btn.setIcon(ico(ABAS_ICONS[i], 13));
            btn.setIconTextGap(4);
            btn.setFont(Tema.F_SMALL);
            Tema.semFoco(btn);
            btn.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.setHorizontalTextPosition(SwingConstants.RIGHT);

            if (i == abaAtiva) {
                btn.setBackground(Tema.GREEN);
                btn.setForeground(Color.WHITE);
            } else {
                btn.setBackground(Tema.BG2);
                btn.setForeground(Tema.TEXT2);
                btn.addMouseListener(new MouseAdapter() {
                    public void mouseEntered(MouseEvent e) {
                        btn.setBackground(new Color(20, 38, 22));
                        btn.setForeground(Tema.GREENL);
                    }
                    public void mouseExited(MouseEvent e) {
                        btn.setBackground(Tema.BG2);
                        btn.setForeground(Tema.TEXT2);
                    }
                });
            }
            btn.addActionListener(e -> mainFrame.navegarPara(idx));
            esq.add(btn);
            abas.add(btn);
        }

        // Campo de busca global
        JTextField campoBusca = new JTextField(6);
        campoBusca.setBackground(new Color(18, 32, 20));
        campoBusca.setForeground(Tema.TEXT3);
        campoBusca.setCaretColor(Tema.GREENL);
        campoBusca.setFont(Tema.F_SMALL);
        campoBusca.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.BORDER, 1),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        campoBusca.setText("Buscar...");
        campoBusca.setToolTipText("Busca global: animais, brincos, fazendas");
        campoBusca.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                if ("Buscar...".equals(campoBusca.getText())) campoBusca.setText("");
                campoBusca.setForeground(Tema.TEXT);
            }
            public void focusLost(FocusEvent e) {
                if (campoBusca.getText().isEmpty()) {
                    campoBusca.setText("Buscar...");
                    campoBusca.setForeground(Tema.TEXT3);
                }
            }
        });
        campoBusca.addActionListener(e -> buscarGlobal(campoBusca.getText().trim()));
        esq.add(campoBusca);

        add(esq, BorderLayout.WEST);

        // ── Direita: alertas + fazenda + usuário + trocar ─────────────────────
        JPanel dir = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 12));
        dir.setOpaque(false);

        // Botão do guia (manual): também abre com F1
        JButton btnGuia = new Tema.Botao("GUIA");
        btnGuia.setIcon(ico("info", 13));
        btnGuia.setIconTextGap(5);
        btnGuia.setFont(Tema.F_SMALL);
        Tema.semFoco(btnGuia);
        btnGuia.setBackground(new Color(20, 44, 52));
        btnGuia.setForeground(Tema.CYAN);
        btnGuia.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(30, 80, 86), 1),
                BorderFactory.createEmptyBorder(4, 9, 4, 9)));
        btnGuia.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnGuia.setToolTipText("Guia: como fazer cada coisa no sistema e no jogo (F1)");
        btnGuia.addActionListener(e -> GuiaSistema.abrir(this));
        dir.add(btnGuia);

        // Sino de alertas com ícone SVG
        lblAlerta = new JLabel();
        lblAlerta.setIcon(ico("bell", 14));
        lblAlerta.setText(" 0");
        lblAlerta.setFont(Tema.F_SMALL);
        lblAlerta.setForeground(Tema.TEXT3);
        lblAlerta.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblAlerta.setToolTipText("Ver alertas ativos");
        lblAlerta.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) { mainFrame.navegarPara(4); }
        });
        dir.add(lblAlerta);

        // Separador
        JSeparator sep2 = new JSeparator(SwingConstants.VERTICAL);
        sep2.setForeground(Tema.BORDER);
        sep2.setPreferredSize(new Dimension(1, 24));
        dir.add(sep2);

        // Botão fazenda ativa
        Fazenda fa = backend.authService.getFazendaAtiva();
        String nomeFaz = fa != null ? fa.getNome() : "Fazenda";
        btnFaz = new Tema.Botao(nomeFaz);
        btnFaz.setIcon(ico("map-pin", 13));
        btnFaz.setIconTextGap(5);
        btnFaz.setFont(Tema.F_SMALL);
        Tema.semFoco(btnFaz);
        btnFaz.setBackground(new Color(20, 50, 24));
        btnFaz.setForeground(Tema.GREEN3);
        btnFaz.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(34, 68, 38), 1),
                BorderFactory.createEmptyBorder(4, 9, 4, 9)));
        btnFaz.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnFaz.setToolTipText("Clique para trocar de fazenda");
        btnFaz.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { btnFaz.setBackground(new Color(26, 62, 30)); }
            public void mouseExited(MouseEvent e)  { btnFaz.setBackground(new Color(20, 50, 24)); }
        });
        btnFaz.addActionListener(e -> selecionarFazenda(btnFaz));
        dir.add(btnFaz);

        // Nome do usuário com ícone
        String nomeUser = backend.authService.getUsuarioAtual() != null
                ? backend.authService.getUsuarioAtual().getNomeCompleto() : "";
        JPanel usuarioPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        usuarioPanel.setOpaque(false);
        usuarioPanel.add(new JLabel(ico("user", 13)));
        JLabel lblUsuario = Tema.criarLabel(nomeUser, Tema.F_SMALL, Tema.GREEN3);
        usuarioPanel.add(lblUsuario);
        dir.add(usuarioPanel);

        // Badge ADM
        if (backend.authService.isAdmin()) {
            JLabel badge = Tema.criarLabel("ADM", new Font("Segoe UI", Font.BOLD, 9), Tema.CYAN);
            badge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Tema.CYAN, 1),
                    BorderFactory.createEmptyBorder(1, 4, 1, 4)));
            dir.add(badge);
        }

        // Botão trocar usuário / logout
        JButton btnTrocar = new Tema.Botao("TROCAR");
        btnTrocar.setIcon(ico("log-out", 13));
        btnTrocar.setIconTextGap(5);
        btnTrocar.setFont(Tema.F_SMALL);
        Tema.semFoco(btnTrocar);
        btnTrocar.setBackground(new Color(30, 50, 32));
        btnTrocar.setForeground(Tema.TEXT2);
        btnTrocar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.BORDER, 1),
                BorderFactory.createEmptyBorder(4, 9, 4, 9)));
        btnTrocar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnTrocar.setToolTipText("Trocar usuário / Logout");
        btnTrocar.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                btnTrocar.setBackground(new Color(50, 20, 20));
                btnTrocar.setForeground(Tema.RED);
            }
            public void mouseExited(MouseEvent e) {
                btnTrocar.setBackground(new Color(30, 50, 32));
                btnTrocar.setForeground(Tema.TEXT2);
            }
        });
        btnTrocar.addActionListener(e -> {
            int opt = JOptionPane.showConfirmDialog(this,
                    "Deseja sair e trocar de usuário?", "Trocar Usuário",
                    JOptionPane.YES_NO_OPTION);
            if (opt == JOptionPane.YES_OPTION) {
                LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Logout");
                backend.authService.logout();
                mainFrame.irParaLogin();
            }
        });
        dir.add(btnTrocar);

        add(dir, BorderLayout.EAST);

        // Janela estreita: as abas perdem o ícone para caber tudo (fazenda e usuário à direita)
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { ajustarLargura(esq, dir); }
        });

        new javax.swing.Timer(5000, e -> atualizarAlertas()).start();
        // Atualiza o sino assim que esta tela aparece
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                atualizarAlertas();
                // Nome da fazenda sempre o da fazenda escolhida agora
                Fazenda atual = backend.authService.getFazendaAtiva();
                btnFaz.setText(atual != null ? atual.getNome() : "Fazenda");
            }
        });
    }

    // ── Fundo da barra no estilo HUD do jogo ─────────────────────────────────
    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        int w = getWidth(), h = getHeight();
        g.setPaint(new GradientPaint(0, 0, new Color(18, 38, 22), 0, h, new Color(8, 18, 11)));
        g.fillRect(0, 0, w, h);
        // brilho suave atrás do logo
        g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(60, h / 2.0), 180f,
                new float[]{0f, 1f}, new Color[]{new Color(72, 220, 110, 40), new Color(72, 220, 110, 0)}));
        g.fillRect(0, 0, 260, h);
        // linha neon embaixo
        g.setPaint(new LinearGradientPaint(0, 0, w, 0, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(72, 220, 110, 40), new Color(120, 255, 170, 200), new Color(72, 220, 110, 40)}));
        g.fillRect(0, h - 1, w, 1);
        g.setPaint(new GradientPaint(0, h - 6, new Color(90, 255, 150, 0), 0, h, new Color(90, 255, 150, 26)));
        g.fillRect(0, h - 6, w, 5);
        g.dispose();
    }

    /** Cabeça de boi: o mesmo logo da barra do simulador. */
    private static class LogoSiratech extends JComponent {
        LogoSiratech() { setPreferredSize(new Dimension(28, 28)); }
        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.scale(28 / 34.0, 28 / 34.0);
            g.setPaint(new GradientPaint(0, 0, new Color(90, 220, 130), 0, 34, new Color(30, 120, 70)));
            g.fillRoundRect(1, 1, 32, 32, 10, 10);
            g.setColor(new Color(10, 30, 18));
            g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawArc(5, 6, 10, 10, 90, 120);
            g.drawArc(19, 6, 10, 10, -30, 120);
            g.fillRoundRect(11, 10, 12, 15, 8, 8);
            g.setColor(new Color(90, 220, 130));
            g.fillOval(13, 20, 3, 3);
            g.fillOval(18, 20, 3, 3);
            g.dispose();
        }
    }

    // ── Selecionar fazenda ────────────────────────────────────────────────────
    private void selecionarFazenda(JButton btnFaz) {
        mainFrame.irParaSelecaoFazenda();
    }

    // ── Busca global ──────────────────────────────────────────────────────────
    private void buscarGlobal(String termo) {
        if (termo.isEmpty() || "Buscar...".equals(termo)) return;
        String t = termo.toLowerCase();
        StringBuilder sb = new StringBuilder("=== BUSCA: \"").append(termo).append("\" ===\n\n");

        sb.append("--- ANIMAIS ---\n");
        Fazenda fa = backend.authService.getFazendaAtiva();
        List<Animal> animais = fa != null
                ? backend.animalService.buscarPorTermo(termo, fa.getId())
                : backend.animalService.listarTodos();
        if (animais.isEmpty()) sb.append("  Nenhum resultado\n");
        for (Animal a : animais)
            sb.append(String.format("  %-12s %-8s %-10s %s\n",
                    a.getNome(), a.getNumeroBrinco(), a.getRaca(), a.getStatus()));

        sb.append("\n--- BRINCOS ---\n");
        boolean achouColar = false;
        for (Colar c : backend.colarService.listarTodos()) {
            if (c.getId().toLowerCase().contains(t)) {
                sb.append(String.format("  %-6s Bat:%3d%% %s\n",
                        c.getId(), c.getBateria(), c.isDisponivel() ? "Disponível" : "Em uso"));
                achouColar = true;
            }
        }
        if (!achouColar) sb.append("  Nenhum resultado\n");

        sb.append("\n--- FAZENDAS ---\n");
        boolean achouFaz = false;
        for (Fazenda f : backend.fazendaService.listarTodas()) {
            if (f.getNome().toLowerCase().contains(t)
                    || (f.getMunicipio() != null && f.getMunicipio().toLowerCase().contains(t))) {
                sb.append(String.format("  %-20s %s/%s\n", f.getNome(), f.getMunicipio(), f.getEstado()));
                achouFaz = true;
            }
        }
        if (!achouFaz) sb.append("  Nenhum resultado\n");

        JTextArea area = new JTextArea(sb.toString());
        area.setBackground(Tema.BG3);
        area.setForeground(Tema.TEXT);
        area.setFont(new Font("Courier New", Font.PLAIN, 11));
        area.setEditable(false);
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(540, 380));
        scroll.setBorder(BorderFactory.createLineBorder(Tema.BORDER, 1));
        JOptionPane.showMessageDialog(this, scroll, "Resultado da Busca", JOptionPane.PLAIN_MESSAGE);
    }

    // ── Atualizar contador de alertas ─────────────────────────────────────────
    private boolean buscandoAlertas = false;
    private JButton btnFaz;

    private void atualizarAlertas() {
        // Só a barra da tela visível busca, e sempre fora da tela (sem travar a janela).
        if (!isShowing() || buscandoAlertas) return;
        buscandoAlertas = true;
        Fundo.carregar(backend::totalAlertas, total -> {
            buscandoAlertas = false;
            mostrarAlertas(total);
        });
    }

    private void mostrarAlertas(int total) {
        lblAlerta.setText(" " + total);
        lblAlerta.setForeground(total > 0 ? Tema.AMBER : Tema.TEXT3);
        lblAlerta.setIcon(total > 0 ? ico("bell", 14) : ico("bell", 14));
    }
}
