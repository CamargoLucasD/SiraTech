package frontend;

import backend.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.geom.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/**
 * JogoScreen — o sistema como "escritório" do jogo da fazenda.
 *
 * Mostra o que o simulador gravou (moedas, nível, hortas, leite, celeiro, missões) e manda
 * ordens para as fazendas (regar, colher, plantar, leite, cocho, buscar fugidas, vender).
 * O simulador procura ordens a cada 4 s; esta tela se atualiza sozinha a cada 4 s.
 */
public class JogoScreen extends JPanel {

    private static final Color OURO = new Color(255, 206, 64);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");

    private final Backend backend;
    private final MainFrame mainFrame;

    private StatCard cardMoedas, cardNivel, cardMissoes, cardSimulador;
    private final JLabel lblSimulador = new JLabel(" ");
    private final JLabel lblFazendeiro = new JLabel(" ");
    private final JLabel lblFazendeiroSub = new JLabel(" ");
    private static final java.util.prefs.Preferences PREFS = java.util.prefs.Preferences.userRoot().node("siratech/jogo");
    private final JComboBox<String> comboModo = new JComboBox<>(new String[]{
        "O peão faz sozinho, na hora", "Vira tarefa para o fazendeiro (você anda até lá no simulador)"});
    private final JPanel gradeFazendas = new JPanel(new GridLayout(0, 2, 14, 14));
    private final Map<Integer, CartaoFazenda> cartoes = new LinkedHashMap<>();
    private final JPanel listaCeleiro = new JPanel();
    private final JPanel listaMissoes = new JPanel();
    private final JLabel lblValorCeleiro = new JLabel();
    private DefaultTableModel modelOrdens;
    private JTable tabelaOrdens;
    private final List<JogoOrdem> ordens = new ArrayList<>();

    private JogoEstado estado = new JogoEstado();
    private boolean buscando = false;

    public JogoScreen(MainFrame frame, Backend backend) {
        this.mainFrame = frame;
        this.backend = backend;
        setBackground(Tema.BG);
        setLayout(new BorderLayout());
        add(new NavBar(frame, backend, MainFrame.TELA_JOGO), BorderLayout.NORTH);
        add(criarConteudo(), BorderLayout.CENTER);

        // Atualiza sozinha enquanto estiver aberta
        new javax.swing.Timer(4000, e -> { if (isShowing()) atualizarDados(); }).start();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Montagem
    // ══════════════════════════════════════════════════════════════════════════

    private JComponent criarConteudo() {
        JPanel p = new JPanel();
        p.setBackground(Tema.BG);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(16, 20, 20, 20));

        // Título
        JPanel topo = new JPanel(new BorderLayout());
        topo.setOpaque(false);
        JPanel titulos = new JPanel(new GridLayout(2, 1));
        titulos.setOpaque(false);
        titulos.add(Tema.criarLabel("ESCRITÓRIO DA FAZENDA", new Font("Segoe UI", Font.BOLD, 18), Tema.TEXT));
        titulos.add(Tema.criarLabel("Acompanhe o jogo do simulador e mande ordens para as fazendas. As ordens chegam no simulador em poucos segundos.",
            Tema.F_BODY, Tema.TEXT3));
        topo.add(titulos, BorderLayout.WEST);
        lblSimulador.setFont(Tema.F_LABEL);
        topo.add(lblSimulador, BorderLayout.EAST);
        alinhar(p, topo);
        p.add(Box.createVerticalStrut(14));

        // Placar
        JPanel placar = new JPanel(new GridLayout(1, 4, 14, 0));
        placar.setOpaque(false);
        cardMoedas    = new StatCard("MOEDAS", "0", OURO, "dinheiro do jogo", "dollar-sign");
        cardNivel     = new StatCard("NÍVEL", "1", new Color(170, 130, 255), "0/100 XP", "trending-up");
        cardMissoes   = new StatCard("MISSÕES DO DIA", "0/3", Tema.GREEN3, "trocam à meia-noite", "check-circle");
        cardSimulador = new StatCard("SIMULADOR", "—", Tema.CYAN, "sem dados ainda", "activity");
        placar.add(cardMoedas); placar.add(cardNivel); placar.add(cardMissoes); placar.add(cardSimulador);
        placar.setPreferredSize(new Dimension(0, 112));
        alinhar(p, placar);
        p.add(Box.createVerticalStrut(18));

        // Fazendeiro (personagem) + quem cumpre as ordens
        alinhar(p, faixaFazendeiro());
        p.add(Box.createVerticalStrut(14));
        alinhar(p, cartaoClima());   // etapa 15
        p.add(Box.createVerticalStrut(18));

        // Fazendas
        alinhar(p, secao("FAZENDAS", "horta, leite e cocho de cada fazenda — os botões mandam a ordem (para o peão ou para o fazendeiro, como escolhido acima)"));
        p.add(Box.createVerticalStrut(8));
        gradeFazendas.setOpaque(false);
        alinhar(p, gradeFazendas);
        p.add(Box.createVerticalStrut(18));

        // Celeiro + missões
        JPanel meio = new JPanel(new GridLayout(1, 2, 14, 0));
        meio.setOpaque(false);
        meio.add(cartaoCeleiro());
        meio.add(cartaoMissoes());
        alinhar(p, meio);
        p.add(Box.createVerticalStrut(18));

        // Ordens
        alinhar(p, secao("ORDENS ENVIADAS", "as 30 mais recentes"));
        p.add(Box.createVerticalStrut(8));
        alinhar(p, tabelaDeOrdens());

        JScrollPane sc = new JScrollPane(p);
        sc.setBorder(null);
        sc.getViewport().setBackground(Tema.BG);
        sc.getVerticalScrollBar().setUnitIncrement(18);
        return sc;
    }

    private static void alinhar(JPanel pai, JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        if (!(c instanceof JScrollPane)) c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height > 0 ? Integer.MAX_VALUE : 0));
        pai.add(c);
    }

    private static JComponent secao(String titulo, String sub) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        p.setOpaque(false);
        p.add(Tema.criarLabel(titulo, Tema.F_H2, Tema.GREENL));
        p.add(Tema.criarLabel(sub, Tema.F_SMALL, Tema.TEXT3));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        return p;
    }

    private JComponent faixaFazendeiro() {
        Tema.Cartao c = new Tema.Cartao(new Color(255, 214, 70));
        c.setLayout(new BorderLayout(16, 0));
        c.setBorder(new EmptyBorder(12, 16, 12, 16));
        JPanel esq = new JPanel(new GridLayout(2, 1, 0, 2));
        esq.setOpaque(false);
        JPanel l1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        l1.setOpaque(false);
        l1.add(Tema.criarLabel("FAZENDEIRO", Tema.F_H2, new Color(255, 214, 70)));
        lblFazendeiro.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblFazendeiro.setForeground(Tema.TEXT);
        l1.add(lblFazendeiro);
        esq.add(l1);
        lblFazendeiroSub.setFont(Tema.F_SMALL);
        lblFazendeiroSub.setForeground(Tema.TEXT3);
        esq.add(lblFazendeiroSub);
        c.add(esq, BorderLayout.CENTER);

        JPanel dir = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        dir.setOpaque(false);
        dir.add(Tema.criarLabel("Quem cumpre as ordens:", Tema.F_LABEL, Tema.TEXT2));
        comboModo.setSelectedIndex(JogoOrdem.TAREFA.equals(PREFS.get("modo", JogoOrdem.AUTOMATICO)) ? 1 : 0);
        comboModo.addActionListener(e -> PREFS.put("modo", modoEscolhido()));
        comboModo.setToolTipText("Tarefa: a ordem aparece no simulador com uma seta; você leva o fazendeiro até lá e aperta E.");
        dir.add(comboModo);
        c.add(dir, BorderLayout.EAST);
        return c;
    }

    // ── Etapa 15: clima da fazenda (o que o simulador gravou) ──────────────────
    private final JPanel listaClima = new JPanel();
    private JComponent cartaoClima() {
        Tema.Cartao c = new Tema.Cartao(new Color(110, 170, 240));
        c.setLayout(new BorderLayout(0, 6));
        c.setBorder(new EmptyBorder(12, 16, 12, 16));
        JPanel cab = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        cab.setOpaque(false);
        JLabel tit = Tema.criarLabel("CLIMA DA FAZENDA", Tema.F_H2, new Color(130, 185, 245));
        tit.setPreferredSize(new Dimension(tit.getPreferredSize().width + 12, tit.getPreferredSize().height));
        cab.add(tit);
        cab.add(Tema.criarLabel("previsão da Defesa Civil, proteções e seguro rural (dias do jogo)", Tema.F_SMALL, Tema.TEXT3));
        c.add(cab, BorderLayout.NORTH);
        listaClima.setOpaque(false);
        listaClima.setLayout(new GridLayout(0, 1, 0, 3));
        c.add(listaClima, BorderLayout.CENTER);
        return c;
    }
    private void mostrarClima(JogoEstado e) {
        listaClima.removeAll();
        if (e.clima.isEmpty()) listaClima.add(Tema.criarLabel("O simulador ainda não gravou o clima — abra o jogo e durma uma noite.", Tema.F_BODY, Tema.TEXT3));
        for (String l : e.clima) {
            boolean alerta = l.startsWith("Defesa Civil:") && !l.contains("nenhum evento");
            boolean hoje = l.startsWith("Hoje");
            JLabel lb = Tema.criarLabel((alerta ? "ATENÇÃO — " : "") + l, hoje ? new Font("Segoe UI", Font.BOLD, 14) : Tema.F_BODY,
                alerta ? Tema.AMBER : hoje ? Tema.TEXT : Tema.TEXT2);
            listaClima.add(lb);
        }
        listaClima.revalidate();
        listaClima.repaint();
    }

    private String modoEscolhido() { return comboModo.getSelectedIndex() == 1 ? JogoOrdem.TAREFA : JogoOrdem.AUTOMATICO; }

    private JComponent cartaoCeleiro() {
        Tema.Cartao c = new Tema.Cartao(OURO);
        c.setLayout(new BorderLayout(0, 8));
        c.setBorder(new EmptyBorder(14, 16, 16, 16));
        JPanel cab = new JPanel(new BorderLayout());
        cab.setOpaque(false);
        cab.add(Tema.criarLabel("CELEIRO", Tema.F_H2, OURO), BorderLayout.WEST);
        lblValorCeleiro.setFont(Tema.F_SMALL);
        lblValorCeleiro.setForeground(Tema.TEXT3);
        cab.add(lblValorCeleiro, BorderLayout.EAST);
        c.add(cab, BorderLayout.NORTH);
        listaCeleiro.setOpaque(false);
        listaCeleiro.setLayout(new BoxLayout(listaCeleiro, BoxLayout.Y_AXIS));
        c.add(listaCeleiro, BorderLayout.CENTER);
        JButton vender = Tema.criarBotaoPrimario("Vender leite e colheita no Mercado");
        vender.addActionListener(e -> enviar(null, null, JogoOrdem.VENDER_CELEIRO, null));
        JPanel rod = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        rod.setOpaque(false);
        rod.add(vender);
        c.add(rod, BorderLayout.SOUTH);
        return c;
    }

    private JComponent cartaoMissoes() {
        Tema.Cartao c = new Tema.Cartao(Tema.GREEN3);
        c.setLayout(new BorderLayout(0, 8));
        c.setBorder(new EmptyBorder(14, 16, 16, 16));
        c.add(Tema.criarLabel("MISSÕES DO DIA", Tema.F_H2, Tema.GREENL), BorderLayout.NORTH);
        listaMissoes.setOpaque(false);
        listaMissoes.setLayout(new BoxLayout(listaMissoes, BoxLayout.Y_AXIS));
        c.add(listaMissoes, BorderLayout.CENTER);
        JLabel dica = Tema.criarLabel("O prêmio é pego no simulador (botão \"Pegar!\" no mapa).", Tema.F_SMALL, Tema.TEXT3);
        c.add(dica, BorderLayout.SOUTH);
        return c;
    }

    private JComponent tabelaDeOrdens() {
        modelOrdens = new DefaultTableModel(new String[]{"HORA", "FAZENDA", "ORDEM", "QUEM", "SITUAÇÃO", "RESULTADO"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabelaOrdens = Tema.criarTabela(modelOrdens);
        int[] larg = {110, 150, 230, 90, 110, 330};
        for (int i = 0; i < larg.length; i++) tabelaOrdens.getColumnModel().getColumn(i).setPreferredWidth(larg[i]);
        JScrollPane sc = Tema.criarScroll(tabelaOrdens);
        sc.setPreferredSize(new Dimension(0, 260));

        JButton cancelar = Tema.criarBotaoSecundario("Cancelar ordem pendente");
        cancelar.addActionListener(e -> cancelarSelecionada());
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        botoes.setOpaque(false);
        botoes.add(cancelar);

        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.add(sc, BorderLayout.CENTER);
        p.add(botoes, BorderLayout.SOUTH);
        p.setPreferredSize(new Dimension(0, 310));
        return p;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Dados
    // ══════════════════════════════════════════════════════════════════════════

    private record Dados(JogoEstado estado, List<JogoOrdem> ordens, List<Fazenda> fazendas, Map<Integer, Integer> animais) {}

    public void atualizarDados() {
        if (buscando) return;
        buscando = true;
        Fundo.carregar(() -> {
            List<Fazenda> fs = backend.fazendaService.listarTodas();
            Map<Integer, Integer> animais = new HashMap<>();
            for (Fazenda f : fs) animais.put(f.getId(), backend.animalService.totalAnimaisPorFazenda(f.getId()));
            return new Dados(backend.jogoService.lerEstado(), backend.jogoService.ultimasOrdens(30), fs, animais);
        }, d -> {
            buscando = false;
            mostrar(d);
        });
    }

    private void mostrar(Dados d) {
        estado = d.estado();
        JogoEstado e = estado;

        // Placar
        cardMoedas.atualizar(String.valueOf(e.moedas));
        int n = e.nivel();
        cardNivel.atualizar(String.valueOf(n));
        cardNivel.setSub((e.xp - JogoEstado.xpDoNivel(n)) + "/" + (JogoEstado.xpDoNivel(n + 1) - JogoEstado.xpDoNivel(n)) + " XP para o nível " + (n + 1));
        long feitas = e.missoes.stream().filter(JogoEstado.Missao::completa).count();
        cardMissoes.atualizar(feitas + "/" + Math.max(3, e.missoes.size()));
        if (!e.existe) {
            cardSimulador.atualizar("NOVO");
            cardSimulador.setSub("abra o simulador para começar");
        } else {
            cardSimulador.atualizar(e.aoVivo() ? "AO VIVO" : "PARADO");
            cardSimulador.setSub("gravou " + haQuanto(e.atualizadoEm));
        }
        lblSimulador.setText(e.aoVivo() ? "●  simulador aberto — ordens chegam em segundos"
            : "●  simulador fechado — as ordens esperam até ele abrir");
        lblSimulador.setForeground(e.aoVivo() ? Tema.GREEN3 : Tema.AMBER);

        // Fazendeiro
        if (Double.isNaN(e.jogadorX)) {
            lblFazendeiro.setText("ainda não entrou no mundo");
            lblFazendeiroSub.setText("abra o simulador e ande com WASD ou as setas");
        } else {
            String lugar = e.jogadorLugar == null || e.jogadorLugar.isBlank() ? "Estrada" : e.jogadorLugar;
            lblFazendeiro.setText(("Estrada".equals(lugar) ? "na estrada" : "em " + lugar));
            long tarefas = d.ordens().stream().filter(o -> JogoOrdem.EM_ANDAMENTO.equals(o.getStatus())).count();
            lblFazendeiroSub.setText((e.aoVivo() ? "agora · aparece no mapa do Dashboard" : "última posição, " + haQuanto(e.atualizadoEm))
                + (tarefas > 0 ? "  ·  " + tarefas + " tarefa" + (tarefas > 1 ? "s" : "") + " em andamento" : ""));
        }

        mostrarClima(e);   // etapa 15

        // Fazendas (os cartões nascem uma vez; depois só se atualizam)
        Set<Integer> ids = new HashSet<>();
        for (Fazenda f : d.fazendas()) {
            ids.add(f.getId());
            CartaoFazenda c = cartoes.get(f.getId());
            if (c == null) {
                c = new CartaoFazenda(f);
                cartoes.put(f.getId(), c);
                gradeFazendas.add(c);
            }
            c.atualizar(e.horta(f.getId()), d.animais().getOrDefault(f.getId(), 0));
        }
        cartoes.keySet().removeIf(id -> {
            if (ids.contains(id)) return false;
            gradeFazendas.remove(cartoes.get(id));
            return true;
        });

        // Celeiro
        listaCeleiro.removeAll();
        long valor = 0;
        for (Map.Entry<String, Integer> it : e.celeiro.entrySet()) {
            String item = it.getKey();
            String preco = "";
            if (JogoEstado.vende(item)) {
                int p = JogoEstado.precoHoje(item);
                valor += (long) p * it.getValue();
                preco = p + " moedas cada hoje";
            }
            listaCeleiro.add(linhaItem(JogoEstado.nomeItem(item), "× " + it.getValue(), preco));
        }
        if (e.celeiro.isEmpty()) listaCeleiro.add(Tema.criarLabel("Celeiro vazio.", Tema.F_BODY, Tema.TEXT3));
        lblValorCeleiro.setText(valor > 0 ? "vale ~" + valor + " moedas no Mercado hoje" : "");

        // Missões
        listaMissoes.removeAll();
        if (e.missoes.isEmpty()) listaMissoes.add(Tema.criarLabel("As missões de hoje aparecem quando o simulador abrir.", Tema.F_BODY, Tema.TEXT3));
        for (JogoEstado.Missao m : e.missoes) listaMissoes.add(new LinhaMissao(m));

        // Ordens (mantém a linha escolhida)
        int selecionada = tabelaOrdens.getSelectedRow() >= 0 && tabelaOrdens.getSelectedRow() < ordens.size()
            ? ordens.get(tabelaOrdens.getSelectedRow()).getId() : -1;
        ordens.clear();
        ordens.addAll(d.ordens());
        modelOrdens.setRowCount(0);
        for (JogoOrdem o : ordens) {
            modelOrdens.addRow(new Object[]{
                o.getCriadoEm() != null ? o.getCriadoEm().format(HORA) : "",
                o.getFazendaNome() != null ? o.getFazendaNome() : "Todas",
                o.descricao(),
                o.getUsuario() != null ? o.getUsuario() : "",
                o.getStatus(),
                o.getResultado() != null ? o.getResultado()
                    : JogoOrdem.EM_ANDAMENTO.equals(o.getStatus()) ? "o fazendeiro vai até lá fazer"
                    : JogoOrdem.PENDENTE.equals(o.getStatus()) ? (e.aoVivo() ? "a caminho…" : "esperando o simulador abrir") : ""
            });
        }
        for (int i = 0; i < ordens.size(); i++) if (ordens.get(i).getId() == selecionada) tabelaOrdens.setRowSelectionInterval(i, i);

        revalidate();
        repaint();
    }

    private static String haQuanto(LocalDateTime t) {
        if (t == null) return "nunca";
        long s = Math.max(0, Duration.between(t, LocalDateTime.now()).getSeconds());
        if (s < 60) return "há " + s + " s";
        if (s < 3600) return "há " + s / 60 + " min";
        if (s < 86400) return "há " + s / 3600 + " h";
        return "em " + t.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"));
    }

    private static JComponent linhaItem(String nome, String qtd, String preco) {
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(3, 0, 3, 0));
        JLabel n = Tema.criarLabel(nome + "   " + qtd, Tema.F_BODY, Tema.TEXT);
        p.add(n, BorderLayout.WEST);
        p.add(Tema.criarLabel(preco, Tema.F_SMALL, Tema.TEXT3), BorderLayout.EAST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Ordens
    // ══════════════════════════════════════════════════════════════════════════

    private void enviar(Fazenda f, String nomeExtra, String tipo, String parametro) {
        String usuario = backend.authService.getUsuarioLogado();
        Integer fid = f != null ? f.getId() : null;
        String fnome = f != null ? f.getNome() : null;
        String modo = modoEscolhido();
        Fundo.carregar(() -> backend.jogoService.enviar(fid, fnome, tipo, parametro, usuario, modo), o -> {
            if (o == null) {
                JOptionPane.showMessageDialog(this, "Não foi possível enviar a ordem (sem conexão com o banco?).",
                    "Jogo", JOptionPane.WARNING_MESSAGE);
                return;
            }
            LogAtividades.registrar(usuario, "Ordem para o jogo: " + o.descricao() + (fnome != null ? " — " + fnome : ""));
            mainFrame.mostrarAviso(o.isTarefa() ? "TAREFA ENVIADA" : "ORDEM ENVIADA", o.descricao() + (fnome != null ? " · " + fnome : "")
                + (o.isTarefa() ? "  — o fazendeiro vê a seta no simulador" : "")
                + (estado.aoVivo() ? "" : "  (o simulador está fechado: ela espera ele abrir)"), Tema.CYAN);
            atualizarDados();
        });
    }

    private void cancelarSelecionada() {
        int r = tabelaOrdens.getSelectedRow();
        if (r < 0 || r >= ordens.size()) {
            JOptionPane.showMessageDialog(this, "Escolha na tabela uma ordem com situação Pendente.", "Jogo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JogoOrdem o = ordens.get(r);
        if (!JogoOrdem.PENDENTE.equals(o.getStatus()) && !JogoOrdem.EM_ANDAMENTO.equals(o.getStatus())) {
            JOptionPane.showMessageDialog(this, "Só dá para cancelar ordens pendentes ou em andamento.", "Jogo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Fundo.carregar(() -> backend.jogoService.cancelar(o.getId()), ok -> {
            if (ok) LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Cancelou ordem do jogo: " + o.descricao());
            atualizarDados();
        });
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Cartão de uma fazenda
    // ══════════════════════════════════════════════════════════════════════════

    private final class CartaoFazenda extends Tema.Cartao {
        private final Fazenda fazenda;
        private final JLabel titulo = new JLabel();
        private final JLabel resumo = new JLabel();
        private final JLabel leite = new JLabel();
        private final JLabel cocho = new JLabel();
        private final HortaMini mini = new HortaMini();

        CartaoFazenda(Fazenda f) {
            super(Tema.GREEN2);
            this.fazenda = f;
            setLayout(new BorderLayout(14, 8));
            setBorder(new EmptyBorder(14, 16, 16, 16));

            titulo.setFont(Tema.F_H2);
            titulo.setForeground(Tema.TEXT);
            resumo.setFont(Tema.F_SMALL);
            resumo.setForeground(Tema.TEXT3);
            JPanel cab = new JPanel(new BorderLayout());
            cab.setOpaque(false);
            cab.add(titulo, BorderLayout.WEST);
            cab.add(resumo, BorderLayout.EAST);
            add(cab, BorderLayout.NORTH);

            add(mini, BorderLayout.WEST);

            JPanel info = new JPanel(new GridLayout(0, 1, 0, 4));
            info.setOpaque(false);
            leite.setFont(Tema.F_BODY);
            leite.setForeground(Tema.TEXT2);
            cocho.setFont(Tema.F_BODY);
            cocho.setForeground(Tema.TEXT2);
            info.add(leite);
            info.add(cocho);
            add(info, BorderLayout.CENTER);

            JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            botoes.setOpaque(false);
            botoes.add(botao("Regar", () -> enviar(fazenda, null, JogoOrdem.REGAR, null)));
            botoes.add(botao("Colher", () -> enviar(fazenda, null, JogoOrdem.COLHER, null)));
            JButton plantar = botao("Plantar...", null);
            plantar.addActionListener(e -> menuPlantar(plantar));
            botoes.add(plantar);
            botoes.add(botao("Leite", () -> enviar(fazenda, null, JogoOrdem.LEITE, null)));
            botoes.add(botao("Cocho", () -> enviar(fazenda, null, JogoOrdem.COCHO, null)));
            botoes.add(botao("Buscar fugidas", () -> enviar(fazenda, null, JogoOrdem.RESGATAR, null)));
            add(botoes, BorderLayout.SOUTH);
        }

        private void menuPlantar(JButton origem) {
            JPopupMenu m = new JPopupMenu();
            for (JogoEstado.Cultura c : JogoEstado.Cultura.values()) {
                boolean bloq = estado.nivel() < c.nivelMinimo, fora = !c.daEstacao();
                JMenuItem it = new JMenuItem(c.nome + (bloq ? "  (libera no nível " + c.nivelMinimo + ")"
                    : fora ? "  (planta de " + c.nomeEstacao() + ")"
                    : "  ·  pronto em " + c.segundos + " s  ·  " + estado.qtd("semente:" + c.name()) + " sementes"));
                it.setEnabled(!bloq && !fora);
                it.addActionListener(e -> enviar(fazenda, null, JogoOrdem.PLANTAR, c.name()));
                m.add(it);
            }
            m.show(origem, 0, origem.getHeight());
        }

        void atualizar(JogoEstado.Horta h, int animais) {
            titulo.setText(fazenda.getNome());
            int prontos = h.prontos(), vazios = h.vazios(), sede = h.semAgua();
            List<String> partes = new ArrayList<>();
            partes.add(animais + " animal" + (animais == 1 ? "" : "is"));
            if (prontos > 0) partes.add(prontos + " pronto" + (prontos > 1 ? "s" : "") + " p/ colher");
            if (sede > 0) partes.add(sede + " sem água");
            if (vazios > 0) partes.add(vazios + " livre" + (vazios > 1 ? "s" : ""));
            resumo.setText(String.join("  ·  ", partes));
            leite.setText("Leite no latão: " + (int) Math.floor(h.tanque) + " L de " + (int) JogoEstado.TANQUE_MAX);
            cocho.setText(h.cocho > 0 ? "Cocho: cheio (" + Math.max(1, Math.round(h.cocho / 60)) + " min)" : "Cocho: vazio");
            cocho.setForeground(h.cocho > 0 ? Tema.GREEN3 : Tema.AMBER);
            setDestaque(prontos > 0 ? OURO : Tema.GREEN2);
            mini.horta = h;
            mini.repaint();
        }
    }

    private static JButton botao(String texto, Runnable acao) {
        JButton b = Tema.criarBotaoSecundario(texto);
        b.setFont(Tema.F_SMALL);
        b.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(60, 110, 64), 1),
            BorderFactory.createEmptyBorder(5, 9, 5, 9)));
        if (acao != null) b.addActionListener(e -> acao.run());
        return b;
    }

    /** Desenho pequeno da horta: 8 canteiros (vazio, crescendo, pronto). */
    private static final class HortaMini extends JComponent {
        JogoEstado.Horta horta;
        HortaMini() { setPreferredSize(new Dimension(196, 92)); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(120, 90, 50, 90));
            g.fillRoundRect(0, 0, 192, 90, 14, 14);
            g.setColor(new Color(126, 86, 44));
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(1, 1, 190, 88, 14, 14);
            for (int i = 0; i < JogoEstado.CANTEIROS; i++) {
                int x = 8 + (i % 4) * 45, y = 8 + (i / 4) * 40, w = 41, h = 35;
                JogoEstado.Canteiro c = horta != null ? horta.canteiros[i] : null;
                boolean molhado = c != null && c.cultura != null && c.regado;
                g.setColor(molhado ? new Color(82, 58, 36) : new Color(128, 92, 54));
                g.fillRoundRect(x, y, w, h, 8, 8);
                if (c == null || c.cultura == null) {
                    g.setColor(new Color(255, 255, 255, 60));
                    g.drawLine(x + w / 2 - 5, y + h / 2, x + w / 2 + 5, y + h / 2);
                    g.drawLine(x + w / 2, y + h / 2 - 5, x + w / 2, y + h / 2 + 5);
                    continue;
                }
                Color planta = switch (c.cultura) {
                    case CAPIM -> new Color(130, 200, 70);
                    case MILHO -> new Color(250, 206, 60);
                    case SOJA -> new Color(196, 178, 80);
                    case MELANCIA -> new Color(60, 130, 50);
                    case ABOBORA -> new Color(240, 140, 40);
                    case MORANGO -> new Color(220, 40, 50);
                    case GIRASSOL -> new Color(250, 200, 30);
                };
                // plantinhas crescendo
                int alt = (int) (6 + 16 * Math.min(1, c.progresso));
                g.setColor(c.pronto() ? planta : new Color(96, 168, 54));
                for (int k = 0; k < 4; k++) {
                    int px = x + 6 + k * 10;
                    g.fillRoundRect(px, y + h - 7 - alt, 4, alt, 3, 3);
                }
                if (c.pronto()) {
                    g.setColor(OURO);
                    g.fill(new Ellipse2D.Double(x + w - 13, y + 2, 11, 11));
                    g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(1.6f));
                    g.drawLine(x + w - 10, y + 8, x + w - 8, y + 10);
                    g.drawLine(x + w - 8, y + 10, x + w - 5, y + 5);
                } else {
                    g.setColor(new Color(0, 0, 0, 120));
                    g.fillRoundRect(x + 3, y + h - 5, w - 6, 3, 2, 2);
                    g.setColor(new Color(120, 220, 90));
                    g.fillRoundRect(x + 3, y + h - 5, (int) ((w - 6) * c.progresso), 3, 2, 2);
                }
            }
            g.dispose();
        }
    }

    /** Uma missão com barra de progresso. */
    private static final class LinhaMissao extends JComponent {
        private final JogoEstado.Missao m;
        LinhaMissao(JogoEstado.Missao m) {
            this.m = m;
            setPreferredSize(new Dimension(300, 40));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setAlignmentX(LEFT_ALIGNMENT);
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            g.setFont(Tema.F_BODY);
            g.setColor(m.resgatada ? Tema.TEXT3 : Tema.TEXT);
            g.drawString(m.texto(), 0, 15);
            double p = Math.min(1, m.feito / (double) Math.max(1, m.alvo));
            int bw = Math.max(60, w - 150);
            g.setColor(new Color(255, 255, 255, 25));
            g.fillRoundRect(0, 22, bw, 7, 6, 6);
            g.setColor(m.completa() ? Tema.GREEN3 : Tema.BLUE);
            g.fillRoundRect(0, 22, (int) (bw * p), 7, 6, 6);
            g.setFont(Tema.F_SMALL);
            g.setColor(Tema.TEXT3);
            g.drawString(m.feito + "/" + m.alvo, bw + 8, 30);
            String premio = m.resgatada ? "✓ prêmio pego" : m.completa() ? "pronta! pegar no simulador" : "+" + m.moedas + " moedas  +" + m.xp + " XP";
            g.setColor(m.resgatada ? Tema.GREEN3 : m.completa() ? OURO : Tema.TEXT2);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(premio, w - fm.stringWidth(premio), 15);
            g.dispose();
        }
    }
}
