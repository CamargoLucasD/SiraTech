package frontend;

import backend.*;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.awt.event.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;

public class DashboardScreen extends JPanel {

    private final Backend    backend;
    private final MainFrame  mainFrame;
    private StatCard         scAnimais, scArea, scAlertas, scColares;
    private DefaultTableModel modelAnimais;
    private MapaPanel        mapaPanel;
    private JLabel           lblTitulo;
    private Graficos.Rosca   graficoStatus;
    private Graficos.Barras  graficoAlertas;

    // ── helper de ícone ──────────────────────────────────────────────────────
    private static FlatSVGIcon ico(String name, int size) {
        return new FlatSVGIcon("icons/" + name + ".svg", size, size);
    }

    public DashboardScreen(MainFrame frame, Backend backend) {
        this.mainFrame = frame;
        this.backend   = backend;
        setBackground(Tema.BG);
        setLayout(new BorderLayout());
        add(new NavBar(frame, backend, 0), BorderLayout.NORTH);
        add(criarConteudo(), BorderLayout.CENTER);
    }

    private JPanel criarConteudo() {
        JPanel c = new JPanel(new BorderLayout(0, 10));
        c.setBackground(Tema.BG);
        c.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        // ── Header ──────────────────────────────────────────────────────────
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Tema.BG);
        Fazenda fa = backend.getFazendaAtiva();
        String nomeFaz = fa != null ? " — " + fa.getNome() : " — TODAS AS FAZENDAS";

        lblTitulo = Tema.criarLabel("PAINEL DE CONTROLE" + nomeFaz, Tema.F_TITLE, Tema.GREENL);
        lblTitulo.setIcon(ico("zap", 20));
        lblTitulo.setIconTextGap(8);
        header.add(lblTitulo, BorderLayout.WEST);

        JPanel headerR = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        headerR.setBackground(Tema.BG);
        JLabel data = Tema.criarLabel(
                new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date()),
                Tema.F_SMALL, Tema.TEXT3);

        JButton btnRefresh = Tema.criarBotaoRefresh();
        btnRefresh.setIcon(ico("refresh-cw", 16));
        btnRefresh.addActionListener(e -> {
            atualizarDados();
            data.setText(new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date()));
        });
        headerR.add(data);
        headerR.add(btnRefresh);
        header.add(headerR, BorderLayout.EAST);

        // ── StatCards ───────────────────────────────────────────────────────
        JPanel stats = new JPanel(new GridLayout(1, 4, 10, 0));
        stats.setBackground(Tema.BG);
        stats.setPreferredSize(new Dimension(0, 112));

        scAnimais = new StatCard("ANIMAIS ATIVOS",  String.valueOf(totalAnimaisFazenda()),  Tema.GREENL, "cadastrados", "users");
        scArea    = new StatCard("FAZENDAS / LOTES", fazendaAreaLabel(),                    new Color(250, 200, 70), "fazendas/lotes", "map-pin");
        scAlertas = new StatCard("ALERTAS",         String.valueOf(totalAlertasFazenda()),  new Color(240, 70, 70), "pendentes", "alert-triangle");
        scColares = new StatCard("BRINCOS ATIVOS",  String.valueOf(totalColaresAtivosFA()), Tema.CYAN,   "conectados", "radio");

        scAnimais.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        scAnimais.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { mainFrame.navegarPara(1); } });
        scArea.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        scArea.addMouseListener(new MouseAdapter()    { public void mouseClicked(MouseEvent e) { mainFrame.navegarPara(3); } });
        scColares.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        scColares.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { mainFrame.navegarPara(2); } });
        scAlertas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        scAlertas.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { mainFrame.navegarPara(4); } });

        stats.add(scAnimais); stats.add(scArea); stats.add(scAlertas); stats.add(scColares);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setBackground(Tema.BG);
        top.add(header, BorderLayout.NORTH);
        top.add(stats,  BorderLayout.CENTER);
        c.add(top, BorderLayout.NORTH);

        // ── Grade: mapa + lista animais ─────────────────────────────────────
        JPanel grade = new JPanel(new GridBagLayout());
        grade.setBackground(Tema.BG);
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1;

        // Card mapa
        JPanel cardMapa = Tema.criarCard();
        cardMapa.setLayout(new BorderLayout(0, 6));

        JLabel lblMapa = Tema.criarLabel("MAPA", Tema.F_LABEL, Tema.TEXT3);
        lblMapa.setIcon(ico("zap", 14));
        lblMapa.setIconTextGap(6);
        cardMapa.add(lblMapa, BorderLayout.NORTH);

        mapaPanel = new MapaPanel(backend, animaisDaFazenda());
        // Clique numa vaca do mapa abre a ficha dela (busca por trás, sem travar)
        mapaPanel.setOnFichaAnimal(id -> Fundo.carregar(
                () -> backend.animalService.buscarPorId(id),
                animal -> animal.ifPresent(an -> new DetalhesAnimalDialog(
                        SwingUtilities.getWindowAncestor(DashboardScreen.this), an, backend))));

        // Clique numa fazenda na visão do mundo → ela vira a fazenda ativa (igual à tela de escolha)
        mapaPanel.setOnTrocarFazenda(f -> {
            backend.authService.setFazendaAtiva(f);
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Selecionou fazenda pelo mapa: " + f.getNome());
            mainFrame.onFazendaTrocada();
        });

        // ── Ativa modo ao vivo se houver fazenda ativa ───────────────────────
        Fazenda fazendaAtiva = backend.getFazendaAtiva();
        if (fazendaAtiva == null) {
             fazendaAtiva = backend.fazendaService.getFazendaPrincipal();
        }
        if (fazendaAtiva != null) {
            mapaPanel.iniciarModoAoVivo(backend.rastreamentoService, fazendaAtiva);
        } else {
            System.out.println("[Dashboard] Nenhuma fazenda encontrada — modo ao vivo desativado.");
        }

        cardMapa.add(mapaPanel, BorderLayout.CENTER);

        JPanel leg = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        leg.setBackground(Tema.CARD);
        leg.add(Tema.criarLabel("● DENTRO",   Tema.F_SMALL, Tema.GREEN3));
        leg.add(Tema.criarLabel("● FORA",     Tema.F_SMALL, Tema.RED));
        leg.add(Tema.criarLabel("◌ GEOFENCE", Tema.F_SMALL, Tema.CYAN));
        leg.add(Tema.criarLabel("— TRILHA",   Tema.F_SMALL, new Color(200, 80, 80)));
        leg.setOpaque(false);
        cardMapa.add(leg, BorderLayout.SOUTH);
        gc.gridx = 0; gc.weightx = 0.55; gc.insets = new Insets(0, 0, 0, 6);
        grade.add(cardMapa, gc);

        // Coluna da direita: gráficos em cima, tabela embaixo
        JPanel direita = new JPanel(new GridBagLayout());
        direita.setOpaque(false);
        GridBagConstraints gd = new GridBagConstraints();
        gd.fill = GridBagConstraints.BOTH;
        gd.gridx = 0; gd.weightx = 1;

        JPanel linhaGraficos = new JPanel(new GridLayout(1, 2, 12, 0));
        linhaGraficos.setOpaque(false);
        JPanel cardRosca = Tema.criarCard();
        cardRosca.setLayout(new BorderLayout());
        graficoStatus = new Graficos.Rosca("REBANHO POR SITUAÇÃO", "animais");
        cardRosca.add(graficoStatus);
        JPanel cardBarras = Tema.criarCard();
        cardBarras.setLayout(new BorderLayout());
        graficoAlertas = new Graficos.Barras("ALERTAS NOS ÚLTIMOS 14 DIAS", new Color(240, 90, 70));
        cardBarras.add(graficoAlertas);
        linhaGraficos.add(cardRosca);
        linhaGraficos.add(cardBarras);
        gd.gridy = 0; gd.weighty = 0.45; gd.insets = new Insets(0, 0, 12, 0);
        direita.add(linhaGraficos, gd);
        carregarGraficos();

        // Card lista de animais
        JPanel cardLista = Tema.criarCard();
        cardLista.setLayout(new BorderLayout(0, 6));

        JPanel topoLista = new JPanel(new BorderLayout());
        topoLista.setBackground(Tema.CARD);

        JLabel lblAnimais = Tema.criarLabel("ANIMAIS MONITORADOS", Tema.F_LABEL, Tema.TEXT3);
        lblAnimais.setIcon(ico("users", 14));
        lblAnimais.setIconTextGap(6);
        topoLista.add(lblAnimais, BorderLayout.WEST);
        topoLista.add(Tema.criarLabel("2× → detalhes", Tema.F_SMALL, Tema.TEXT3), BorderLayout.EAST);
        cardLista.add(topoLista, BorderLayout.NORTH);

        String[] cols = {"NOME", "BRINCO", "RAÇA", "LOTE", "STATUS"};
        modelAnimais = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        carregarTabelaAnimais();
        JTable tabela = Tema.criarTabela(modelAnimais);

        tabela.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = tabela.getSelectedRow();
                    if (row < 0) return;
                    backend.animalService.buscarPorBrinco(modelAnimais.getValueAt(row, 1).toString())
                            .ifPresent(a -> new DetalhesAnimalDialog(
                                    SwingUtilities.getWindowAncestor(DashboardScreen.this), a, backend));
                }
            }
        });
        topoLista.setOpaque(false);
        cardLista.add(Tema.criarScroll(tabela), BorderLayout.CENTER);
        gd.gridy = 1; gd.weighty = 0.55; gd.insets = new Insets(0, 0, 0, 0);
        direita.add(cardLista, gd);
        gc.gridx = 1; gc.weightx = 0.45; gc.insets = new Insets(0, 6, 0, 0);
        grade.add(direita, gc);
        c.add(grade, BorderLayout.CENTER);

        // Timer de auto-refresh
        new javax.swing.Timer(30000, e -> {
            if (!isShowing()) return;
            Fundo.executar(() -> {
                Aquecimento.para(MainFrame.TELA_DASHBOARD, backend);
                SwingUtilities.invokeLater(this::atualizarDados);
            });
        }).start();
        return c;
    }

    // ── lógica original — não alterada ──────────────────────────────────────

    private List<Animal> animaisDaFazenda() {
        Fazenda fa = backend.getFazendaAtiva();
        return fa != null
                ? backend.animalService.listarPorFazenda(fa.getId())
                : backend.animalService.listarTodos();
    }

    private long totalAnimaisFazenda() {
        return animaisDaFazenda().stream()
                .filter(a -> "Ativo".equals(a.getStatus()))
                .count();
    }

    private long totalAlertasFazenda() {
        Fazenda fa = backend.getFazendaAtiva();
        if (fa == null) return backend.totalAlertas();
        return backend.alertaService.listarAtivos().stream()
                .filter(al -> al.getAnimal() != null
                        && al.getAnimal().getFazendaId() != null
                        && fa.getId() == al.getAnimal().getFazendaId())
                .count();
    }

    private long totalColaresAtivosFA() {
        Fazenda fa = backend.getFazendaAtiva();
        if (fa == null) return backend.totalColaresAtivos();
        return animaisDaFazenda().stream()
                .filter(a -> a.getColar() != null)
                .count();
    }

    public void atualizarDados() {
        scAnimais.atualizar(String.valueOf(totalAnimaisFazenda()));
        scArea.atualizar(fazendaAreaLabel());
        scAlertas.atualizar(String.valueOf(totalAlertasFazenda()));
        scColares.atualizar(String.valueOf(totalColaresAtivosFA()));
        carregarTabelaAnimais();
        carregarGraficos();
        // Atualiza título com a fazenda atual
        Fazenda fa = backend.getFazendaAtiva();
        String nomeFaz = fa != null ? " — " + fa.getNome() : " — TODAS AS FAZENDAS";
        if (lblTitulo != null) lblTitulo.setText("PAINEL DE CONTROLE" + nomeFaz);
        // Só atualiza no modo estático — no modo ao vivo o MapaPanel se atualiza sozinho
        if (mapaPanel != null && !mapaPanel.isModoAoVivo())
            mapaPanel.atualizarAnimais(animaisDaFazenda());
    }

    /**
     * Chamado pelo MainFrame quando o usuário troca de fazenda.
     * Atualiza cards, tabela, título e reinicia o mapa com a nova fazenda.
     */
    public void onFazendaTrocada() {
        atualizarDados();
        if (mapaPanel != null) {
            Fazenda novaFazenda = backend.getFazendaAtiva();
            if (novaFazenda == null)
                novaFazenda = backend.fazendaService.getFazendaPrincipal();
            mapaPanel.trocarFazenda(backend.rastreamentoService, novaFazenda);
        }
    }

    private void carregarTabelaAnimais() {
        if (modelAnimais == null) return;
        modelAnimais.setRowCount(0);
        for (Animal a : animaisDaFazenda())
            modelAnimais.addRow(new Object[]{
                    a.getNome(), a.getNumeroBrinco(), a.getRaca(), a.getLote(), a.getStatus()});
    }

    /** Preenche os gráficos: rebanho por situação e alertas por dia. */
    private void carregarGraficos() {
        if (graficoStatus == null || graficoAlertas == null) return;
        try {
            java.util.Map<String, Integer> porStatus = new java.util.LinkedHashMap<>();
            for (Animal a : animaisDaFazenda()) {
                String st = a.getStatus() == null || a.getStatus().isBlank() ? "Sem status" : a.getStatus();
                porStatus.merge(st, 1, Integer::sum);
            }
            Color[] extra = {Tema.CYAN, Tema.PURPLE, Tema.BLUE, new Color(200, 200, 200)};
            java.util.List<Graficos.Fatia> fatias = new java.util.ArrayList<>();
            int k = 0;
            for (java.util.Map.Entry<String, Integer> e : porStatus.entrySet()) {
                String st = e.getKey().toLowerCase();
                Color c = st.contains("ativo") ? new Color(72, 210, 90)
                        : st.contains("vendid") ? new Color(250, 190, 60)
                        : st.contains("abatid") ? new Color(230, 90, 80)
                        : extra[k++ % extra.length];
                fatias.add(new Graficos.Fatia(e.getKey(), e.getValue(), c));
            }
            graficoStatus.setDados(fatias);

            Fazenda fa = backend.getFazendaAtiva();
            java.util.List<Alerta> alertas = fa != null
                    ? backend.alertaService.listarTodosPorFazenda(fa.getId())
                    : backend.alertaService.listarTodos();
            int dias = 14;
            java.time.LocalDate hoje = java.time.LocalDate.now();
            double[] valores = new double[dias];
            String[] rotulos = new String[dias];
            java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM");
            for (int i = 0; i < dias; i++) rotulos[i] = hoje.minusDays(dias - 1 - i).format(fmt);
            for (Alerta al : alertas) {
                if (al.getDataHora() == null) continue;
                long atras = java.time.temporal.ChronoUnit.DAYS.between(al.getDataHora().toLocalDate(), hoje);
                if (atras >= 0 && atras < dias) valores[(int) (dias - 1 - atras)]++;
            }
            graficoAlertas.setDados(rotulos, valores);
        } catch (Exception ex) {
            System.err.println("[Dashboard] Erro ao montar gráficos: " + ex.getMessage());
        }
    }

    private String fazendaAreaLabel() {
        Fazenda fa = backend.getFazendaAtiva();
        if (fa != null) {
            long lotes = fa.getLotes() != null ? fa.getLotes().size() : 0;
            return "1/" + lotes;
        }
        long faz   = backend.fazendaService.listarTodas().size();
        long lotes = backend.fazendaService.listarTodas().stream()
                .mapToLong(f -> f.getLotes() != null ? f.getLotes().size() : 0).sum();
        return faz + "/" + lotes;
    }

    private DefaultTableCellRenderer statusRenderer() {
        return new Tema.RendererStatus();
    }
}
