package frontend;

import backend.*;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

/**
 * MainFrame — janela principal do SIRATECH.
 * Construtor sem parâmetros (busca Backend.getInstance() internamente),
 * compatível com MainFrame::new usado no main.
 */
public class MainFrame extends JFrame {

    // ── Índices de tela (coincidem com NavBar.ABAS) ──────────────────────────
    public static final int TELA_DASHBOARD   = 0;
    public static final int TELA_ANIMAIS     = 1;
    public static final int TELA_COLEIRAS    = 2;
    public static final int TELA_FAZENDAS    = 3;
    public static final int TELA_ALERTAS     = 4;
    public static final int TELA_RELATORIOS  = 5;
    public static final int TELA_SAUDE       = 6;
    public static final int TELA_FINANCEIRO  = 7;
    public static final int TELA_JOGO        = 8;
    public static final int TELA_CONFIG      = 9;

    private static final String[] NOMES = {
        "DASHBOARD", "ANIMAIS", "BRINCOS", "FAZENDAS",
        "ALERTAS", "RELATORIOS", "SAUDE", "FINANCEIRO", "JOGO", "CONFIG"
    };

    private final Backend    backend;
    private final CardLayout cardLayout;
    private final JPanel     painelPrincipal;

    // Referências para poder chamar atualizarDados() ao navegar
    private DashboardScreen        dashboardScreen;
    private CadastroAnimalScreen   animaisScreen;
    private MonitoramentoScreen    monitoramentoScreen;
    private RelatoriosScreen       relatoriosScreen;
    private SaudeScreen            saudeScreen;
    private FinanceiroScreen       financeiroScreen;
    private JogoScreen             jogoScreen;
    private FazendaSelectionScreen fazendaSelectionScreen;

    public MainFrame() {
        this.backend = Backend.getInstance();

        // ── Configuração da janela ────────────────────────────────────────────
        setTitle("SIRATECH — Sistema Integrado de Rastreamento Agro");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1240, 740));
        setPreferredSize(new Dimension(1440, 840));

        // Fundo global garantido — evita flicker branco no resize
        getContentPane().setBackground(Tema.BG);

        // ── Painel principal com CardLayout ───────────────────────────────────
        cardLayout      = new CardLayout();
        painelPrincipal = new JPanel(cardLayout);
        painelPrincipal.setBackground(Tema.BG);

        // ── Montar telas ──────────────────────────────────────────────────────
        // Só o login nasce agora; as outras telas são montadas na primeira vez que
        // forem abertas (o programa abre bem mais rápido).
        painelPrincipal.add(new LoginScreen(this, backend), "LOGIN");
        painelPrincipal.add(new TelaCarregando(), "CARREGANDO");

        setContentPane(painelPrincipal);
        GuiaSistema.ligarF1(getRootPane());   // F1 abre o guia em qualquer tela (até no login)
        cardLayout.show(painelPrincipal, "LOGIN");

        // ── Registro de atividade para timeout ───────────────────────────────
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (backend.authService.isLogado())
                LoginScreen.registrarAtividade();
        }, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);

        // ── Timer de timeout de sessão (30 min) ──────────────────────────────
        new javax.swing.Timer(60_000, e -> {
            if (backend.authService.isLogado() && LoginScreen.sessaoExpirou()) {
                LogAtividades.registrar(backend.authService.getUsuarioLogado(),
                        "Sessão expirada por inatividade");
                backend.authService.logout();
                irParaLogin();
                JOptionPane.showMessageDialog(this,
                        "Sessão expirada por inatividade. Faça login novamente.",
                        "Sessão Expirada", JOptionPane.WARNING_MESSAGE);
            }
        }).start();

        pack();
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setVisible(true);
    }

    // ── Navegação ─────────────────────────────────────────────────────────────

    private final boolean[] telaCriada = new boolean[NOMES.length];
    private ConfigScreen configAtual;
    private int navegacao = 0;          // descarta resultados de cliques antigos
    private final BarraCarregando barra = new BarraCarregando();

    { setGlassPane(barra); barra.setVisible(true); }

    // ── Avisos de alerta novo (estilo jogo) ──────────────────────────────────
    private int ultimoAlertaVisto = -1;   // -1 = ainda não olhou (não avisa o que já existia)
    private boolean olhandoAlertas = false;
    {
        new Timer(5000, e -> procurarAlertasNovos()).start();
    }

    private void procurarAlertasNovos() {
        if (!backend.authService.isLogado() || olhandoAlertas) return;
        olhandoAlertas = true;
        Fundo.carregar(backend.alertaService::listarAtivos, ativos -> {
            olhandoAlertas = false;
            int maior = ultimoAlertaVisto;
            java.util.List<Alerta> novos = new java.util.ArrayList<>();
            for (Alerta a : ativos) {
                if (a.getId() > ultimoAlertaVisto && ultimoAlertaVisto >= 0) novos.add(a);
                maior = Math.max(maior, a.getId());
            }
            ultimoAlertaVisto = Math.max(maior, 0);
            if (novos.isEmpty() || !Preferencias.avisosNaTela()) return;
            novos.sort((x, y) -> Integer.compare(x.getId(), y.getId()));
            for (Alerta a : novos.subList(Math.max(0, novos.size() - 3), novos.size())) {
                String tipo = a.getTipo() == null ? "ALERTA" : switch (a.getTipo()) {
                    case FORA_DA_AREA  -> "ANIMAL FORA DA ÁREA";
                    case BATERIA_BAIXA -> "BATERIA BAIXA";
                    case SEM_SINAL     -> "BRINCO SEM SINAL";
                    case RETORNOU      -> "ANIMAL VOLTOU";
                };
                Color cor = a.getTipo() == Alerta.Tipo.RETORNOU ? Tema.GREEN3
                          : a.getTipo() == Alerta.Tipo.BATERIA_BAIXA ? Tema.AMBER : Tema.RED;
                barra.aviso(tipo, a.getMensagem() != null ? a.getMensagem() : "", cor);
            }
            if (Preferencias.somAvisos()) Preferencias.tocarAlerta();
        });
    }

    /** Usado pelos testes para mostrar um aviso. */
    void mostrarAviso(String titulo, String texto, Color cor) { barra.aviso(titulo, texto, cor); }

    public void navegarPara(int tela) {
        if (!backend.authService.isLogado()) {
            cardLayout.show(painelPrincipal, "LOGIN");
            return;
        }
        LoginScreen.registrarAtividade();
        if (tela < 0 || tela >= NOMES.length) return;
        abrir(tela, null);
    }

    /**
     * Mostra a tela na hora e busca os dados por trás; quando chegam, a tela se atualiza.
     * A janela nunca fica travada esperando o banco.
     */
    private void abrir(int tela, Runnable depois) {
        final int minha = ++navegacao;
        if (telaCriada[tela]) cardLayout.show(painelPrincipal, NOMES[tela]);
        else cardLayout.show(painelPrincipal, "CARREGANDO");
        barra.iniciar();
        Fundo.executar(() -> {
            Aquecimento.para(tela, backend);
            SwingUtilities.invokeLater(() -> {
                barra.parar();
                if (minha != navegacao) return;   // o usuário já clicou em outra tela
                try {
                    if (!telaCriada[tela] || tela == TELA_CONFIG) criarTela(tela);
                    else atualizarTela(tela);
                    cardLayout.show(painelPrincipal, NOMES[tela]);
                    barra.trocaDeTela();
                    if (depois != null) depois.run();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        });
    }

    /** true enquanto alguma tela ainda espera dados do banco. */
    boolean carregando() { return barra.ativa(); }

    private void criarTela(int tela) {
        JPanel nova = switch (tela) {
            case TELA_DASHBOARD  -> dashboardScreen     = new DashboardScreen(this, backend);
            case TELA_ANIMAIS    -> animaisScreen       = new CadastroAnimalScreen(this, backend);
            case TELA_COLEIRAS   -> new ColeiraScreen(this, backend);
            case TELA_FAZENDAS   -> new CadastroFazendaScreen(this, backend);
            case TELA_ALERTAS    -> monitoramentoScreen = new MonitoramentoScreen(this, backend);
            case TELA_RELATORIOS -> relatoriosScreen    = new RelatoriosScreen(this, backend);
            case TELA_SAUDE      -> saudeScreen         = new SaudeScreen(this, backend);
            case TELA_FINANCEIRO -> financeiroScreen    = new FinanceiroScreen(this, backend);
            case TELA_JOGO       -> jogoScreen          = new JogoScreen(this, backend);
            default -> {
                // Config é recriada a cada visita para refletir o perfil do usuário logado
                if (configAtual != null) painelPrincipal.remove(configAtual);
                yield configAtual = new ConfigScreen(this, backend);
            }
        };
        nova.setName(NOMES[tela]);
        painelPrincipal.add(nova, NOMES[tela]);
        telaCriada[tela] = true;
        // Telas que só montam os dados no construtor já nascem atualizadas
        if (tela != TELA_CONFIG && tela != TELA_COLEIRAS && tela != TELA_FAZENDAS) atualizarTela(tela);
    }

    /**
     * Mudou uma configuração que as telas usam ao serem montadas (ex.: limite de bateria):
     * as outras telas são montadas de novo na próxima vez que forem abertas.
     */
    public void configuracaoMudou() {
        for (int t = 0; t < NOMES.length; t++) {
            if (t == TELA_CONFIG || !telaCriada[t]) continue;
            for (Component c : painelPrincipal.getComponents())
                if (NOMES[t].equals(c.getName())) { painelPrincipal.remove(c); break; }
            telaCriada[t] = false;
        }
    }

    public void irParaLogin() {
        cardLayout.show(painelPrincipal, "LOGIN");
    }

    public void irParaSelecaoFazenda() {
        cardLayout.show(painelPrincipal, fazendaSelectionScreen != null ? "FAZENDA_SELECAO" : "CARREGANDO");
        barra.iniciar();
        Fundo.executar(() -> {
            // Pré-carrega as fazendas e o total de animais de cada uma
            for (Fazenda f : backend.fazendaService.listarTodas())
                backend.animalService.totalAnimaisPorFazenda(f.getId());
            SwingUtilities.invokeLater(() -> {
                barra.parar();
                if (fazendaSelectionScreen == null) {
                    fazendaSelectionScreen = new FazendaSelectionScreen(this, backend);
                    painelPrincipal.add(fazendaSelectionScreen, "FAZENDA_SELECAO");
                } else {
                    fazendaSelectionScreen.atualizar();
                }
                cardLayout.show(painelPrincipal, "FAZENDA_SELECAO");
            });
        });
    }

    // ── Atualização pontual do combo de brincos na tela de animais ───────────

    /**
     * Chamado por ColeiraScreen após criar um novo brinco.
     * Recarrega apenas o combo de brincos sem recarregar a tabela inteira.
     */
    public void atualizarComboBrincos() {
        try {
            if (animaisScreen != null) animaisScreen.recarregarComboColar();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── Propagação de troca de fazenda para todas as telas ──────────────────

    /**
     * Chamado pela NavBar quando o usuário troca a fazenda ativa.
     * Atualiza todas as telas que dependem da fazenda.
     */
    public void onFazendaTrocada() {
        Cache.limpar();
        // As outras telas se atualizam sozinhas quando forem abertas (atualizarTela).
        boolean painelJaExiste = telaCriada[TELA_DASHBOARD];
        abrir(TELA_DASHBOARD, () -> {
            if (painelJaExiste) dashboardScreen.onFazendaTrocada();
        });
    }

    // ── Atualização de dados ao navegar ───────────────────────────────────────

    private void atualizarTela(int tela) {
        try {
            switch (tela) {
                case TELA_DASHBOARD  -> dashboardScreen.atualizarDados();
                case TELA_ANIMAIS    -> animaisScreen.atualizar();
                case TELA_ALERTAS    -> monitoramentoScreen.atualizarDados();
                case TELA_RELATORIOS -> relatoriosScreen.atualizarDados();
                case TELA_SAUDE      -> saudeScreen.atualizarDados();
                case TELA_FINANCEIRO -> financeiroScreen.atualizarDados();
                case TELA_JOGO       -> jogoScreen.atualizarDados();
                default -> {}
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
