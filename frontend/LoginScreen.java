package frontend;

import backend.*;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import javax.swing.*;

public class LoginScreen extends JPanel {

    private JTextField     campoUsuario;
    private JPasswordField campoSenha;
    private JLabel         lblErro;
    private final MainFrame mainFrame;
    private final Backend   backend;

    // Imagem de fundo carregada uma única vez
    private BufferedImage imgFundo;

    // Timeout de sessão: 30 minutos
    private static final long TIMEOUT_MS = 30 * 60 * 1000L;
    static long ultimaAtividade = System.currentTimeMillis();

    public static void registrarAtividade() { ultimaAtividade = System.currentTimeMillis(); }
    public static boolean sessaoExpirou()   { return System.currentTimeMillis() - ultimaAtividade > TIMEOUT_MS; }

    // ── helper de ícone ──────────────────────────────────────────────────────
    private static FlatSVGIcon ico(String name, int size) {
        try {
            return new FlatSVGIcon("icons/" + name + ".svg", size, size);
        } catch (Exception e) {
            return null;
        }
    }

    public LoginScreen(MainFrame frame, Backend backend) {
        this.mainFrame = frame;
        this.backend   = backend;

        // Carrega imagem de fundo uma única vez
        try {
            File f = new File("resources/imagens/fundologin.jpeg");
            if (f.exists()) imgFundo = ImageIO.read(f);
        } catch (Exception ignored) {}

        setLayout(new GridBagLayout());
        setOpaque(false);
        add(criarBox());
    }

    // ── Fundo animado (vaga-lumes, radar e chão quadriculado em perspectiva) ─
    private double tempoFundo = 0;
    private final double[][] particulas = criarParticulas();

    private static double[][] criarParticulas() {
        java.util.Random r = new java.util.Random(3);
        double[][] p = new double[70][4];
        for (double[] q : p) { q[0] = r.nextDouble(); q[1] = r.nextDouble(); q[2] = 0.01 + r.nextDouble() * 0.03; q[3] = r.nextDouble() * 6.28; }
        return p;
    }

    {
        Timer anim = new Timer(33, e -> {
            if (!isShowing()) return;
            tempoFundo += 0.033;
            repaint();
        });
        anim.start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();

        // Céu escuro com brilho verde no centro
        g2.setPaint(new GradientPaint(0, 0, new Color(4, 12, 8), 0, h, new Color(8, 26, 14)));
        g2.fillRect(0, 0, w, h);
        g2.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(w / 2.0, h * 0.45), Math.max(w, h) * 0.6f,
            new float[]{0f, 1f}, new Color[]{new Color(30, 120, 60, 90), new Color(30, 120, 60, 0)}));
        g2.fillRect(0, 0, w, h);

        // Chão quadriculado em perspectiva, andando na direção de quem olha
        int horizonte = (int) (h * 0.62);
        double fuga = w / 2.0;
        g2.setClip(0, horizonte, w, h - horizonte);
        g2.setPaint(new GradientPaint(0, horizonte, new Color(10, 40, 20, 0), 0, h, new Color(10, 60, 26, 160)));
        g2.fillRect(0, horizonte, w, h - horizonte);
        g2.setStroke(new BasicStroke(1f));
        for (int i = -24; i <= 24; i++) {
            double xb = fuga + i * w / 10.0;
            g2.setColor(new Color(60, 220, 110, 50));
            g2.draw(new java.awt.geom.Line2D.Double(fuga + i * 6, horizonte, xb, h));
        }
        double desl = (tempoFundo * 0.35) % 1.0;
        for (int i = 0; i < 14; i++) {
            double t = (i + desl) / 14.0;
            double y = horizonte + Math.pow(t, 2.2) * (h - horizonte);
            g2.setColor(new Color(60, 220, 110, (int) (20 + 70 * t)));
            g2.draw(new java.awt.geom.Line2D.Double(0, y, w, y));
        }
        g2.setClip(null);
        g2.setPaint(new GradientPaint(0, horizonte - 2, new Color(90, 255, 150, 120), 0, horizonte + 6, new Color(90, 255, 150, 0)));
        g2.fillRect(0, horizonte - 2, w, 8);

        // Logo bem apagado ao fundo
        if (imgFundo != null) {
            int sz = Math.min(w, h) * 3 / 4;
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.06f));
            g2.drawImage(imgFundo, (w - sz) / 2, (h - sz) / 2, sz, sz, null);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
        }

        // Ondas de radar saindo de trás do cartão
        double cx = w / 2.0, cy = h / 2.0;
        g2.setStroke(new BasicStroke(1.6f));
        for (int k = 0; k < 3; k++) {
            double f = ((tempoFundo * 0.22) + k / 3.0) % 1.0;
            double r = 180 + f * Math.max(w, h) * 0.55;
            g2.setColor(new Color(0, 220, 200, (int) (90 * (1 - f))));
            g2.draw(new java.awt.geom.Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        }
        // Feixe do radar girando
        double ang = -(tempoFundo * 40) % 360;
        double rr = Math.max(w, h) * 0.7;
        g2.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(cx, cy), (float) rr,
            new float[]{0f, 1f}, new Color[]{new Color(0, 220, 200, 45), new Color(0, 220, 200, 0)}));
        g2.fill(new java.awt.geom.Arc2D.Double(cx - rr, cy - rr, rr * 2, rr * 2, ang, 28, java.awt.geom.Arc2D.PIE));

        // Vaga-lumes subindo devagar
        for (double[] q : particulas) {
            double y = (q[1] - tempoFundo * q[2]) % 1.0;
            if (y < 0) y += 1;
            double x = q[0] + Math.sin(tempoFundo * 0.8 + q[3]) * 0.01;
            double brilho = 0.5 + 0.5 * Math.sin(tempoFundo * 2.5 + q[3] * 3);
            double px = x * w, py = y * h;
            g2.setColor(new Color(180, 255, 140, (int) (50 * brilho)));
            g2.fill(new java.awt.geom.Ellipse2D.Double(px - 6, py - 6, 12, 12));
            g2.setColor(new Color(220, 255, 180, (int) (200 * brilho)));
            g2.fill(new java.awt.geom.Ellipse2D.Double(px - 1.5, py - 1.5, 3, 3));
        }
        g2.dispose();
    }

    private JPanel criarBox() {
        JPanel box = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(24, 40, 26, 185));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
                g2.setColor(Tema.BORDER);
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 20, 20);
            }
        };
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setPreferredSize(new Dimension(400, 520));
        box.setMaximumSize(new Dimension(400, 520));
        box.setBorder(BorderFactory.createEmptyBorder(36, 40, 36, 40));

        // ── Logo e título ─────────────────────────────────────────────────────
        JPanel logoP = new JPanel();
        logoP.setOpaque(false);
        logoP.setLayout(new BoxLayout(logoP, BoxLayout.Y_AXIS));

        JLabel logo = carregarLogo();
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoP.add(logo);
        logoP.add(Box.createVerticalStrut(12));

        JLabel titulo = Tema.criarLabel("SIRATECH", new Font("Segoe UI", Font.BOLD, 24), Tema.CYAN);
        titulo.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoP.add(titulo);

        JLabel sub = Tema.criarLabel("SISTEMA INTEGRADO DE RASTREAMENTO AGRO", Tema.F_SMALL, Tema.TEXT3);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoP.add(sub);

        box.add(logoP);
        box.add(Box.createVerticalStrut(20));

        // Separador
        JSeparator sep = Tema.criarSeparador();
        box.add(sep);
        box.add(Box.createVerticalStrut(18));

        // ── Formulário com GridBagLayout ──────────────────────────────────────
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setOpaque(false);
        formPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill    = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx   = 0;
        gbc.insets  = new Insets(0, 0, 0, 0);

        // Label usuário
        JPanel lUsuarioRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        lUsuarioRow.setOpaque(false);
        JLabel icoUser = new JLabel(ico("users", 12));
        lUsuarioRow.add(icoUser);
        lUsuarioRow.add(Tema.criarLabel("USUÁRIO", Tema.F_SMALL, Tema.TEXT3));
        gbc.gridy = 0; gbc.insets = new Insets(0, 0, 4, 0);
        formPanel.add(lUsuarioRow, gbc);

        // Campo usuário
        campoUsuario = Tema.criarCampo("");
        campoUsuario.setPreferredSize(new Dimension(300, 38));
        gbc.gridy = 1; gbc.insets = new Insets(0, 0, 12, 0);
        formPanel.add(campoUsuario, gbc);

        // Label senha
        JPanel lSenhaRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        lSenhaRow.setOpaque(false);
        JLabel icoLock = new JLabel(ico("lock", 12));
        lSenhaRow.add(icoLock);
        lSenhaRow.add(Tema.criarLabel("SENHA", Tema.F_SMALL, Tema.TEXT3));
        gbc.gridy = 2; gbc.insets = new Insets(0, 0, 4, 0);
        formPanel.add(lSenhaRow, gbc);

        // Campo senha + botão olho
        JPanel senhaRow = new JPanel(new BorderLayout(0, 0));
        senhaRow.setOpaque(false);
        senhaRow.setPreferredSize(new Dimension(300, 38));
        campoSenha = Tema.criarSenha();
        senhaRow.add(campoSenha, BorderLayout.CENTER);

        // Botão olho — sem emoji, com ícone SVG de busca como toggle visual
        JButton olho = new JButton();
        olho.setIcon(ico("search", 13));
        olho.setFont(Tema.F_SMALL);
        olho.setBackground(Tema.BG3);
        olho.setForeground(Tema.TEXT3);
        olho.setBorder(BorderFactory.createLineBorder(Tema.BORDER, 1));
        Tema.semFoco(olho);
        olho.setPreferredSize(new Dimension(38, 38));
        olho.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        olho.setToolTipText("Mostrar / ocultar senha");
        final boolean[] visivel = {false};
        olho.addActionListener(e -> {
            visivel[0] = !visivel[0];
            campoSenha.setEchoChar(visivel[0] ? (char) 0 : '●');
            olho.setBackground(visivel[0] ? new Color(26, 61, 28) : Tema.BG3);
            olho.setForeground(visivel[0] ? Tema.GREEN3 : Tema.TEXT3);
        });
        senhaRow.add(olho, BorderLayout.EAST);
        gbc.gridy = 3; gbc.insets = new Insets(0, 0, 8, 0);
        formPanel.add(senhaRow, gbc);

        // Label erro — sem ícone hardcoded, texto limpo
        lblErro = Tema.criarLabel("", Tema.F_SMALL, Tema.RED);
        gbc.gridy = 4; gbc.insets = new Insets(0, 0, 10, 0);
        formPanel.add(lblErro, gbc);

        // ── Botão entrar com ícone lock ───────────────────────────────────────
        JButton btnLogin = Tema.criarBotaoPrimario("ENTRAR NO SISTEMA");
        btnLogin.setIcon(ico("lock", 14));
        btnLogin.setIconTextGap(8);
        btnLogin.setPreferredSize(new Dimension(300, 42));
        btnLogin.addActionListener(e -> realizarLogin());
        gbc.gridy = 5; gbc.insets = new Insets(0, 0, 10, 0);
        formPanel.add(btnLogin, gbc);

        // Novas contas só são criadas por um administrador, em Config → Usuários.
        JLabel lblConta = Tema.criarLabel("Sem acesso? Peça ao administrador.   ·   Ajuda: aperte F1", Tema.F_SMALL, Tema.TEXT3);
        lblConta.setToolTipText("Clique para abrir o guia do sistema");
        lblConta.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblConta.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { GuiaSistema.abrir(lblConta); }
        });
        lblConta.setHorizontalAlignment(SwingConstants.CENTER);
        gbc.gridy = 6; gbc.insets = new Insets(0, 0, 0, 0);
        formPanel.add(lblConta, gbc);

        // Situação da conexão com o servidor (o programa conecta enquanto você digita)
        JLabel lblServidor = Tema.criarLabel("", Tema.F_SMALL, Tema.TEXT3);
        lblServidor.setHorizontalAlignment(SwingConstants.CENTER);
        gbc.gridy = 7; gbc.insets = new Insets(10, 0, 0, 0);
        formPanel.add(lblServidor, gbc);
        Timer conexao = new Timer(250, null);
        conexao.addActionListener(e -> {
            if (HibernateUtil.pronto()) {
                lblServidor.setForeground(Tema.GREEN3);
                lblServidor.setText("●  Servidor conectado");
                conexao.stop();
            } else if (HibernateUtil.falhou()) {
                lblServidor.setForeground(Tema.RED);
                lblServidor.setText("●  Sem conexão com o servidor — verifique a internet");
            } else {
                boolean pisca = (System.currentTimeMillis() / 400) % 2 == 0;
                lblServidor.setForeground(pisca ? Tema.AMBER : Tema.TEXT3);
                lblServidor.setText("●  Conectando ao servidor...");
            }
        });
        conexao.setInitialDelay(0);
        conexao.start();

        box.add(formPanel);

        // Enter no campo de senha também faz login — lógica original preservada
        campoSenha.addActionListener(e -> realizarLogin());
        campoUsuario.addActionListener(e -> campoSenha.requestFocus());
        return box;
    }

    // ── lógica original — não alterada ────────────────────────────────────────

    private void realizarLogin() {
        String u = campoUsuario.getText().trim();
        String s = new String(campoSenha.getPassword()).trim();
        if (u.isEmpty() || s.isEmpty()) {
            lblErro.setForeground(Tema.AMBER);
            lblErro.setText("Preencha usuário e senha!");
            return;
        }

        if (entrando) return;
        entrando = true;
        lblErro.setForeground(Tema.TEXT3);
        lblErro.setText("Verificando...");
        // Confere a senha por trás, sem travar a janela
        Fundo.carregar(() -> backend.authService.tentarLogin(u, s), result -> {
            entrando = false;
            mostrarResultadoLogin(u, result);
        });
    }

    private boolean entrando = false;

    private void mostrarResultadoLogin(String u, String result) {
        if ("OK".equals(result)) {
            lblErro.setText("");
            lblErro.setForeground(Tema.RED);
            ultimaAtividade = System.currentTimeMillis();

            LogAtividades.registrar(u, "Login no sistema");
            campoUsuario.setText("");
            campoSenha.setText("");
            // Senha fraca (ex.: 12345): só entra depois de criar uma senha nova.
            if (backend.authService.precisaTrocarSenha() && !TrocaSenhaDialog.pedir(this, backend)) {
                LogAtividades.registrar(u, "Saiu sem trocar a senha fraca");
                backend.authService.logout();
                lblErro.setForeground(Tema.AMBER);
                lblErro.setText("Para entrar, crie uma senha nova (a atual é fácil demais).");
                return;
            }
            mainFrame.irParaSelecaoFazenda();
        } else if (result.startsWith("BLOQUEADO:")) {
            long seg = Long.parseLong(result.split(":")[1]);
            lblErro.setForeground(Tema.RED);
            lblErro.setText("Conta bloqueada por " + (seg / 60) + "min " + (seg % 60) + "s");
        } else if (result.startsWith("FALHA:")) {
            int rest = Integer.parseInt(result.split(":")[1]);
            lblErro.setForeground(Tema.RED);
            lblErro.setText("Senha incorreta. " + rest + " tentativa(s) restante(s)");
            campoSenha.setText("");
        }
    }

    private JLabel carregarLogo() {
        try {
            File f = new File("resources/imagens/fundologin.jpeg");
            if (!f.exists()) f = new File("logo.png");
            if (f.exists()) {
                BufferedImage img = ImageIO.read(f);
                return new JLabel(new ImageIcon(img.getScaledInstance(110, 110, Image.SCALE_SMOOTH)));
            }
        } catch (Exception ignored) {}

        // Logo vetorial fallback — lógica original preservada
        JLabel l = new JLabel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0, 180, 170, 80));
                g2.setStroke(new BasicStroke(3));
                g2.drawOval(2, 2, 106, 106);
                g2.setColor(new Color(15, 40, 20));
                g2.fillOval(6, 6, 98, 98);
                g2.setColor(Tema.CYAN);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 32));
                FontMetrics fm = g2.getFontMetrics();
                String s = "ST";
                g2.drawString(s, (110 - fm.stringWidth(s)) / 2, 64);
                g2.setColor(Tema.GREEN3);
                g2.setStroke(new BasicStroke(2));
                g2.drawOval(6, 6, 98, 98);
            }
        };
        l.setPreferredSize(new Dimension(110, 110));
        l.setMinimumSize(new Dimension(110, 110));
        return l;
    }
}
