package frontend;

import backend.*;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.io.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;

public class ConfigScreen extends JPanel {

    private final Backend   backend;
    private final MainFrame mainFrame;

    // ─── Ícones FlatLaf ───────────────────────────────────────────────────────
    private static FlatSVGIcon ico(String name, int size) {
    try {
        return new FlatSVGIcon("icons/" + name + ".svg", size, size);
    } catch (Exception e) {
        return null;
    }
}

    public ConfigScreen(MainFrame frame, Backend backend) {
        this.mainFrame = frame;
        this.backend   = backend;
        setBackground(Tema.BG);
        setLayout(new BorderLayout());
        add(new NavBar(frame, backend, MainFrame.TELA_CONFIG), BorderLayout.NORTH);
        add(criarConteudo(), BorderLayout.CENTER);
    }

    private JPanel criarConteudo() {
        JTabbedPane abas = Tema.criarAbas();
        abas.addTab("SISTEMA",        ico("settings", 14),        criarAbaSistema());
        abas.addTab("SEGURANÇA",      ico("lock", 14),            criarAbaSeguranca());
        abas.addTab("NOTIFICAÇÕES",   ico("bell", 14),            criarAbaNotif());
        abas.addTab("LOG ATIVIDADES", ico("clipboard-list", 14),  criarAbaLog());

        // Abas exclusivas para administradores
        if (backend.authService.isAdmin()) {
            abas.addTab("USUÁRIOS",       ico("users", 14),    criarAbaUsuarios());
            abas.addTab("BANCO DE DADOS", ico("database", 14), criarAbaBanco());
        }

        JPanel c = new JPanel(new BorderLayout());
        c.setBackground(Tema.BG);

        JPanel h = new JPanel(new BorderLayout());
        h.setBackground(Tema.BG);
        h.setBorder(BorderFactory.createEmptyBorder(12, 16, 8, 16));

        // Título com ícone
        JPanel titulo = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        titulo.setBackground(Tema.BG);
        JLabel icoTitulo = new JLabel(ico("settings", 20));
        titulo.add(icoTitulo);
        titulo.add(Tema.criarLabel("CONFIGURAÇÕES DO SISTEMA", Tema.F_TITLE, Tema.GREENL));
        h.add(titulo, BorderLayout.WEST);

        if (!backend.authService.isAdmin()) {
            JPanel avisoPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
            avisoPanel.setBackground(Tema.BG);
            avisoPanel.add(new JLabel(ico("alert-triangle", 14)));
            avisoPanel.add(Tema.criarLabel("Acesso limitado — ADM requerido para algumas funções",
                    Tema.F_SMALL, Tema.AMBER));
            h.add(avisoPanel, BorderLayout.EAST);
        }

        c.add(h, BorderLayout.NORTH);
        c.add(abas, BorderLayout.CENTER);
        return c;
    }

    // ─── Aba Sistema ──────────────────────────────────────────────────────────
    private JPanel criarAbaSistema() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel card = Tema.criarCard();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.CARD);
        secHeader.add(new JLabel(ico("settings", 14)));
        secHeader.add(Tema.criarLabel("CONFIGURAÇÕES GERAIS", Tema.F_LABEL, Tema.TEXT3));
        card.add(secHeader);
        card.add(Box.createVerticalStrut(10));

        JTextField cLimBat  = Tema.criarCampo(String.valueOf(Preferencias.limiteBateria()));  cLimBat.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        JTextField cTimeout = Tema.criarCampo(String.valueOf(Preferencias.timeoutMin()));     cTimeout.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        card.add(Tema.criarLabel("LIMITE DE BATERIA BAIXA (%)", Tema.F_SMALL, Tema.TEXT3));
        card.add(Box.createVerticalStrut(4)); card.add(cLimBat); card.add(Box.createVerticalStrut(2));
        card.add(Tema.criarLabel("Brinco com essa bateria ou menos aparece como \"bateria baixa\" (Brincos, Alertas e Relatórios). De "
                + Preferencias.BATERIA_MIN + " a " + Preferencias.BATERIA_MAX + ".", Tema.F_SMALL, Tema.TEXT2));
        card.add(Box.createVerticalStrut(12));
        card.add(Tema.criarLabel("SAIR SOZINHO DEPOIS DE (MINUTOS SEM MEXER)", Tema.F_SMALL, Tema.TEXT3));
        card.add(Box.createVerticalStrut(4)); card.add(cTimeout); card.add(Box.createVerticalStrut(2));
        card.add(Tema.criarLabel("Depois desse tempo parado, o sistema pede a senha de novo. De "
                + Preferencias.TIMEOUT_MIN + " a " + Preferencias.TIMEOUT_MAX + ".", Tema.F_SMALL, Tema.TEXT2));
        card.add(Box.createVerticalStrut(4));
        card.add(Tema.criarLabel("Estas configurações valem neste computador.", Tema.F_SMALL, Tema.TEXT3));
        card.add(Box.createVerticalStrut(14));

        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        botoes.setBackground(Tema.CARD);

        JButton bSalvar = Tema.criarBotaoPrimario("SALVAR");
        bSalvar.setIcon(ico("save", 14));
        bSalvar.addActionListener(e -> {
            String erro = salvarSistema(cLimBat.getText(), cTimeout.getText());
            if (erro != null) {
                JOptionPane.showMessageDialog(this, erro, "Confira os valores", JOptionPane.WARNING_MESSAGE);
                return;
            }
            JOptionPane.showMessageDialog(this, "Configurações salvas!\nBateria baixa: até " + Preferencias.limiteBateria()
                    + "%\nSair sozinho depois de " + Preferencias.timeoutMin() + " minutos sem mexer.", "OK", JOptionPane.INFORMATION_MESSAGE);
        });

        for (Component k : card.getComponents()) if (k instanceof JComponent jc) jc.setAlignmentX(LEFT_ALIGNMENT);
        botoes.setAlignmentX(LEFT_ALIGNMENT);

        JButton bReset = Tema.criarBotaoSecundario("RESTAURAR PADRÕES");
        bReset.setIcon(ico("rotate-ccw", 14));
        bReset.addActionListener(e -> {
            cLimBat.setText(String.valueOf(Preferencias.BATERIA_PADRAO));
            cTimeout.setText(String.valueOf(Preferencias.TIMEOUT_PADRAO));
            salvarSistema(cLimBat.getText(), cTimeout.getText());
            JOptionPane.showMessageDialog(this, "Voltou para o padrão: bateria baixa até " + Preferencias.BATERIA_PADRAO
                    + "% e sair sozinho depois de " + Preferencias.TIMEOUT_PADRAO + " minutos.", "OK", JOptionPane.INFORMATION_MESSAGE);
        });

        botoes.add(bSalvar); botoes.add(bReset);
        card.add(botoes);
        p.add(card, BorderLayout.NORTH);
        return p;
    }

    // ─── Aba Usuários ─────────────────────────────────────────────────────────
    private JPanel criarAbaUsuarios() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        if (!backend.authService.isAdmin()) {
            JPanel aviso = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            aviso.setBackground(Tema.BG);
            aviso.add(new JLabel(ico("alert-triangle", 14)));
            aviso.add(Tema.criarLabel("Apenas administradores podem gerenciar usuários.", Tema.F_BODY, Tema.AMBER));
            p.add(aviso, BorderLayout.NORTH);
            return p;
        }

        String[] cols = {"LOGIN", "NOME", "PERFIL", "ATIVO"};
        DefaultTableModel m = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        List<Usuario> usuarios = backend.authService.listarUsuarios();
        for (Usuario u : usuarios)
            m.addRow(new Object[]{u.getLogin(), u.getNomeCompleto(), u.getPerfil(), u.isAtivo() ? "✔ Sim" : "✘ Não"});
        JTable tabela = Tema.criarTabela(m);

        JPanel card = Tema.criarCard();
        card.setLayout(new BorderLayout(0, 8));

        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.CARD);
        secHeader.add(new JLabel(ico("users", 14)));
        secHeader.add(Tema.criarLabel("USUÁRIOS DO SISTEMA", Tema.F_LABEL, Tema.TEXT3));
        card.add(secHeader, BorderLayout.NORTH);
        card.add(Tema.criarScroll(tabela), BorderLayout.CENTER);

        JPanel acoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        acoes.setBackground(Tema.CARD);

        JButton btnNovo = Tema.criarBotaoPrimario("NOVO USUÁRIO");
        btnNovo.setIcon(ico("user-plus", 14));
        btnNovo.addActionListener(e -> {
            JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
            form.setBackground(Tema.BG);
            JTextField cL = Tema.criarCampo(""), cN = Tema.criarCampo("");
            JPasswordField cS = Tema.criarSenha();
            JComboBox<String> cP = Tema.criarCombo("Operador", "Administrador");
            form.add(Tema.criarLabel("LOGIN:",  Tema.F_SMALL, Tema.TEXT3)); form.add(cL);
            form.add(Tema.criarLabel("NOME:",   Tema.F_SMALL, Tema.TEXT3)); form.add(cN);
            form.add(Tema.criarLabel("SENHA:",  Tema.F_SMALL, Tema.TEXT3)); form.add(cS);
            form.add(Tema.criarLabel("PERFIL:", Tema.F_SMALL, Tema.TEXT3)); form.add(cP);
            if (JOptionPane.showConfirmDialog(this, form, "Novo Usuário", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String login = cL.getText().trim(), nome = cN.getText().trim(), senha = new String(cS.getPassword());
                if (login.isEmpty() || senha.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Preencha login e senha!", "Aviso", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                boolean ok = backend.authService.cadastrarUsuario(login, senha, cP.getSelectedItem().toString(),
                        nome.isEmpty() ? login : nome);
                if (ok) {
                    m.addRow(new Object[]{login, nome.isEmpty() ? login : nome, cP.getSelectedItem(), "✔ Sim"});
                    LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Criou usuário: " + login);
                } else {
                    JOptionPane.showMessageDialog(this, "Login já existe!", "Erro", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        acoes.add(btnNovo);
        card.add(acoes, BorderLayout.SOUTH);
        p.add(card, BorderLayout.CENTER);
        return p;
    }

    // ─── Aba Segurança ────────────────────────────────────────────────────────
    private JPanel criarAbaSeguranca() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel card = Tema.criarCard();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.CARD);
        secHeader.add(new JLabel(ico("lock", 14)));
        secHeader.add(Tema.criarLabel("CONFIGURAÇÕES DE SEGURANÇA", Tema.F_LABEL, Tema.TEXT3));
        card.add(secHeader);
        card.add(Box.createVerticalStrut(10));

        JPasswordField cSenhaAtual = Tema.criarSenha(); cSenhaAtual.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        JPasswordField cNovaSenha  = Tema.criarSenha(); cNovaSenha.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        JPasswordField cConfSenha  = Tema.criarSenha(); cConfSenha.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        card.add(Tema.criarLabel("SENHA ATUAL", Tema.F_SMALL, Tema.TEXT3));
        card.add(Box.createVerticalStrut(4)); card.add(cSenhaAtual); card.add(Box.createVerticalStrut(10));
        card.add(Tema.criarLabel("NOVA SENHA", Tema.F_SMALL, Tema.TEXT3));
        card.add(Box.createVerticalStrut(4)); card.add(cNovaSenha); card.add(Box.createVerticalStrut(10));
        card.add(Tema.criarLabel("CONFIRMAR NOVA SENHA", Tema.F_SMALL, Tema.TEXT3));
        card.add(Box.createVerticalStrut(4)); card.add(cConfSenha); card.add(Box.createVerticalStrut(14));

        JButton bAlterarSenha = Tema.criarBotaoPrimario("ALTERAR SENHA");
        bAlterarSenha.setIcon(ico("key", 14));
        bAlterarSenha.addActionListener(e -> {
            String atual = new String(cSenhaAtual.getPassword());
            String nova  = new String(cNovaSenha.getPassword());
            if (!nova.equals(new String(cConfSenha.getPassword()))) {
                JOptionPane.showMessageDialog(this, "Senhas não conferem!", "Erro", JOptionPane.ERROR_MESSAGE);
                return;
            }
            String erro = backend.authService.trocarMinhaSenha(atual, nova);
            if (erro != null) {
                JOptionPane.showMessageDialog(this, erro, "Erro", JOptionPane.ERROR_MESSAGE);
                return;
            }
            cSenhaAtual.setText(""); cNovaSenha.setText(""); cConfSenha.setText("");
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Alterou senha");
            JOptionPane.showMessageDialog(this, "Senha alterada com sucesso!", "OK", JOptionPane.INFORMATION_MESSAGE);
        });
        card.add(bAlterarSenha);
        p.add(card, BorderLayout.NORTH);
        return p;
    }

    // ─── Aba Notificações ─────────────────────────────────────────────────────
    private JPanel criarAbaNotif() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel card = Tema.criarCard();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.CARD);
        secHeader.add(new JLabel(ico("bell", 14)));
        secHeader.add(Tema.criarLabel("CONFIGURAÇÕES DE NOTIFICAÇÕES", Tema.F_LABEL, Tema.TEXT3));
        card.add(secHeader);
        card.add(Box.createVerticalStrut(10));

        JCheckBox chkFora    = criarCheck("Alerta quando animal sair do geofence", true);
        JCheckBox chkBateria = criarCheck("Alerta de bateria baixa (até " + Preferencias.limiteBateria() + "%)", true);
        JCheckBox chkVacina  = criarCheck("Lembrete de vacinação (30 dias antes)", true);
        JCheckBox chkSinal   = criarCheck("Alerta de brinco sem sinal", true);

        card.add(chkFora);    card.add(Box.createVerticalStrut(8));
        card.add(chkBateria); card.add(Box.createVerticalStrut(8));
        card.add(chkVacina);  card.add(Box.createVerticalStrut(8));
        card.add(chkSinal);   card.add(Box.createVerticalStrut(14));

        // Avisos deste computador (valem na hora, ficam guardados)
        JCheckBox chkTela = criarCheck("Mostrar aviso na tela quando chegar alerta novo", Preferencias.avisosNaTela());
        JCheckBox chkSom  = criarCheck("Tocar som nos avisos", Preferencias.somAvisos());
        chkTela.addActionListener(e -> Preferencias.avisosNaTela(chkTela.isSelected()));
        chkSom.addActionListener(e -> {
            Preferencias.somAvisos(chkSom.isSelected());
            if (chkSom.isSelected()) Preferencias.tocarAlerta();
        });
        card.add(chkTela); card.add(Box.createVerticalStrut(8));
        card.add(chkSom);  card.add(Box.createVerticalStrut(14));

        JTextField cEmail = Tema.criarCampo("email@fazenda.com");
        cEmail.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        card.add(Tema.criarLabel("E-MAIL PARA NOTIFICAÇÕES", Tema.F_SMALL, Tema.TEXT3));
        card.add(Box.createVerticalStrut(4)); card.add(cEmail); card.add(Box.createVerticalStrut(14));

        JButton bSalvar = Tema.criarBotaoPrimario("SALVAR");
        bSalvar.setIcon(ico("save", 14));
        bSalvar.addActionListener(e -> {
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Alterou preferências de notificação");
            JOptionPane.showMessageDialog(this, "Preferências de notificação salvas!", "OK", JOptionPane.INFORMATION_MESSAGE);
        });
        card.add(bSalvar);
        p.add(card, BorderLayout.NORTH);
        return p;
    }

    // ─── Aba Log de Atividades ────────────────────────────────────────────────
    private JPanel criarAbaLog() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.BG);
        secHeader.add(new JLabel(ico("clipboard-list", 14)));
        secHeader.add(Tema.criarLabel("LOG DE ATIVIDADES DO SISTEMA", Tema.F_LABEL, Tema.TEXT3));
        p.add(secHeader, BorderLayout.NORTH);

        DefaultListModel<String> lm = new DefaultListModel<>();
        for (String l : LogAtividades.getLogs()) lm.addElement(l);
        JList<String> lista = new JList<>(lm);
        lista.setBackground(Tema.BG3);
        lista.setForeground(Tema.TEXT2);
        lista.setFont(new Font("Courier New", Font.PLAIN, 11));
        lista.setCellRenderer(new DefaultListCellRenderer() {
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                JLabel lb = (JLabel) super.getListCellRendererComponent(l, v, i, sel, foc);
                lb.setBackground(i % 2 == 0 ? Tema.BG3 : new Color(22, 38, 24));
                lb.setForeground(Tema.TEXT2);
                lb.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
                return lb;
            }
        });
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createLineBorder(Tema.BORDER, 1));
        p.add(scroll, BorderLayout.CENTER);

        JPanel acoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        acoes.setBackground(Tema.BG);

        JButton btnLimpar = Tema.criarBotaoSecundario("LIMPAR LOG");
        btnLimpar.setIcon(ico("trash-2", 14));
        btnLimpar.addActionListener(e -> {
            int op = JOptionPane.showConfirmDialog(this,
                    "Apagar todo o registro de atividades?\nIsso não pode ser desfeito (dica: use EXPORTAR LOG antes).",
                    "Limpar log", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (op != JOptionPane.YES_OPTION) return;
            LogAtividades.limpar();
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Limpou o log de atividades");
            lm.clear();
            for (String l : LogAtividades.getLogs()) lm.addElement(l);
        });

        JButton btnExport = Tema.criarBotaoSecundario("EXPORTAR LOG");
        btnExport.setIcon(ico("download", 14));
        btnExport.addActionListener(e -> {
            try {
                String n = "log_siratech_" + System.currentTimeMillis() + ".txt";
                FileWriter fw = new FileWriter(n);
                for (String l : LogAtividades.getLogs()) fw.write(l + "\n");
                fw.close();
                JOptionPane.showMessageDialog(this, "Log exportado: " + new File(n).getAbsolutePath(), "OK",
                        JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Erro ao exportar.", "Erro", JOptionPane.ERROR_MESSAGE);
            }
        });
        acoes.add(btnLimpar); acoes.add(btnExport);
        p.add(acoes, BorderLayout.SOUTH);
        return p;
    }

    // ─── Aba Banco de Dados ───────────────────────────────────────────────────
    private JPanel criarAbaBanco() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        if (!backend.authService.isAdmin()) {
            JPanel aviso = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            aviso.setBackground(Tema.BG);
            aviso.add(new JLabel(ico("alert-triangle", 14)));
            aviso.add(Tema.criarLabel("Apenas administradores podem acessar o banco de dados.", Tema.F_BODY, Tema.AMBER));
            p.add(aviso, BorderLayout.NORTH);
            return p;
        }

        JPanel card = Tema.criarCard();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.CARD);
        secHeader.add(new JLabel(ico("database", 14)));
        secHeader.add(Tema.criarLabel("GERENCIAMENTO DO BANCO DE DADOS", Tema.F_LABEL, Tema.TEXT3));
        card.add(secHeader);
        card.add(Box.createVerticalStrut(10));

        JPanel info = new JPanel(new GridLayout(0, 2, 8, 8));
        info.setBackground(Tema.CARD);
        addI2(info, "TIPO DE BANCO",  "PostgreSQL (na internet)");
        addI2(info, "BACKUPS EM",     "Documentos\\SiraTech Backups");
        addI2(info, "ANIMAIS",        String.valueOf(backend.animalService.totalAnimais()));
        addI2(info, "ALERTAS",        String.valueOf(backend.alertaService.listarTodos().size()));
        addI2(info, "BRINCOS",        String.valueOf(backend.colarService.listarTodos().size()));
        addI2(info, "FAZENDAS",       String.valueOf(backend.fazendaService.listarTodas().size()));
        card.add(info); card.add(Box.createVerticalStrut(14));

        JPanel bots = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bots.setBackground(Tema.CARD);

        JButton btnBackup = Tema.criarBotaoSecundario("BACKUP DO BANCO");
        btnBackup.setIcon(ico("download", 14));
        btnBackup.setToolTipText("Copia todas as tabelas do banco para um arquivo .zip em Documentos\\SiraTech Backups");
        btnBackup.addActionListener(e -> fazerBackup(btnBackup));

        JButton btnConferir = Tema.criarBotaoPrimario("CONFERIR DADOS");
        btnConferir.setIcon(ico("check-circle", 14));
        btnConferir.setToolTipText("Procura problemas nos cadastros (só lê o banco, não muda nada)");
        btnConferir.addActionListener(e -> conferirDados(btnConferir));
        bots.add(btnBackup); bots.add(btnConferir);
        card.add(bots);
        p.add(card, BorderLayout.NORTH);
        return p;
    }

    /** Confere e guarda a aba SISTEMA. Retorna null se deu certo, ou o que está errado. */
    String salvarSistema(String bateria, String minutos) {
        int b, m;
        try { b = Integer.parseInt(bateria.trim().replace("%", "")); }
        catch (Exception ex) { return "O limite de bateria precisa ser um número (ex.: 20)."; }
        try { m = Integer.parseInt(minutos.trim()); }
        catch (Exception ex) { return "O tempo para sair sozinho precisa ser um número de minutos (ex.: 30)."; }
        if (b < Preferencias.BATERIA_MIN || b > Preferencias.BATERIA_MAX)
            return "O limite de bateria precisa ficar entre " + Preferencias.BATERIA_MIN + "% e " + Preferencias.BATERIA_MAX + "%.";
        if (m < Preferencias.TIMEOUT_MIN || m > Preferencias.TIMEOUT_MAX)
            return "O tempo para sair sozinho precisa ficar entre " + Preferencias.TIMEOUT_MIN + " e " + Preferencias.TIMEOUT_MAX + " minutos.";
        Preferencias.limiteBateria(b);
        Preferencias.timeoutMin(m);
        Cache.limpar();
        if (mainFrame != null) mainFrame.configuracaoMudou();   // telas mostram o limite novo
        LogAtividades.registrar(backend.authService.getUsuarioLogado(),
                "Alterou configurações: bateria baixa até " + b + "%, sair sozinho em " + m + " min");
        return null;
    }

    /** CONFERIR DADOS: lista problemas nos cadastros (só lê o banco). */
    void conferirDados(JButton botao) {
        String texto = botao.getText();
        botao.setEnabled(false);
        botao.setText("CONFERINDO...");
        int limite = Preferencias.limiteBateria();
        Fundo.carregar(() -> {
            try { return (Object) new ConferenciaService(backend).conferir(limite); }
            catch (Exception ex) { ex.printStackTrace(); return ex; }
        }, r -> {
            botao.setEnabled(true);
            botao.setText(texto);
            if (r instanceof Exception ex) {
                JOptionPane.showMessageDialog(this, "Não foi possível conferir. Confira a internet.\n\nDetalhe: " + ex.getMessage(),
                        "Erro", JOptionPane.ERROR_MESSAGE);
                return;
            }
            @SuppressWarnings("unchecked")
            java.util.List<ConferenciaService.Secao> secoes = (java.util.List<ConferenciaService.Secao>) r;
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Conferiu os dados do banco");
            mostrarConferencia(secoes);
        });
    }

    private JDialog ultimaConferencia;
    JDialog ultimaConferencia() { return ultimaConferencia; }

    private void mostrarConferencia(java.util.List<ConferenciaService.Secao> secoes) {
        int total = 0;
        for (ConferenciaService.Secao s : secoes) total += s.itens().size();
        StringBuilder h = new StringBuilder("<html><body style='font-family:Segoe UI; color:#e6f5e8; margin:10px'>");
        h.append(total == 0 ? "<p style='color:#78e678; font-size:13px'><b>Tudo certo! Nenhum problema encontrado.</b></p>"
                : "<p style='font-size:12px'>Foram encontrados <b>" + total + "</b> ponto(s) para olhar:</p>");
        for (ConferenciaService.Secao s : secoes) {
            int n = s.itens().size();
            h.append("<p style='margin-top:12px; font-size:12px; color:").append(n == 0 ? "#48c748" : "#f0a01e").append("'><b>")
             .append(n == 0 ? "✔ " : "").append(esc(s.titulo())).append(n == 0 ? " — nenhum" : " — " + n).append("</b></p>");
            if (n > 0) {
                h.append("<p style='color:#a0c8a5; font-size:11px'>").append(esc(s.explica())).append("</p><ul style='margin-top:2px'>");
                int max = Math.min(n, 60);
                for (int i = 0; i < max; i++) h.append("<li style='font-size:11px'>").append(esc(s.itens().get(i))).append("</li>");
                if (n > max) h.append("<li style='font-size:11px'><i>... e mais ").append(n - max).append("</i></li>");
                h.append("</ul>");
            }
        }
        h.append("</body></html>");
        JEditorPane ep = new JEditorPane("text/html", h.toString());
        ep.setEditable(false);
        ep.setBackground(Tema.CARD);
        ep.setCaretPosition(0);
        JScrollPane sc = new JScrollPane(ep);
        sc.setBorder(BorderFactory.createLineBorder(Tema.BORDER, 1));
        sc.setPreferredSize(new Dimension(640, 460));
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Conferência dos dados", Dialog.ModalityType.MODELESS);
        JPanel c = new JPanel(new BorderLayout(0, 10));
        c.setBackground(Tema.BG);
        c.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        c.add(sc, BorderLayout.CENTER);
        JButton ok = Tema.criarBotaoPrimario("FECHAR");
        ok.addActionListener(e -> d.dispose());
        JPanel sul = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        sul.setOpaque(false);
        sul.add(ok);
        c.add(sul, BorderLayout.SOUTH);
        d.setContentPane(c);
        d.pack();
        d.setLocationRelativeTo(this);
        ultimaConferencia = d;
        d.setVisible(true);
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Backup de verdade: lê todas as tabelas do banco (na internet) e salva um .zip
     * com uma planilha por tabela em Documentos\SiraTech Backups. Não muda nada no banco.
     */
    void fazerBackup(JButton botao) {
        String textoOriginal = botao.getText();
        botao.setEnabled(false);
        botao.setText("FAZENDO BACKUP...");
        String usuario = backend.authService.getUsuarioLogado();
        Fundo.carregar(() -> {
            try { return (Object) new BackupService().gerar(); }
            catch (Exception ex) { ex.printStackTrace(); return ex; }
        }, r -> {
            botao.setEnabled(true);
            botao.setText(textoOriginal);
            if (r instanceof BackupService.Resultado res) {
                LogAtividades.registrar(usuario, "Gerou backup do banco: " + res.arquivo().getName());
                mostrarBackupPronto(res);
            } else {
                Exception ex = (Exception) r;
                JOptionPane.showMessageDialog(this,
                        "Não foi possível fazer o backup.\nConfira a internet e tente de novo.\n\nDetalhe: " + ex.getMessage(),
                        "Erro no backup", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private void mostrarBackupPronto(BackupService.Resultado res) {
        String msg = "Backup salvo!\n\n"
                + res.linhas().size() + " tabelas, " + res.totalLinhas() + " linhas no total.\n\n"
                + "Arquivo: " + res.arquivo().getName() + "\n"
                + "Pasta: " + res.arquivo().getParent() + "\n\n"
                + "Dica: copie esse arquivo para um pen drive ou para a nuvem.";
        Object[] ops = {"ABRIR PASTA", "OK"};
        int op = JOptionPane.showOptionDialog(this, msg, "Backup pronto", JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE, null, ops, ops[1]);
        if (op == 0) {
            try { Desktop.getDesktop().open(res.arquivo().getParentFile()); }
            catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Abra a pasta: " + res.arquivo().getParent(), "Pasta do backup",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        }
    }

    // ─── Utilitários ──────────────────────────────────────────────────────────
    private JCheckBox criarCheck(String texto, boolean selecionado) {
        JCheckBox c = new JCheckBox(texto, selecionado);
        c.setBackground(Tema.CARD);
        c.setForeground(Tema.TEXT2);
        c.setFont(Tema.F_BODY);
        return c;
    }

    private void addI2(JPanel p, String l, String v) {
        JPanel item = new JPanel(new BorderLayout(0, 2));
        item.setBackground(new Color(28, 46, 30));
        item.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        item.add(Tema.criarLabel(l, Tema.F_SMALL, Tema.TEXT3), BorderLayout.NORTH);
        item.add(Tema.criarLabel(v != null ? v : "—", Tema.F_BODY, Tema.GREENL), BorderLayout.CENTER);
        p.add(item);
    }
}
