package frontend;

import backend.*;
import java.awt.*;
import javax.swing.*;

/**
 * Janela que aparece logo depois do login quando a senha é fraca demais (ex.: 12345).
 * A pessoa só entra no sistema depois de criar uma senha nova; "SAIR" volta para o login.
 */
public class TrocaSenhaDialog extends JDialog {

    final JPasswordField campoNova = Tema.criarSenha();
    final JPasswordField campoRepetir = Tema.criarSenha();
    final JLabel lblErro = Tema.criarLabel(" ", Tema.F_BODY, Tema.RED);
    final JButton btnSalvar = Tema.criarBotaoPrimario("SALVAR NOVA SENHA");
    final JButton btnSair = Tema.criarBotaoSecundario("SAIR");
    private final Backend backend;
    private boolean trocou = false;
    private boolean salvando = false;

    /** Mostra a janela e espera. Devolve true se a senha foi trocada. */
    public static boolean pedir(Component pai, Backend backend) {
        TrocaSenhaDialog d = new TrocaSenhaDialog(SwingUtilities.getWindowAncestor(pai), backend);
        d.setVisible(true);
        return d.trocou;
    }

    TrocaSenhaDialog(Window dono, Backend backend) {
        super(dono, "Crie uma senha nova", ModalityType.APPLICATION_MODAL);
        this.backend = backend;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { if (!salvando) dispose(); }
        });

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(Tema.CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.AMBER, 1),
                BorderFactory.createEmptyBorder(20, 24, 18, 24)));

        Usuario u = backend.authService.getUsuarioAtual();
        String nome = u != null && u.getNomeCompleto() != null && !u.getNomeCompleto().isBlank()
                ? u.getNomeCompleto() : (u != null ? u.getLogin() : "");
        adicionar(p, Tema.criarLabel("PROTEJA SUA CONTA", Tema.F_TITLE, Tema.AMBER));
        p.add(Box.createVerticalStrut(8));
        JLabel texto = new JLabel("<html><div style='width:360px'>Olá, " + escapar(nome) + ". A sua senha é "
                + "fácil demais de adivinhar (por exemplo 12345). Para ninguém entrar no seu lugar, "
                + "crie uma senha nova agora.<br><br>"
                + "<b>Regras:</b> pelo menos 6 letras ou números, e não pode ser 123456, admin, senha "
                + "nem o seu próprio login.<br>Dica: misture letras e números, como <i>boi2026verde</i>.</div></html>");
        texto.setFont(Tema.F_BODY);
        texto.setForeground(Tema.TEXT2);
        adicionar(p, texto);
        p.add(Box.createVerticalStrut(14));

        adicionar(p, Tema.criarLabel("NOVA SENHA", Tema.F_SMALL, Tema.TEXT3));
        p.add(Box.createVerticalStrut(4));
        adicionar(p, campoNova);
        p.add(Box.createVerticalStrut(10));
        adicionar(p, Tema.criarLabel("REPITA A NOVA SENHA", Tema.F_SMALL, Tema.TEXT3));
        p.add(Box.createVerticalStrut(4));
        adicionar(p, campoRepetir);
        p.add(Box.createVerticalStrut(8));
        adicionar(p, lblErro);
        p.add(Box.createVerticalStrut(10));

        JPanel bots = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bots.setOpaque(false);
        bots.add(btnSair);
        bots.add(btnSalvar);
        adicionar(p, bots);

        campoNova.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        campoRepetir.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btnSalvar.addActionListener(e -> salvar());
        campoRepetir.addActionListener(e -> salvar());
        campoNova.addActionListener(e -> campoRepetir.requestFocusInWindow());
        btnSair.addActionListener(e -> { if (!salvando) dispose(); });
        getRootPane().setDefaultButton(btnSalvar);

        setContentPane(p);
        pack();
        setResizable(false);
        setLocationRelativeTo(dono);
    }

    private static void adicionar(JPanel p, JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(c);
    }

    private static String escapar(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    void salvar() {
        if (salvando) return;
        String nova = new String(campoNova.getPassword());
        String repetida = new String(campoRepetir.getPassword());
        salvando = true;
        btnSalvar.setEnabled(false);
        btnSair.setEnabled(false);
        lblErro.setForeground(Tema.TEXT3);
        lblErro.setText("Salvando...");
        Fundo.carregar(() -> backend.authService.definirSenhaNova(nova, repetida), erro -> {
            salvando = false;
            btnSalvar.setEnabled(true);
            btnSair.setEnabled(true);
            if (erro != null) {
                lblErro.setForeground(Tema.RED);
                lblErro.setText("<html><div style='width:360px'>" + escapar(erro) + "</div></html>");
                pack();
                campoNova.requestFocusInWindow();
                return;
            }
            trocou = true;
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Criou senha nova (a antiga era fraca)");
            JOptionPane.showMessageDialog(this, "Senha nova salva! Use ela da próxima vez que entrar.",
                    "Pronto", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        });
    }
}
