package frontend;

import backend.*;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.awt.event.*;
import java.io.FileWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;
import javax.swing.text.MaskFormatter;
import java.text.ParseException;

public class CadastroAnimalScreen extends JPanel {

    private final Backend   backend;
    private final MainFrame mainFrame;

    private JTextField    campoNome, campoBrinco, campoPeso, campoObs, campoDataNasc;
    private JComboBox<String> comboRaca, comboSexo, comboLote, comboStatus, comboColar, comboFazenda;
    // etapa 13: genética
    private JComboBox<String> comboPai, comboMae, comboNotaLeite, comboNotaPeso, comboNotaResist;
    private final List<Animal> opcoesPai = new java.util.ArrayList<>(), opcoesMae = new java.util.ArrayList<>();
    private DefaultTableModel tabelaModel;
    private JTable            tabela;
    private int editandoId = 0;

    // ─── Ícones FlatLaf ───────────────────────────────────────────────────────
    private static FlatSVGIcon ico(String name, int size) {
    try {
        return new FlatSVGIcon("icons/" + name + ".svg", size, size);
    } catch (Exception e) {
        return null;
    }
}

    public CadastroAnimalScreen(MainFrame frame, Backend backend) {
        this.mainFrame = frame;
        this.backend   = backend;
        setBackground(Tema.BG);
        setLayout(new BorderLayout());
        add(new NavBar(frame, backend, 1), BorderLayout.NORTH);
        add(criarConteudo(), BorderLayout.CENTER);
    }

    public void atualizar() {
        recarregarTabela();
        recarregarPesos();
        // Recarrega o combo de fazendas (pode ter sido cadastrada uma nova)
        recarregarComboFazendas();
        // Recarrega o combo de lotes conforme a fazenda ativa atual
        atualizarComboLotes(comboLote, backend.getFazendaAtiva());
        // Recarrega o combo de brincos disponíveis (pode ter mudado em ColeiraScreen)
        recarregarComboColar();
    }

    public void recarregarComboFazendas() {
        if (comboFazenda == null) return;
        comboFazenda.removeAllItems();
        List<Fazenda> fazendas = backend.fazendaService.listarTodas();
        if (fazendas.isEmpty()) {
            comboFazenda.addItem("Nenhuma fazenda");
        } else {
            for (Fazenda f : fazendas) {
                comboFazenda.addItem(f.getNome());
            }
            // Tenta selecionar a fazenda ativa
            Fazenda fa = backend.getFazendaAtiva();
            if (fa != null) {
                for (int i = 0; i < fazendas.size(); i++) {
                    if (fazendas.get(i).getId() == fa.getId()) {
                        comboFazenda.setSelectedIndex(i);
                        break;
                    }
                }
            }
        }
    }

    public void recarregarComboColar() {
        if (comboColar == null) return;
        // Guarda seleção atual para tentar preservá-la
        Object selecaoAtual = comboColar.getSelectedItem();
        comboColar.removeAllItems();
        comboColar.addItem("Sem brinco");
        List<Colar> disp = backend.colarService.listarDisponiveis();
        for (Colar c : disp)
            comboColar.addItem(c.getId() + " | " + c.getBateria() + "%");
        // Restaura seleção se ainda existir
        if (selecaoAtual != null)
            comboColar.setSelectedItem(selecaoAtual);
    }
    private JPanel criarConteudo() {
        JTabbedPane abas = Tema.criarAbas();
        abas.addTab("CADASTRO & LISTA",  ico("clipboard-list", 14), criarAbaLista());
        abas.addTab("HISTÓRICO DE PESO", ico("trending-up", 14),    criarAbaPeso());
        abas.addTab("FILTROS & BUSCA",   ico("filter", 14),         criarAbaFiltros());

        JPanel c = new JPanel(new BorderLayout());
        c.setBackground(Tema.BG);

        JPanel h = new JPanel(new BorderLayout());
        h.setBackground(Tema.BG);
        h.setBorder(BorderFactory.createEmptyBorder(12, 16, 8, 16));

        // Título com ícone
        JPanel titulo = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        titulo.setBackground(Tema.BG);
        titulo.add(new JLabel(ico("tag", 20)));
        titulo.add(Tema.criarLabel("GESTÃO DE ANIMAIS", Tema.F_TITLE, Tema.GREENL));
        h.add(titulo, BorderLayout.WEST);

        JPanel hr = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        hr.setBackground(Tema.BG);

        JButton btnRefresh = Tema.criarBotaoRefresh();
        btnRefresh.setIcon(ico("refresh-cw", 14));
        btnRefresh.addActionListener(e -> recarregarTabela());

        JButton btnNovo = Tema.criarBotaoPrimario("NOVO ANIMAL");
        btnNovo.setIcon(ico("plus-circle", 14));
        btnNovo.addActionListener(e -> limpar());

        hr.add(btnRefresh);
        hr.add(btnNovo);
        h.add(hr, BorderLayout.EAST);

        c.add(h, BorderLayout.NORTH);
        c.add(abas, BorderLayout.CENTER);
        return c;
    }

    private JPanel criarAbaLista() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel grade = new JPanel(new GridLayout(1, 2, 12, 0));
        grade.setPreferredSize(new Dimension(0, 700));
        grade.setBackground(Tema.BG);
        grade.add(criarForm());
        grade.add(criarTabela2());
        p.add(grade, BorderLayout.CENTER);

        JPanel acoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        acoes.setBackground(Tema.BG);

        JButton bS = Tema.criarBotaoPrimario("SALVAR");
        bS.setIcon(ico("save", 14));

        JButton bD = Tema.criarBotaoSecundario("DETALHES");
        bD.setIcon(ico("search", 14));

        JButton bE = Tema.criarBotaoCyan("EDITAR");
        bE.setIcon(ico("edit", 14));

        JButton bR = Tema.criarBotaoPerigo("REMOVER");
        bR.setIcon(ico("trash-2", 14));

        JButton bC = Tema.criarBotaoSecundario("CANCELAR");
        bC.setIcon(ico("x", 14));

        JButton bO = Tema.criarBotaoPrimario("EXPORTAR OBSIDIAN");
        bO.setIcon(ico("download", 14));

        bS.addActionListener(e -> salvar());
        bD.addActionListener(e -> detalhes());
        bE.addActionListener(e -> editar());
        bR.addActionListener(e -> remover());
        bC.addActionListener(e -> limpar());
        bO.addActionListener(e -> exportarParaObsidian());

        acoes.add(bS); acoes.add(bD); acoes.add(bE); acoes.add(bR); acoes.add(bC); acoes.add(bO);
        p.add(acoes, BorderLayout.SOUTH);
        return p;
    }

    private JPanel criarForm() {
        JPanel card = Tema.criarCard();
        card.setLayout(new BorderLayout());

        // Painel interno com GridBagLayout para controle total do alinhamento
        JPanel inner = new JPanel(new GridBagLayout());
        inner.setBackground(Tema.CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill    = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx   = 0;
        gbc.gridy   = 0;
        gbc.insets  = new Insets(0, 0, 0, 0);

        // -- Cabecalho ------------------------------------------------------
        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.CARD);
        secHeader.add(new JLabel(ico("tag", 14)));
        secHeader.add(Tema.criarLabel("DADOS DO ANIMAL", Tema.F_LABEL, Tema.TEXT3));
        inner.add(secHeader, gbc);

        // -- NOME / No BRINCO -----------------------------------------------
        gbc.gridy++;
        gbc.insets = new Insets(10, 0, 0, 0);
        campoNome   = Tema.criarCampo("");
        campoBrinco = Tema.criarCampo("");
        inner.add(Tema.par("NOME", campoNome, "Nº BRINCO", campoBrinco), gbc);

        // -- RACA / SEXO ----------------------------------------------------
        gbc.gridy++;
        gbc.insets = new Insets(6, 0, 0, 0);
        comboRaca = Tema.criarCombo("Nelore","Angus","Gir","Brahman","Senepol","Tabapuã","Simmental","Hereford");
        comboSexo = Tema.criarCombo("Femea","Macho");
        inner.add(Tema.par("RAÇA", comboRaca, "SEXO", comboSexo), gbc);

        // -- PESO / DATA NASC. ----------------------------------------------
        gbc.gridy++;

        campoPeso = Tema.criarCampo("");

        try {
        MaskFormatter mascaraData = new MaskFormatter("##/##/####");
        mascaraData.setPlaceholderCharacter('_');
        campoDataNasc = new JFormattedTextField(mascaraData);
        campoDataNasc.setBackground(Tema.BG3);
        campoDataNasc.setForeground(Tema.TEXT);
        campoDataNasc.setCaretColor(Tema.GREENL);
        campoDataNasc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Tema.BORDER, 1),
            BorderFactory.createEmptyBorder(7, 12, 7, 12)));

    campoDataNasc.setFont(Tema.F_BODY);

        } catch (ParseException e) {
            e.printStackTrace();
        }
        inner.add(Tema.par("PESO (KG)", campoPeso, "DATA NASC.", campoDataNasc), gbc);

        // -- FAZENDA / LOTE -------------------------------------------------
        gbc.gridy++;
        List<Fazenda> fazendas = backend.fazendaService.listarTodas();
        String[] nomFaz = fazendas.stream().map(Fazenda::getNome).toArray(String[]::new);
        comboFazenda = nomFaz.length > 0 ? Tema.criarCombo(nomFaz) : Tema.criarCombo("Nenhuma fazenda");

        Fazenda fa = backend.getFazendaAtiva();
        if (fa != null) {
            for (int i = 0; i < fazendas.size(); i++) {
                if (fazendas.get(i).getId() == fa.getId()) {
                    comboFazenda.setSelectedIndex(i);
                    break;
                }
            }
        }
        // Carrega lotes do banco filtrando pela fazenda ativa
        comboLote = carregarComboLotes(fa);
        inner.add(Tema.par("FAZENDA", comboFazenda, "LOTE", comboLote), gbc);

        // Ao trocar de fazenda, recarrega os lotes disponíveis
        comboFazenda.addActionListener(e -> {
            int idx = comboFazenda.getSelectedIndex();
            List<Fazenda> fList = backend.fazendaService.listarTodas();
            Fazenda fSel = (idx >= 0 && idx < fList.size()) ? fList.get(idx) : null;
            atualizarComboLotes(comboLote, fSel);
        });

        // -- STATUS / COLAR GPS ---------------------------------------------
        gbc.gridy++;
        comboStatus = Tema.criarCombo("Ativo","Vendido","Abatido");
        List<Colar> disp = backend.colarService.listarDisponiveis();
        String[] opts = new String[disp.size() + 1];
        opts[0] = "Sem brinco";
        for (int i = 0; i < disp.size(); i++)
            opts[i+1] = disp.get(i).getId() + " | " + disp.get(i).getBateria() + "%";
        comboColar = Tema.criarCombo(opts);
        inner.add(Tema.par("STATUS", comboStatus, "BRINCO", comboColar), gbc);

        // -- PAI / MAE (etapa 13) --------------------------------------------
        gbc.gridy++;
        comboPai = Tema.criarCombo("Desconhecido");
        comboMae = Tema.criarCombo("Desconhecida");
        recarregarPais();
        inner.add(Tema.par("PAI", comboPai, "MÃE", comboMae), gbc);

        // -- GENETICA (notas 1 a 5) -----------------------------------------
        gbc.gridy++;
        String[] notas = {"—", "1", "2", "3", "4", "5"};
        comboNotaLeite  = Tema.criarCombo(notas);
        comboNotaPeso   = Tema.criarCombo(notas);
        comboNotaResist = Tema.criarCombo(notas);
        JPanel gen = new JPanel(new GridLayout(1, 3, 8, 0));
        gen.setBackground(Tema.CARD);
        gen.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        gen.add(Tema.campo("NOTA LEITE", comboNotaLeite));
        gen.add(Tema.campo("NOTA PESO", comboNotaPeso));
        gen.add(Tema.campo("RESISTÊNCIA", comboNotaResist));
        inner.add(gen, gbc);

        // -- OBSERVACOES ----------------------------------------------------
        gbc.gridy++;
        gbc.insets = new Insets(6, 0, 2, 0);
        inner.add(Tema.criarLabel("OBSERVAÇÕES", Tema.F_SMALL, Tema.TEXT3), gbc);

        gbc.gridy++;
        gbc.insets = new Insets(0, 0, 0, 0);
        campoObs = Tema.criarCampo("");
        inner.add(campoObs, gbc);

        // Empurra tudo para o topo com glue no final
        gbc.gridy++;
        gbc.weighty = 1.0;
        gbc.fill    = GridBagConstraints.VERTICAL;
        inner.add(Box.createVerticalGlue(), gbc);

        card.add(inner, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(0, 770));
        card.setMinimumSize(new Dimension(0, 720));
        return card;
    }

    private JPanel criarTabela2() {
        JPanel card = Tema.criarCard();
        card.setLayout(new BorderLayout(0, 6));

        JPanel topo = new JPanel(new BorderLayout());
        topo.setBackground(Tema.CARD);

        JPanel topoLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        topoLeft.setBackground(Tema.CARD);
        topoLeft.add(new JLabel(ico("list", 14)));
        topoLeft.add(Tema.criarLabel("ANIMAIS CADASTRADOS", Tema.F_LABEL, Tema.TEXT3));
        topo.add(topoLeft, BorderLayout.WEST);
        topo.add(Tema.criarLabel("2× → detalhes", Tema.F_SMALL, Tema.TEXT3), BorderLayout.EAST);
        card.add(topo, BorderLayout.NORTH);

        String[] cols = {"NOME","BRINCO","RAÇA","LOTE","BRINCO","STATUS"};
        tabelaModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        recarregarTabela();
        tabela = Tema.criarTabela(tabelaModel);
        tabela.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) detalhes();
            }
        });
        card.add(Tema.criarScroll(tabela), BorderLayout.CENTER);
        return card;
    }

    private void recarregarTabela() {
        if (tabelaModel == null) return;
        tabelaModel.setRowCount(0);
        Fazenda fa = backend.getFazendaAtiva();
        List<Animal> lista = fa != null
                ? backend.animalService.listarPorFazenda(fa.getId())
                : backend.animalService.listarTodos();
        for (Animal atualizado : lista) {
            // A lista já vem do banco com o brinco (colar) carregado — não precisa buscar animal por animal
            tabelaModel.addRow(new Object[]{
                    atualizado.getNome(), atualizado.getNumeroBrinco(), atualizado.getRaca(), atualizado.getLote(),
                    atualizado.getColar() != null ? atualizado.getColar().getId() : "—", atualizado.getStatus()});
        }
    }

    private DefaultTableModel modeloPeso;
    private JLabel lblPesoInfo;
    private int pesoPedido = 0;

    /** Busca as pesagens da fazenda (por trás, sem travar) e enche a tabela. */
    void recarregarPesos() {
        if (modeloPeso == null) return;
        Fazenda fa = backend.getFazendaAtiva();
        if (fa == null) { modeloPeso.setRowCount(0); return; }
        final int meu = ++pesoPedido;
        Fundo.carregar(() -> backend.historicoVetService.listarPesagens(fa.getId()), lista -> {
            if (meu != pesoPedido) return;
            modeloPeso.setRowCount(0);
            for (HistoricoVet h : lista) {
                Double kg = HistoricoVetService.pesoDe(h.getObservacoes());
                Double antes = HistoricoVetService.pesoAntesDe(h.getObservacoes());
                String variacao = kg == null || antes == null || antes <= 0 ? "—"
                        : String.format("%+.1f kg", kg - antes);
                modeloPeso.addRow(new Object[]{
                        h.getAnimal() != null ? h.getAnimal().getNome() : "—",
                        h.getDataStr(),
                        kg == null ? "—" : String.format("%.1f", kg),
                        variacao,
                        h.getVeterinario() == null ? "—" : h.getVeterinario()});
            }
            if (lblPesoInfo != null) lblPesoInfo.setText(lista.isEmpty()
                    ? "Nenhuma pesagem nesta fazenda ainda. Clique em REGISTRAR PESO."
                    : lista.size() + " pesagem(ns). As da balança do jogo também aparecem aqui.");
        });
    }

    private JDialog ultimaJanelaPeso;
    JDialog ultimaJanelaPeso() { return ultimaJanelaPeso; }

    /** Janela "Registrar peso": animal, data e peso. Grava na ficha e no histórico. */
    void registrarPeso() {
        Fazenda fa = backend.getFazendaAtiva();
        if (fa == null) {
            JOptionPane.showMessageDialog(this, "Escolha uma fazenda primeiro.", "Registrar peso", JOptionPane.WARNING_MESSAGE);
            return;
        }
        List<Animal> animais = new java.util.ArrayList<>(backend.animalService.listarAtivosPorFazenda(fa.getId()));
        if (animais.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Esta fazenda não tem animais ativos.", "Registrar peso", JOptionPane.WARNING_MESSAGE);
            return;
        }
        animais.sort(java.util.Comparator.comparing(a -> a.getNome() == null ? "" : a.getNome().toLowerCase()));
        String[] nomes = new String[animais.size()];
        for (int i = 0; i < animais.size(); i++) {
            Animal a = animais.get(i);
            nomes[i] = a.getNome() + (a.getNumeroBrinco() != null && !a.getNumeroBrinco().isBlank() ? "  (brinco " + a.getNumeroBrinco() + ")" : "")
                    + (a.getPeso() > 0 ? "  — " + String.format("%.1f", a.getPeso()) + " kg" : "");
        }
        JComboBox<String> cAnimal = Tema.criarCombo(nomes);
        int sel = tabela != null ? tabela.getSelectedRow() : -1;
        if (sel >= 0) {
            Object nome = tabela.getValueAt(sel, 0);
            for (int i = 0; i < animais.size(); i++) if (animais.get(i).getNome().equals(nome)) cAnimal.setSelectedIndex(i);
        }
        JTextField cData = Tema.criarCampo(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        JTextField cPeso = Tema.criarCampo("");
        JLabel erro = Tema.criarLabel(" ", Tema.F_SMALL, Tema.RED);

        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Registrar peso", Dialog.ModalityType.APPLICATION_MODAL);
        JPanel c = new JPanel();
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        c.setBackground(Tema.CARD);
        c.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        for (JComponent[] par : new JComponent[][]{
                {Tema.criarLabel("ANIMAL", Tema.F_SMALL, Tema.TEXT3), cAnimal},
                {Tema.criarLabel("DATA (dd/mm/aaaa)", Tema.F_SMALL, Tema.TEXT3), cData},
                {Tema.criarLabel("PESO (KG) — ex.: 412,5", Tema.F_SMALL, Tema.TEXT3), cPeso}}) {
            for (JComponent k : par) { k.setAlignmentX(LEFT_ALIGNMENT); k.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36)); c.add(k); c.add(Box.createVerticalStrut(4)); }
            c.add(Box.createVerticalStrut(6));
        }
        erro.setAlignmentX(LEFT_ALIGNMENT);
        c.add(erro);
        c.add(Box.createVerticalStrut(8));
        JButton salvar = Tema.criarBotaoPrimario("SALVAR PESO");
        JButton cancelar = Tema.criarBotaoSecundario("CANCELAR");
        JPanel bots = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bots.setOpaque(false);
        bots.add(cancelar); bots.add(salvar);
        bots.setAlignmentX(LEFT_ALIGNMENT);
        c.add(bots);
        cancelar.addActionListener(e -> d.dispose());
        salvar.addActionListener(e -> {
            java.time.LocalDate data;
            double peso;
            try { data = java.time.LocalDate.parse(cData.getText().trim(), java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")); }
            catch (Exception ex) { erro.setText("Data inválida. Use dd/mm/aaaa (ex.: 22/12/2026)."); return; }
            try { peso = Double.parseDouble(cPeso.getText().trim().replace("kg", "").trim().replace(',', '.')); }
            catch (Exception ex) { erro.setText("Peso inválido. Digite só o número (ex.: 412,5)."); return; }
            Animal a = animais.get(cAnimal.getSelectedIndex());
            String quem = "Sistema (" + backend.authService.getUsuarioLogado() + ")";
            salvar.setEnabled(false);
            erro.setForeground(Tema.TEXT3);
            erro.setText("Salvando...");
            Fundo.carregar(() -> backend.historicoVetService.registrarPeso(a.getId(), data, peso, quem), msg -> {
                salvar.setEnabled(true);
                if (msg != null) { erro.setForeground(Tema.RED); erro.setText(msg); return; }
                LogAtividades.registrar(backend.authService.getUsuarioLogado(),
                        "Registrou peso de " + a.getNome() + ": " + String.format("%.1f", peso) + " kg");
                d.dispose();
                recarregarPesos();
                recarregarTabela();
            });
        });
        d.getRootPane().setDefaultButton(salvar);
        d.setContentPane(c);
        d.pack();
        d.setSize(Math.max(420, d.getWidth()), d.getHeight());
        d.setLocationRelativeTo(this);
        ultimaJanelaPeso = d;
        d.setVisible(true);
    }

    private JPanel criarAbaPeso() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel secHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        secHeader.setBackground(Tema.BG);
        secHeader.add(new JLabel(ico("trending-up", 14)));
        secHeader.add(Tema.criarLabel("HISTÓRICO DE PESO", Tema.F_LABEL, Tema.TEXT3));
        p.add(secHeader, BorderLayout.NORTH);

        String[] cols = {"ANIMAL", "DATA", "PESO (KG)", "VARIAÇÃO", "QUEM PESOU"};
        modeloPeso = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        p.add(Tema.criarScroll(Tema.criarTabela(modeloPeso)), BorderLayout.CENTER);

        JPanel acoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        acoes.setBackground(Tema.BG);
        JButton btnAdd = Tema.criarBotaoPrimario("REGISTRAR PESO");
        btnAdd.setIcon(ico("plus", 14));
        btnAdd.addActionListener(e -> registrarPeso());
        acoes.add(btnAdd);
        lblPesoInfo = Tema.criarLabel("As pesagens da balança do jogo também aparecem aqui.", Tema.F_SMALL, Tema.TEXT3);
        acoes.add(lblPesoInfo);
        p.add(acoes, BorderLayout.SOUTH);
        return p;
    }

    private JPanel criarAbaFiltros() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Tema.BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        filtros.setBackground(Tema.BG);
        filtros.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.BORDER, 1),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));

        filtros.add(Tema.criarLabel("LOTE:",  Tema.F_SMALL, Tema.TEXT3));
        JComboBox<String> fLote = construirComboFiltroLotes();
        filtros.add(fLote);
        filtros.add(Tema.criarLabel("STATUS:",Tema.F_SMALL, Tema.TEXT3));
        JComboBox<String> fStatus = Tema.criarCombo("Todos","Ativo","Vendido","Abatido");
        filtros.add(fStatus);
        filtros.add(Tema.criarLabel("RAÇA:",  Tema.F_SMALL, Tema.TEXT3));
        JComboBox<String> fRaca   = Tema.criarCombo("Todas","Nelore","Angus","Gir","Brahman","Senepol");
        filtros.add(fRaca);
        JTextField busca = Tema.criarCampo("Buscar...");
        busca.setPreferredSize(new Dimension(180, 32));
        filtros.add(busca);
        p.add(filtros, BorderLayout.NORTH);

        String[] cols = {"NOME","BRINCO","RAÇA","LOTE","PESO","STATUS"};
        DefaultTableModel mf = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        Runnable carregar = () -> {
            mf.setRowCount(0);
            // Bug 1 e 3 corrigido: busca sempre atualizada do banco a cada execução
            Fazenda faAtual = backend.getFazendaAtiva();
            List<Animal> todos = faAtual != null
                    ? backend.animalService.listarPorFazenda(faAtual.getId())
                    : backend.animalService.listarTodos();
            String lo = fLote.getSelectedItem().toString();
            String st = fStatus.getSelectedItem().toString();
            String ra = fRaca.getSelectedItem().toString();
            String bu = busca.getText().trim().toLowerCase();
            for (Animal a : todos) {
                if (!"Todos".equals(lo) && !lo.equals(a.getLote())) continue;
                if (!"Todos".equals(st) && !st.equals(a.getStatus())) continue;
                if (!"Todas".equals(ra) && !ra.equals(a.getRaca())) continue;
                if (!bu.isEmpty() && !bu.equals("buscar...")
                        && !a.getNome().toLowerCase().contains(bu)
                        && !a.getNumeroBrinco().toLowerCase().contains(bu)) continue;
                mf.addRow(new Object[]{a.getNome(), a.getNumeroBrinco(), a.getRaca(),
                        a.getLote(), a.getPeso() > 0 ? a.getPeso() + " kg" : "—", a.getStatus()});
            }
        };
        carregar.run();
        fLote.addActionListener(e -> carregar.run());
        fStatus.addActionListener(e -> carregar.run());
        fRaca.addActionListener(e -> carregar.run());
        busca.addActionListener(e -> carregar.run());

        JButton csv = Tema.criarBotaoSecundario("EXPORTAR CSV");
        csv.setIcon(ico("download", 14));
        csv.addActionListener(e -> {
            Fazenda faExp = backend.getFazendaAtiva();
            List<Animal> todosExp = faExp != null
                    ? backend.animalService.listarPorFazenda(faExp.getId())
                    : backend.animalService.listarTodos();
            exportarCSV(todosExp);
        });
        JPanel s = new JPanel(new FlowLayout(FlowLayout.LEFT));
        s.setBackground(Tema.BG);
        s.add(csv);

        p.add(Tema.criarScroll(Tema.criarTabela(mf)), BorderLayout.CENTER);
        p.add(s, BorderLayout.SOUTH);
        return p;
    }

    private void salvar() {
        String nome   = campoNome.getText().trim();
        String brinco = campoBrinco.getText().trim();
        if (nome.isEmpty() || brinco.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nome e brinco são obrigatórios!", "Aviso",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        Animal a = editandoId > 0
                ? backend.animalService.buscarPorId(editandoId).orElse(new Animal())
                : new Animal();

        a.setNome(nome);
        a.setNumeroBrinco(brinco);
        a.setRaca(comboRaca.getSelectedItem().toString());
        a.setSexo(comboSexo.getSelectedItem().toString());
        a.setLote(comboLote.getSelectedItem().toString());
        a.setStatus(comboStatus.getSelectedItem().toString());
        a.setObservacoes(campoObs.getText().trim());
        try { a.setPeso(Double.parseDouble(campoPeso.getText().trim())); } catch (Exception ignored) {}

        // ── Genética (etapa 13) ──────────────────────────────────────────────
        int ip = comboPai.getSelectedIndex(), im = comboMae.getSelectedIndex();
        if (ip >= 1 && ip <= opcoesPai.size()) { a.setPaiId(opcoesPai.get(ip - 1).getId()); a.setPaiNome(null); }
        else if (ip <= 0) { a.setPaiId(null); a.setPaiNome(null); }
        // (índice além da lista = pai de sêmen do jogo: fica como está)
        a.setMaeId(im >= 1 && im <= opcoesMae.size() ? opcoesMae.get(im - 1).getId() : null);
        if (editandoId > 0 && (editandoId == (a.getPaiId() == null ? -1 : a.getPaiId()) || editandoId == (a.getMaeId() == null ? -1 : a.getMaeId()))) {
            JOptionPane.showMessageDialog(this, "O animal não pode ser pai ou mãe dele mesmo.", "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }
        a.setNotaLeite(nota(comboNotaLeite));
        a.setNotaPeso(nota(comboNotaPeso));
        a.setNotaResistencia(nota(comboNotaResist));

        List<Fazenda> fazendas = backend.fazendaService.listarTodas();
        int fIdx = comboFazenda.getSelectedIndex();
        if (fIdx >= 0 && fIdx < fazendas.size()) {
            Fazenda f = fazendas.get(fIdx);
            a.setFazendaId(f.getId());
            a.setFazendaNome(f.getNome());
        }

        String dataStr = campoDataNasc.getText().trim();
        if (!dataStr.isEmpty() && !dataStr.equals("dd/mm/aaaa")) {
            try {
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
                a.setDataNascimento(java.time.LocalDate.parse(dataStr, fmt).atStartOfDay());
            } catch (Exception ignored) {}
        }

        // ── Vínculo do brinco/colar ──────────────────────────────────────────
        int colarIdx = comboColar.getSelectedIndex();
        String novoColarId = null;
        if (colarIdx > 0) {
            List<Colar> disp = backend.colarService.listarDisponiveis();
            if (colarIdx - 1 < disp.size()) {
                novoColarId = disp.get(colarIdx - 1).getId();
            }
        }

        // Se estava editando e tinha um colar anterior diferente, libera o antigo
        String colarAnteriorId = (a.getColar() != null) ? a.getColar().getId() : null;
        if (colarAnteriorId != null && !colarAnteriorId.equals(novoColarId)) {
            backend.colarService.liberarColar(colarAnteriorId);
            a.setColar(null);
        }

        // Define o colar no objeto antes de salvar
        if (novoColarId != null) {
            backend.colarService.buscarPorId(novoColarId).ifPresent(colar -> {
                colar.setDisponivel(false);
                backend.colarService.atualizar(colar);
                a.setColar(colar);
            });
        } else {
            a.setColar(null);
        }
        // ────────────────────────────────────────────────────────────────────────

        if (editandoId > 0) {
            backend.animalService.atualizar(a);
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Editou animal: " + a.getNome());
            JOptionPane.showMessageDialog(this, "Animal " + a.getNome() + " atualizado!", "OK",
                    JOptionPane.INFORMATION_MESSAGE);
        } else {
            backend.animalService.cadastrar(a);
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Cadastrou animal: " + a.getNome());
            JOptionPane.showMessageDialog(this, "Animal " + a.getNome() + " cadastrado!", "OK",
                    JOptionPane.INFORMATION_MESSAGE);
        }

        editandoId = 0;
        recarregarTabela();
        recarregarComboColar();
        limpar();
    }

    private static Integer nota(JComboBox<String> c) {
        int i = c.getSelectedIndex();
        return i >= 1 ? i : null;
    }
    private static void escolherNota(JComboBox<String> c, Integer n) { c.setSelectedIndex(n == null ? 0 : Math.max(1, Math.min(5, n))); }

    /** Pai = machos do cadastro, mãe = fêmeas (vendidos e abatidos também contam na família). */
    private void recarregarPais() {
        if (comboPai == null) return;
        opcoesPai.clear(); opcoesMae.clear();
        comboPai.removeAllItems(); comboMae.removeAllItems();
        comboPai.addItem("Desconhecido"); comboMae.addItem("Desconhecida");
        List<Animal> todos = new java.util.ArrayList<>(backend.animalService.listarTodos());
        todos.sort(java.util.Comparator.comparing(x -> x.getNome() == null ? "" : x.getNome().toLowerCase()));
        for (Animal x : todos) {
            String rot = (x.getNome() != null ? x.getNome() : "#" + x.getId()) + " [" + x.getNumeroBrinco() + "]"
                    + ("Ativo".equalsIgnoreCase(x.getStatus()) ? "" : " · " + x.getStatus());
            boolean macho = x.getSexo() != null && x.getSexo().toUpperCase().startsWith("M");
            if (macho) { opcoesPai.add(x); comboPai.addItem(rot); }
            else { opcoesMae.add(x); comboMae.addItem(rot); }
        }
    }

    private void detalhes() {
        int row = tabela.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecione um animal!", "Aviso", JOptionPane.WARNING_MESSAGE); return; }
        backend.animalService.buscarPorBrinco(tabelaModel.getValueAt(row, 1).toString())
                .ifPresent(a -> new DetalhesAnimalDialog(SwingUtilities.getWindowAncestor(this), a, backend));
    }

    private void editar() {
        int row = tabela.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecione um animal!", "Aviso", JOptionPane.WARNING_MESSAGE); return; }
        backend.animalService.buscarPorBrinco(tabelaModel.getValueAt(row, 1).toString()).ifPresent(a -> {
            // Busca atualizado do banco para garantir colar correto
            Animal atualizado = backend.animalService.buscarPorId(a.getId()).orElse(a);
            editandoId = atualizado.getId();
            campoNome.setText(atualizado.getNome());
            campoBrinco.setText(atualizado.getNumeroBrinco());
            campoPeso.setText(String.valueOf(atualizado.getPeso()));
            campoObs.setText(atualizado.getObservacoes() != null ? atualizado.getObservacoes() : "");
            if (atualizado.getLote()   != null) comboLote.setSelectedItem(atualizado.getLote());
            if (atualizado.getStatus() != null) comboStatus.setSelectedItem(atualizado.getStatus());
            if (atualizado.getRaca()   != null) {
                // raça que não está na lista (ex.: Girolando, Holandesa vindas do jogo): entra na lista para não trocar sem querer
                boolean tem = false;
                for (int i = 0; i < comboRaca.getItemCount(); i++) if (atualizado.getRaca().equals(comboRaca.getItemAt(i))) tem = true;
                if (!tem) comboRaca.addItem(atualizado.getRaca());
                comboRaca.setSelectedItem(atualizado.getRaca());
            }
            if (atualizado.getSexo()   != null) comboSexo.setSelectedItem(atualizado.getSexo());
            // genética (etapa 13)
            recarregarPais();
            comboPai.setSelectedIndex(0);
            comboMae.setSelectedIndex(0);
            for (int i = 0; i < opcoesPai.size(); i++) if (atualizado.getPaiId() != null && opcoesPai.get(i).getId() == atualizado.getPaiId()) comboPai.setSelectedIndex(i + 1);
            for (int i = 0; i < opcoesMae.size(); i++) if (atualizado.getMaeId() != null && opcoesMae.get(i).getId() == atualizado.getMaeId()) comboMae.setSelectedIndex(i + 1);
            if (atualizado.getPaiId() == null && atualizado.getPaiNome() != null) {
                comboPai.addItem(atualizado.getPaiNome());
                comboPai.setSelectedIndex(comboPai.getItemCount() - 1);
            }
            escolherNota(comboNotaLeite, atualizado.getNotaLeite());
            escolherNota(comboNotaPeso, atualizado.getNotaPeso());
            escolherNota(comboNotaResist, atualizado.getNotaResistencia());
            if (atualizado.getDataNascimento() != null)
                campoDataNasc.setText(atualizado.getDataNascimento().toLocalDate()
                        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            // Seleciona o colar atual no combo
            recarregarComboColar();
            if (atualizado.getColar() != null) {
                String colarOpt = atualizado.getColar().getId() + " | " + atualizado.getColar().getBateria() + "%";
                comboColar.addItem(colarOpt); // garante que está na lista mesmo que "em uso"
                comboColar.setSelectedItem(colarOpt);
            } else {
                comboColar.setSelectedIndex(0); // "Sem brinco"
            }
        });
    }

    private void remover() {
        int row = tabela.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Selecione um animal!", "Aviso", JOptionPane.WARNING_MESSAGE); return; }
        String nome = tabelaModel.getValueAt(row, 0).toString();
        if (JOptionPane.showConfirmDialog(this, "Remover " + nome + "?", "Confirmar",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            backend.animalService.buscarPorBrinco(tabelaModel.getValueAt(row, 1).toString())
                    .ifPresent(a -> {
                        backend.animalService.remover(a.getId());
                        LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Removeu: " + a.getNome());
                        tabelaModel.removeRow(row);
                    });
        }
    }

    private void limpar() {
        editandoId = 0;
        campoNome.setText(""); campoBrinco.setText("");
        campoPeso.setText(""); campoObs.setText("");
        campoDataNasc.setText("dd/mm/aaaa");
        if (comboPai != null) {
            recarregarPais();
            comboPai.setSelectedIndex(0);
            comboMae.setSelectedIndex(0);
            comboNotaLeite.setSelectedIndex(0);
            comboNotaPeso.setSelectedIndex(0);
            comboNotaResist.setSelectedIndex(0);
        }
    }

    private void exportarCSV(List<Animal> animais) {
        try {
            String n = "animais_" + System.currentTimeMillis() + ".csv";
            FileWriter fw = new FileWriter(n);
            fw.write("Nome,Brinco,Raca,Lote,Peso,Status\n");
            for (Animal a : animais)
                fw.write(a.getNome()+","+a.getNumeroBrinco()+","+a.getRaca()+","
                        +a.getLote()+","+a.getPeso()+","+a.getStatus()+"\n");
            fw.close();
            JOptionPane.showMessageDialog(this, "CSV salvo: " + n, "OK", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Erro: " + ex.getMessage(), "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportarParaObsidian() {

    int row = tabela.getSelectedRow();

    if (row < 0) {
        JOptionPane.showMessageDialog(
                this,
                "Selecione um animal!",
                "Aviso",
                JOptionPane.WARNING_MESSAGE
        );
        return;
    }

    String brinco = tabelaModel.getValueAt(row, 1).toString();

    backend.animalService.buscarPorBrinco(brinco).ifPresent(a -> {

        ObsidianExportService.exportarAnimal(
                a.getId(),
                a.getNome(),
                a.getStatus()
        );

        JOptionPane.showMessageDialog(
                this,
                "Exportado para Obsidian!",
                "OK",
                JOptionPane.INFORMATION_MESSAGE
        );
    });
  }

    // ─── Helpers: lotes dinâmicos ─────────────────────────────────────────────

    /**
     * Monta um JComboBox com os nomes dos lotes ativos da fazenda informada.
     * Se a fazenda for nula ou não tiver lotes, mostra "Sem lotes cadastrados".
     */
    private JComboBox<String> carregarComboLotes(Fazenda fazenda) {
        JComboBox<String> combo = new JComboBox<>();
        atualizarComboLotes(combo, fazenda);
        return combo;
    }

    /** Atualiza o conteúdo de um combo de lotes conforme a fazenda selecionada. */
    private void atualizarComboLotes(JComboBox<String> combo, Fazenda fazenda) {
        combo.removeAllItems();
        List<Lote> lotes = fazenda != null
                ? backend.loteService.listarAtivosPorFazenda(fazenda.getId())
                : backend.loteService.listarAtivos();
        if (lotes.isEmpty()) {
            combo.addItem("Sem lotes cadastrados");
        } else {
            for (Lote l : lotes) {
                combo.addItem(l.getNome());
            }
        }
    }

    /**
     * Monta o combo de filtro de lotes (começa com "Todos" e depois os lotes
     * da fazenda ativa, ou todos os lotes se não houver fazenda selecionada).
     */
    private JComboBox<String> construirComboFiltroLotes() {
        JComboBox<String> combo = new JComboBox<>();
        combo.addItem("Todos");
        Fazenda fa = backend.getFazendaAtiva();
        List<Lote> lotes = fa != null
                ? backend.loteService.listarAtivosPorFazenda(fa.getId())
                : backend.loteService.listarAtivos();
        for (Lote l : lotes) {
            combo.addItem(l.getNome());
        }
        return combo;
    }
}
