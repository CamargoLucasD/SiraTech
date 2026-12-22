package frontend;

import backend.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import javax.swing.*;

/**
 * MapaPanel — exibe animais no mapa da fazenda.
 *
 * Modos de operação:
 *
 *   1. MODO ESTÁTICO (padrão):
 *      Animais distribuídos em posições fixas por status ("Ativo" = dentro).
 *      Usado quando não há simulador rodando.
 *
 *   2. MODO AO VIVO (com simulador):
 *      Ativado via iniciarModoAoVivo(RastreamentoService, Fazenda).
 *      Um Timer consulta as últimas localizações do banco a cada 2 segundos
 *      e converte lat/lon reais em coordenadas relativas (0.0–1.0) do painel,
 *      refletindo exatamente o que o simulador está fazendo.
 */
public class MapaPanel extends JPanel {

    // ── Posições fixas — modo estático ────────────────────────────────────────
    // Posições usadas sem o simulador ligado (fração do mundo 1600x1200 do simulador).
    // Dentro: dentro da cerca (200..1400 x 200..1000), longe do lago. Fora: além da cerca.
    private static final double[][] POSICOES_DENTRO = {
        {0.36,0.30},{0.50,0.42},{0.62,0.28},{0.45,0.62},
        {0.58,0.66},{0.40,0.48},{0.72,0.52},{0.55,0.24},
        {0.66,0.40},{0.48,0.74},{0.76,0.64},{0.30,0.24}
    };
    private static final double[][] POSICOES_FORA = {
        {0.93,0.12},{0.92,0.90},{0.44,0.08},{0.16,0.93}
    };
    private static final double MUNDO_W = jogo.CenarioArtista.W, MUNDO_H = jogo.CenarioArtista.H;

    // ── Estado dos animais no mapa ────────────────────────────────────────────
    private List<double[]> posDentro = new ArrayList<>();
    private List<String>   nomDentro = new ArrayList<>();
    private List<double[]> posFora   = new ArrayList<>();
    private List<String>   nomFora   = new ArrayList<>();

    // ── Modo ao vivo ──────────────────────────────────────────────────────────
    private boolean modoAoVivo = false;
    private Timer   timerAoVivo;
    private Fazenda fazendaAtiva;

    // ── Animação ──────────────────────────────────────────────────────────────
    private int     frame        = 0;
    private boolean mostrarNomes = true;
    private boolean badgePulse   = false;
    private final   Random rnd   = new Random(42);

    // ── API da V1 ─────────────────────────────────────────────────────────────
    private Animal           animalSelecionado = null;
    private Consumer<Animal> onAnimalClick;
    private final List<Notificacao> notificacoes = new ArrayList<>();

    // ══════════════════════════════════════════════════════════════════════════
    // Construtores
    // ══════════════════════════════════════════════════════════════════════════

    /** Construtor legado — sem animais reais (compatibilidade). */
    public MapaPanel() {
        this(null, new ArrayList<>());
    }

    /** Construtor principal — recebe lista de animais da fazenda ativa. */
    public MapaPanel(Backend backend, List<Animal> animais) {
        this.backendRef = backend;
        setBackground(Tema.BG3);
        setPreferredSize(new Dimension(400, 270));
        setOpaque(false);
        setFocusable(true);
        distribuirAnimais(animais);

        // Timer de animação
        iniciarAnimacao();

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (botaoMundo.contains(e.getPoint())) { alternarVisaoMundo(); return; }
                if (visaoMundo) { cliqueNoMundo(e.getX(), e.getY()); return; }
                String nome = vacaEm(e.getX(), e.getY());
                if (nome != null && onFichaAnimal != null) {
                    Integer id = idPorNome.get(nome.split(" #")[0]);
                    if (id != null) { onFichaAnimal.accept(id); return; }
                }
                mostrarNomes = !mostrarNomes;
                repaint();
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                if (botaoMundo.contains(e.getPoint()) || visaoMundo) {
                    sobMouse = null;
                    Mundo.Lote l = visaoMundo ? loteNaTela(e.getX(), e.getY()) : null;
                    boolean mao = botaoMundo.contains(e.getPoint()) || (l != null && l.tipo == Mundo.Tipo.FAZENDA);
                    setCursor(Cursor.getPredefinedCursor(mao ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    setToolTipText(botaoMundo.contains(e.getPoint()) ? (visaoMundo ? "Voltar para a fazenda" : "Ver todas as fazendas no mapa")
                        : l == null ? null : l.tipo == Mundo.Tipo.FAZENDA ? "Clique para entrar na " + l.nome()
                        : l.tipo == Mundo.Tipo.CIDADE ? "Vila: mercado, loja, veterinário e cooperativa" : "Terreno à venda");
                    if (loteSobMouse != l) { loteSobMouse = l; repaint(); }
                    return;
                }
                String nome = vacaEm(e.getX(), e.getY());
                if (!java.util.Objects.equals(nome, sobMouse)) {
                    sobMouse = nome;
                    setCursor(Cursor.getPredefinedCursor(nome != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    setToolTipText(nome != null ? "Clique para ver a ficha de " + nome.split(" #")[0] : "Clique para mostrar/ocultar nomes");
                }
            }
        });
        setToolTipText("Clique para mostrar/ocultar nomes");
        prepararCenario();
        carregarMundo();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Modo Ao Vivo — API pública
    // ══════════════════════════════════════════════════════════════════════════

    public void iniciarModoAoVivo(RastreamentoService rastreamentoService, Fazenda fazenda) {
        if (modoAoVivo) return;
        this.modoAoVivo   = true;
        this.fazendaAtiva = fazenda;

        buscarNoFundo(rastreamentoService);

        timerAoVivo = new Timer(2000, e -> {
            if (isShowing()) buscarNoFundo(rastreamentoService);
            badgePulse = !badgePulse;
        });
        timerAoVivo.start();
        repaint();
    }

    public void pararModoAoVivo() {
        modoAoVivo = false;
        if (timerAoVivo != null) {
            timerAoVivo.stop();
            timerAoVivo = null;
        }
        repaint();
    }

    public boolean isModoAoVivo() {
        return modoAoVivo;
    }

    /**
     * Troca a fazenda exibida no mapa.
     * Para o timer anterior e reinicia o modo ao vivo com a nova fazenda.
     */
    public void trocarFazenda(RastreamentoService rastreamentoService, Fazenda novaFazenda) {
        pararModoAoVivo();
        // Enfileira a limpeza na EDT para garantir execução após qualquer invokeLater pendente
        SwingUtilities.invokeLater(() -> {
            posDentro.clear(); nomDentro.clear();
            posFora.clear();   nomFora.clear();
            repaint();
            if (novaFazenda != null) {
                iniciarModoAoVivo(rastreamentoService, novaFazenda);
            }
        });
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Modo Estático — API pública
    // ══════════════════════════════════════════════════════════════════════════

    public void atualizarAnimais(List<Animal> animais) {
        if (modoAoVivo) return;
        rnd.setSeed(42);
        distribuirAnimais(animais);
        repaint();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // API da V1 — seleção, clique e notificações
    // ══════════════════════════════════════════════════════════════════════════

    public void setOnAnimalClick(Consumer<Animal> cb) {
        this.onAnimalClick = cb;
    }

    public void selecionarAnimal(Animal a) {
        this.animalSelecionado = a;
        repaint();
    }

    public void deselecionarAnimal() {
        this.animalSelecionado = null;
        repaint();
    }

    public void adicionarNotificacao(String texto, Color cor) {
        notificacoes.add(new Notificacao(texto, cor));
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Lógica interna — Modo Ao Vivo
    // ══════════════════════════════════════════════════════════════════════════

    private final java.util.concurrent.atomic.AtomicBoolean buscando = new java.util.concurrent.atomic.AtomicBoolean();

    /** Busca as posições em segundo plano (a tela não trava); ignora se a busca anterior ainda não terminou. */
    private void buscarNoFundo(RastreamentoService rastreamentoService) {
        if (!buscando.compareAndSet(false, true)) return;
        Fundo.executar(() -> {
            try { atualizarDosBanco(rastreamentoService); }
            finally { buscando.set(false); }
        });
    }

    private void atualizarDosBanco(RastreamentoService rastreamentoService) {
        if (fazendaAtiva == null) return;

        // Captura o ID da fazenda ativa no momento da chamada para evitar race condition
        final int fazendaIdEsperado = fazendaAtiva.getId();

        try {
            List<Localizacao> recentes = rastreamentoService.buscarUltimasPosicoes(200);

            // Todas as fazendas (para a visão do mundo): último ponto de cada animal, já no lote dele
            Mundo m = mundo;
            Map<Integer, Localizacao> todos = new HashMap<>();
            for (Localizacao loc : recentes) {
                if (loc.getAnimal() != null && loc.getAnimal().getFazendaId() != null) todos.putIfAbsent(loc.getAnimal().getId(), loc);
            }
            List<double[]> novosPontos = new ArrayList<>();
            List<String> novosNomes = new ArrayList<>();
            for (Localizacao loc : todos.values()) {
                Mundo.Lote l = m.loteDaFazenda(loc.getAnimal().getFazendaId());
                if (l == null) continue;
                double[] p = l.doGps(loc.getLatitude(), loc.getLongitude());
                p[0] = Math.max(l.x0 + 10, Math.min(l.x0 + Mundo.LOTE_W - 10, p[0]));
                p[1] = Math.max(l.y0 + 10, Math.min(l.y0 + Mundo.LOTE_H - 10, p[1]));
                novosPontos.add(new double[]{p[0], p[1], "Fora".equals(loc.getStatus()) ? 1 : 0, l.indice});
                novosNomes.add(loc.getAnimal().getNome() != null ? loc.getAnimal().getNome() : "Animal");
            }
            SwingUtilities.invokeLater(() -> { pontosMundo = novosPontos; nomesMundo = novosNomes; });

            // Fazendeiro do jogo (personagem do simulador): onde ele está agora
            JogoEstado je = jogoService.lerEstado();
            double[] fz = Double.isNaN(je.jogadorX) ? null : new double[]{je.jogadorX, je.jogadorY, je.aoVivo() ? 1 : 0};
            SwingUtilities.invokeLater(() -> fazendeiroAlvo = fz);

            Map<Integer, Localizacao> porAnimal = new HashMap<>();
            for (Localizacao loc : recentes) {
                if (loc.getAnimal() == null) continue;
                // Filtra apenas animais da fazenda ativa — evita vacas de outras fazendas aparecerem
                if (loc.getAnimal().getFazendaId() == null
                        || loc.getAnimal().getFazendaId().intValue() != fazendaIdEsperado) continue;
                porAnimal.putIfAbsent(loc.getAnimal().getId(), loc);
            }

            List<double[]> novoDentro    = new ArrayList<>();
            List<String>   nomNovoDentro = new ArrayList<>();
            List<double[]> novoFora      = new ArrayList<>();
            List<String>   nomNovoFora   = new ArrayList<>();

            for (Localizacao loc : porAnimal.values()) {
                double[] rel = latLonParaRelativo(loc.getLatitude(), loc.getLongitude());
                rel[0] = Math.max(0.01, Math.min(0.99, rel[0]));
                rel[1] = Math.max(0.01, Math.min(0.99, rel[1]));

                String nome = loc.getAnimal().getNome() != null
                        ? loc.getAnimal().getNome() : "Animal";
                racaPorNome.put(nome, loc.getAnimal().getRaca());
                idPorNome.put(nome, loc.getAnimal().getId());

                if ("Fora".equals(loc.getStatus())) {
                    novoFora.add(rel);   nomNovoFora.add(nome);
                } else {
                    novoDentro.add(rel); nomNovoDentro.add(nome);
                }
            }

            SwingUtilities.invokeLater(() -> {
                // Se a fazenda trocou novamente enquanto buscava, descarta o resultado antigo
                if (fazendaAtiva == null || fazendaAtiva.getId() != fazendaIdEsperado) return;
                posDentro = novoDentro;
                nomDentro = nomNovoDentro;
                posFora   = novoFora;
                nomFora   = nomNovoFora;
                repaint();
            });

        } catch (Exception e) {
            System.err.println("[MapaPanel] Erro ao atualizar do banco: " + e.getMessage());
        }
    }

    private double[] latLonParaRelativo(double lat, double lon) {
        double latCentro  = fazendaAtiva.getLatitudeCentro();
        double lonCentro  = fazendaAtiva.getLongitudeCentro();
        double raioMetros = fazendaAtiva.getRaioMetros() > 0
                ? fazendaAtiva.getRaioMetros() : 500.0;

        double dLat       = lat - latCentro;
        double dLon       = lon - lonCentro;
        double dLatMetros = dLat * 111320.0;
        double cosLat     = Math.cos(Math.toRadians(latCentro));
        double dLonMetros = dLon * 111320.0 * cosLat;

        double nx = dLonMetros / raioMetros;
        double ny = -dLatMetros / raioMetros;

        // Mesma conta do simulador: o raio da fazenda ocupa 600 px (horizontal) e 400 px (vertical)
        // a partir do centro (800, 600) do mundo de 1600x1200.
        return new double[]{ (800 + nx * 600) / MUNDO_W, (600 + ny * 400) / MUNDO_H };
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Lógica interna — Modo Estático
    // ══════════════════════════════════════════════════════════════════════════

    private void distribuirAnimais(List<Animal> animais) {
        posDentro.clear(); nomDentro.clear();
        posFora.clear();   nomFora.clear();
        if (animais == null || animais.isEmpty()) return;

        int idxDentro = 0, idxFora = 0;
        for (Animal a : animais) {
            if (a.getNome() != null) {
                racaPorNome.put(a.getNome(), a.getRaca());
                idPorNome.put(a.getNome(), a.getId());
            }
            boolean ativo = "Ativo".equalsIgnoreCase(a.getStatus());
            if (ativo && idxDentro < POSICOES_DENTRO.length) {
                posDentro.add(POSICOES_DENTRO[idxDentro++]);
                nomDentro.add(a.getNome());
            } else if (!ativo && idxFora < POSICOES_FORA.length) {
                posFora.add(POSICOES_FORA[idxFora++]);
                nomFora.add(a.getNome()
                        + (a.getNumeroBrinco() != null ? " #" + a.getNumeroBrinco() : ""));
            } else if (idxDentro < POSICOES_DENTRO.length) {
                posDentro.add(POSICOES_DENTRO[idxDentro++]);
                nomDentro.add(a.getNome());
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Renderização — visual de jogo (mesmo estilo do simulador)
    // ══════════════════════════════════════════════════════════════════════════

    /** Estado de desenho de cada vaca: posição atual, alvo, direção, passada, âncora. */
    private static final class VacaNoMapa {
        double x, y, alvoX, alvoY, ang = -Math.PI / 2, passo, ancX, ancY, troca;
        boolean fora, andando, vista;
        VacaArtista.Pelagem pelagem;
        VacaArtista.Pose pose = VacaArtista.Pose.PARADA;
        int semente;
    }

    private final Map<String, VacaNoMapa> vacas = new HashMap<>();
    private final Map<String, String>  racaPorNome = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, Integer> idPorNome   = new java.util.concurrent.ConcurrentHashMap<>();
    private java.awt.image.BufferedImage fundoCache;
    private double tempoAnim = 0;

    // ── Fazendeiro do jogo (anda até a última posição gravada pelo simulador) ──
    private final JogoService jogoService = new JogoService();
    private double[] fazendeiroAlvo;              // {x, y, aoVivo} no mundo
    private jogo.Fazendeiro fazendeiro;

    private void atualizarFazendeiro(double dt) {
        double[] a = fazendeiroAlvo;
        if (a == null) { fazendeiro = null; return; }
        if (fazendeiro == null || Math.hypot(a[0] - fazendeiro.x, a[1] - fazendeiro.y) > 700) {
            fazendeiro = new jogo.Fazendeiro(a[0], a[1]);
            return;
        }
        double dx = a[0] - fazendeiro.x, dy = a[1] - fazendeiro.y;
        boolean longe = Math.hypot(dx, dy) > 6;
        fazendeiro.atualizar(dt, longe ? Math.signum(Math.round(dx / 4)) : 0, longe ? Math.signum(Math.round(dy / 4)) : 0, false, (x, y) -> true);
    }

    /** O fazendeiro no mapa da fazenda (coordenadas 1600x1200 da fazenda aberta), se ele estiver nela. */
    private void desenharFazendeiroNaFazenda(Graphics2D gm, double s) {
        jogo.Fazendeiro f = fazendeiro;
        if (f == null || fazendaAtiva == null) return;
        Mundo.Lote l = mundo.loteDaFazenda(fazendaAtiva.getId());
        if (l == null || !l.contem(f.x, f.y)) return;
        Graphics2D d = (Graphics2D) gm.create();
        d.translate(l.x0 * -1.0, l.y0 * -1.0);
        double k = Math.max(1, 0.9 / s);
        d.translate(f.x, f.y);
        d.scale(k, k);
        d.translate(-f.x, -f.y);
        f.desenhar(d, tempoAnim);
        d.dispose();
        rotuloFazendeiro(gm, f.x - l.x0, f.y - l.y0 - 44 * k, k);
    }

    private void rotuloFazendeiro(Graphics2D g, double x, double y, double k) {
        boolean vivo = fazendeiroAlvo != null && fazendeiroAlvo[2] > 0;
        String t = vivo ? "Fazendeiro" : "Fazendeiro (última posição)";
        Graphics2D d = (Graphics2D) g.create();
        d.translate(x, y);
        d.scale(k, k);
        d.setFont(new Font("Segoe UI", Font.BOLD, 11));
        int tw = d.getFontMetrics().stringWidth(t);
        d.setColor(new Color(20, 16, 6, 200));
        d.fillRoundRect(-tw / 2 - 8, -14, tw + 16, 19, 10, 10);
        d.setColor(new Color(255, 214, 70));
        d.drawString(t, -tw / 2, 0);
        d.dispose();
    }
    private long ultimoQuadro = System.nanoTime();

    /** Liga o relógio da animação (~30 quadros por segundo, só enquanto o mapa aparece). */
    private void iniciarAnimacao() {
        Timer t = new Timer(33, e -> {
            if (!isShowing()) return;
            long agora = System.nanoTime();
            double dt = Math.min(0.1, (agora - ultimoQuadro) / 1e9);
            ultimoQuadro = agora;
            tempoAnim += dt;
            frame = (int) (tempoAnim / 0.7);
            atualizarVacas(dt);
            atualizarCenario(dt);
            atualizarFazendeiro(dt);
            repaint();
        });
        t.start();
    }

    /** Sincroniza as vacas desenhadas com as listas de posições (dentro/fora). */
    private void sincronizarVacas() {
        java.util.Set<String> vistas = new java.util.HashSet<>();
        for (int k = 0; k < 2; k++) {
            List<double[]> pos = k == 0 ? posDentro : posFora;
            List<String> nom = k == 0 ? nomDentro : nomFora;
            for (int i = 0; i < pos.size() && i < nom.size(); i++) {
                String nome = nom.get(i);
                vistas.add(nome);
                VacaNoMapa v = vacas.get(nome);
                double[] p = pos.get(i);
                if (v == null) {
                    v = new VacaNoMapa();
                    v.x = v.alvoX = v.ancX = p[0];
                    v.y = v.alvoY = v.ancY = p[1];
                    String chave = nome.split(" #")[0];
                    int id = idPorNome.getOrDefault(chave, Math.abs(nome.hashCode()) % 997);
                    v.semente = id;
                    v.pelagem = VacaArtista.pelagemDaRaca(racaPorNome.getOrDefault(chave, ""), id);
                    v.troca = rnd.nextDouble() * 4;
                    vacas.put(nome, v);
                }
                v.ancX = p[0];
                v.ancY = p[1];
                if (modoAoVivo) { v.alvoX = p[0]; v.alvoY = p[1]; }
                v.fora = k == 1;
            }
        }
        vacas.keySet().retainAll(vistas);
    }

    private void atualizarVacas(double dt) {
        sincronizarVacas();
        double w = MUNDO_W, h = MUNDO_H;
        for (VacaNoMapa v : vacas.values()) {
            // Sem o simulador ligado, as vacas passeiam devagar perto do seu lugar
            if (!modoAoVivo) {
                v.troca -= dt;
                if (v.troca <= 0) {
                    double r = v.fora ? 0.01 : 0.035;
                    v.alvoX = v.ancX + (rnd.nextDouble() - 0.5) * r * 2;
                    v.alvoY = v.ancY + (rnd.nextDouble() - 0.5) * r * 2;
                    v.troca = 3 + rnd.nextDouble() * 5;
                    int p = rnd.nextInt(10);
                    v.pose = p < 3 ? VacaArtista.Pose.COMENDO : p < 4 ? VacaArtista.Pose.DESCANSANDO : VacaArtista.Pose.ANDANDO;
                }
            }
            double dx = (v.alvoX - v.x) * w, dy = (v.alvoY - v.y) * h;
            double dist = Math.hypot(dx, dy);
            double vel = modoAoVivo ? Math.max(40, dist * 1.2) : 26;   // pixels do mundo por segundo
            if (dist > 0.8 && v.pose != VacaArtista.Pose.DESCANSANDO) {
                double passo = Math.min(dist, vel * dt);
                v.x += dx / dist * passo / w;
                v.y += dy / dist * passo / h;
                double alvoAng = Math.atan2(dy, dx);
                double d = Math.atan2(Math.sin(alvoAng - v.ang), Math.cos(alvoAng - v.ang));
                v.ang += d * Math.min(1, dt * 5);
                v.passo += passo * 0.35;
                v.andando = true;
            } else {
                v.andando = false;
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Cenário do jogo — a mesma fazenda do simulador (jogo.CenarioArtista)
    // ══════════════════════════════════════════════════════════════════════════

    /** Chão do mundo (1600x1200), desenhado uma vez só e dividido entre os mapas. */
    private static volatile java.awt.image.BufferedImage chaoMundo;
    private static volatile List<jogo.CenarioArtista.Arvore> arvoresMundo;
    private static final Object TRAVA_CHAO = new Object();

    private final jogo.EfeitosMapa efeitos = new jogo.EfeitosMapa();
    private final jogo.VidaCenario vida = new jogo.VidaCenario();
    private List<jogo.CenarioArtista.Arvore> arvores = List.of();
    private boolean efeitosProntos = false;
    private java.awt.image.BufferedImage chaoTela;   // chão já no tamanho da tela
    private double chaoTelaEscala = -1;
    private String sobMouse;
    private Consumer<Integer> onFichaAnimal;

    /** Chamado quando o usuário clica numa vaca (recebe o id do animal). */
    public void setOnFichaAnimal(Consumer<Integer> cb) { this.onFichaAnimal = cb; }

    private void prepararCenario() {
        vida.chuvaAutomatica = false;   // sistema mostra a fazenda real: sem chuva inventada
        Fundo.executar(() -> {
            synchronized (TRAVA_CHAO) {
                if (chaoMundo == null) {
                    java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                            (int) MUNDO_W, (int) MUNDO_H, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = img.createGraphics();
                    jogo.CenarioArtista.desenharChao(g, 1);
                    g.dispose();
                    jogo.Estacao.atual().tingir(img);   // grama conforme a estação do ano
                    arvoresMundo = jogo.CenarioArtista.criarArvores(1);
                    chaoMundo = img;
                }
            }
            SwingUtilities.invokeLater(() -> {
                // Cada mapa tem suas árvores (a transparência da copa é de cada um)
                arvoresBase = jogo.CenarioArtista.criarArvores(1);
                arvores = arvoresBase;
                arvoresEspelhadas = false;
                efeitos.prepararDoMapa(chaoMundo, 1);
                efeitosProntos = true;
                chaoTelaEscala = -1;
                repaint();
            });
        });
    }

    /** Hora de verdade (o mapa acompanha o dia lá fora). */
    /** Só para testes/fotos: força uma hora do dia (null = hora real). */
    static Double horaForcada = null;

    private static double horaReal() {
        if (horaForcada != null) return horaForcada;
        java.time.LocalTime t = java.time.LocalTime.now();
        return t.getHour() + t.getMinute() / 60.0 + t.getSecond() / 3600.0;
    }

    private void atualizarCenario(double dt) {
        if (!efeitosProntos) return;
        boolean esp = espelho();
        if (esp != arvoresEspelhadas) {
            // Fazenda com o cenário virado (igual no simulador): as árvores trocam de lado
            arvoresEspelhadas = esp;
            arvores = esp ? arvoresBase.stream().map(a -> a.em(MUNDO_W - a.x, a.y)).toList() : arvoresBase;
        }
        efeitos.setHora(horaReal());
        List<jogo.EfeitosMapa.Bicho> bichos = new ArrayList<>();
        for (VacaNoMapa v : vacas.values()) {
            String estado = v.fora ? "FORA_DA_AREA"
                    : v.andando ? "ANDANDO"
                    : v.pose == VacaArtista.Pose.COMENDO ? "COMENDO"
                    : v.pose == VacaArtista.Pose.DESCANSANDO ? "DESCANSANDO" : "PARADA";
            double bx = v.x * MUNDO_W;
            bichos.add(new jogo.EfeitosMapa.Bicho(esp ? MUNDO_W - bx : bx, v.y * MUNDO_H, v.andando ? 1.2 : 0, estado));
        }
        efeitos.atualizar(dt, bichos);
        vida.atualizar(dt, efeitos.hora(), new Rectangle(0, 0, (int) MUNDO_W, (int) MUNDO_H));
        // Copa fica transparente quando tem vaca embaixo
        for (jogo.CenarioArtista.Arvore a : arvores) {
            boolean embaixo = false;
            double lim = a.raio() + 10;
            for (VacaNoMapa v : vacas.values()) {
                if (Math.hypot(v.x * MUNDO_W - a.copaX(), v.y * MUNDO_H - a.copaY()) < lim) { embaixo = true; break; }
            }
            double alvo = embaixo ? 0.42 : 1;
            a.opacidade += (alvo - a.opacidade) * Math.min(1, dt * 5);
        }
    }

    // ── Enquadramento: o mundo inteiro cobre o painel, centralizado ──────────
    private double escalaMundo() { return Math.max(getWidth() / MUNDO_W, getHeight() / MUNDO_H); }
    private double desvioX() { return (getWidth() - MUNDO_W * escalaMundo()) / 2; }
    private double desvioY() { return (getHeight() - MUNDO_H * escalaMundo()) / 2; }

    /** Tamanho da vaca no mundo: real quando o mapa é grande, um pouco maior no painel pequeno. */
    private double tamanhoVaca(double s) { return Math.max(1.0, 0.6 / s); }

    /** Nome da vaca sob o ponto (coordenadas da tela), ou null. */
    private String vacaEm(int mx, int my) {
        double s = escalaMundo(), tx = desvioX(), ty = desvioY();
        double raio = 22 * tamanhoVaca(s) * s + 4;
        String melhor = null;
        double melhorD = raio;
        for (Map.Entry<String, VacaNoMapa> e : vacas.entrySet()) {
            double sx = tx + e.getValue().x * MUNDO_W * s, sy = ty + e.getValue().y * MUNDO_H * s;
            double d = Math.hypot(mx - sx, my - sy);
            if (d < melhorD) { melhorD = d; melhor = e.getKey(); }
        }
        return melhor;
    }

    private java.awt.image.BufferedImage chaoNaTela(double s) {
        if (chaoMundo == null) return null;
        if (chaoTela == null || Math.abs(chaoTelaEscala - s) > 1e-6) {
            int cw = Math.max(1, (int) Math.round(MUNDO_W * s)), ch = Math.max(1, (int) Math.round(MUNDO_H * s));
            // Reduz em etapas (metade por vez) para o desenho ficar nítido
            java.awt.image.BufferedImage atual = chaoMundo;
            while (atual.getWidth() / 2 >= cw) {
                java.awt.image.BufferedImage meia = new java.awt.image.BufferedImage(
                        atual.getWidth() / 2, atual.getHeight() / 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
                Graphics2D g = meia.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(atual, 0, 0, meia.getWidth(), meia.getHeight(), null);
                g.dispose();
                atual = meia;
            }
            java.awt.image.BufferedImage fim = getGraphicsConfiguration() != null
                    ? getGraphicsConfiguration().createCompatibleImage(cw, ch)
                    : new java.awt.image.BufferedImage(cw, ch, java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D g = fim.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(atual, 0, 0, cw, ch, null);
            g.dispose();
            chaoTela = fim;
            chaoTelaEscala = s;
        }
        return chaoTela;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g2 = (Graphics2D) g0.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,      RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) { g2.dispose(); return; }

        double s = escalaMundo(), tx = desvioX(), ty = desvioY();
        Shape clip0 = g2.getClip();
        g2.clip(new java.awt.geom.RoundRectangle2D.Double(0, 0, w, h, 14, 14));

        if (visaoMundo) {
            desenharMundo(g2, w, h);
            g2.setClip(clip0);
            desenharBotaoMundo(g2);
            desenharNotificacoes(g2, w, h);
            g2.dispose();
            return;
        }
        boolean esp = espelho();

        java.awt.image.BufferedImage chao = chaoNaTela(s);
        if (chao == null || !efeitosProntos) {
            g2.setPaint(new GradientPaint(0, 0, new Color(70, 134, 56), 0, h, new Color(44, 96, 40)));
            g2.fillRect(0, 0, w, h);
            g2.setColor(new Color(0, 0, 0, 150));
            g2.fillRoundRect(w / 2 - 100, h / 2 - 16, 200, 32, 12, 12);
            g2.setColor(Tema.GREENL);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
            String t = "Preparando a fazenda" + ".".repeat(1 + (int) (tempoAnim * 2.5) % 3);
            g2.drawString(t, w / 2 - 70, h / 2 + 5);
            g2.setClip(clip0);
            g2.dispose();
            return;
        }
        if (esp) g2.drawImage(chao, (int) Math.round(tx) + chao.getWidth(), (int) Math.round(ty), -chao.getWidth(), chao.getHeight(), null);
        else g2.drawImage(chao, (int) Math.round(tx), (int) Math.round(ty), null);

        // ── Mundo (mesmas coordenadas do simulador) ───────────────────────────
        Graphics2D gm = (Graphics2D) g2.create();
        gm.translate(tx, ty);
        gm.scale(s, s);
        Rectangle vis = new Rectangle((int) (-tx / s) - 60, (int) (-ty / s) - 60, (int) (w / s) + 120, (int) (h / s) + 120);
        // Camadas do cenário (viradas junto com o chão quando a fazenda é espelhada); as vacas não viram
        Graphics2D gl = (Graphics2D) gm.create();
        Rectangle visL = vis;
        if (esp) {
            gl.translate(MUNDO_W, 0);
            gl.scale(-1, 1);
            visL = new Rectangle((int) (MUNDO_W - vis.x - vis.width), vis.y, vis.width, vis.height);
        }
        vida.desenharChaoMolhado(gl, visL);
        efeitos.desenharChao(gl, visL);

        double[] sol = efeitos.sol();
        for (jogo.CenarioArtista.Arvore a : arvores) jogo.CenarioArtista.desenharSombraArvore(gm, a, sol[0], sol[1], sol[2]);
        for (jogo.CenarioArtista.Arvore a : arvores) jogo.CenarioArtista.desenharTronco(gm, a);

        // Limite da área com brilho andando por cima da cerca desenhada
        gm.setColor(new Color(120, 255, 230, 170));
        gm.setStroke(new BasicStroke((float) (2.2 / Math.min(1, s * 1.6)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10,
                new float[]{22, 16}, (float) (tempoAnim * 40)));
        gm.draw(new java.awt.geom.RoundRectangle2D.Double(200, 200, MUNDO_W - 400, MUNDO_H - 400, 28, 28));

        if (vacas.isEmpty() && posDentro.isEmpty() && posFora.isEmpty()) {
            // (aviso desenhado depois, na tela)
        }

        // Vacas (as de cima primeiro, para dar profundidade)
        List<Map.Entry<String, VacaNoMapa>> ordem = new ArrayList<>(vacas.entrySet());
        ordem.sort((a, b) -> Double.compare(a.getValue().y, b.getValue().y));
        double k = tamanhoVaca(s);
        for (Map.Entry<String, VacaNoMapa> e : ordem) {
            VacaNoMapa v = e.getValue();
            double ax = v.x * MUNDO_W, ay = v.y * MUNDO_H;
            boolean selecionado = animalSelecionado != null && e.getKey().equals(animalSelecionado.getNome());
            boolean destaque = selecionado || e.getKey().equals(sobMouse);

            if (v.fora) {
                for (int i = 0; i < 2; i++) {
                    double f = ((tempoAnim * 0.9 + i * 0.5) % 1.0);
                    double rr = (16 + f * 34) * k;
                    gm.setColor(new Color(255, 60, 60, (int) (210 * (1 - f))));
                    gm.setStroke(new BasicStroke((float) ((3 * (1 - f) + 0.6) * k)));
                    gm.draw(new java.awt.geom.Ellipse2D.Double(ax - rr, ay - rr * 0.8, rr * 2, rr * 1.6));
                }
            }
            if (destaque) {
                double rr = 28 * k;
                gm.setColor(new Color(255, 225, 70, 220));
                gm.setStroke(new BasicStroke((float) (2.4 * k), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                        new float[]{(float) (8 * k), (float) (5 * k)}, (float) (tempoAnim * 30)));
                gm.draw(new java.awt.geom.Ellipse2D.Double(ax - rr, ay - rr * 0.8, rr * 2, rr * 1.6));
            }
            // sombra seguindo o sol
            Graphics2D gs = (Graphics2D) gm.create();
            gs.translate(ax + sol[0] * 9 * k, ay + (sol[1] * 9 + 2) * k);
            gs.rotate(v.ang + Math.PI / 2);
            gs.scale(k, k);
            gs.setColor(new Color(0, 0, 0, (int) (25 + 55 * sol[2])));
            gs.fill(new java.awt.geom.Ellipse2D.Double(-11, -19, 22, 38));
            gs.dispose();
            // vaca
            Graphics2D gc = (Graphics2D) gm.create();
            gc.translate(ax, ay);
            gc.rotate(v.ang + Math.PI / 2);
            gc.scale(k, k);
            VacaArtista.Pose pose = v.andando ? VacaArtista.Pose.ANDANDO : v.pose;
            VacaArtista.desenhar(gc, v.pelagem, pose, v.passo, v.andando, tempoAnim, v.semente);
            gc.dispose();
        }

        desenharFazendeiroNaFazenda(gm, s);

        // Copas das árvores por cima das vacas (ficam transparentes se tiver vaca embaixo)
        double vento = 0.6 + 0.4 * Math.sin(tempoAnim * 0.13);
        for (jogo.CenarioArtista.Arvore a : arvores) jogo.CenarioArtista.desenharCopa(gm, a, tempoAnim, vento);

        // Vida: partículas, borboletas, pássaros, nuvens e neblina da manhã
        efeitos.desenharParticulas(gl, visL);
        vida.desenharAr(gl, visL);
        efeitos.desenharNuvens(gl, visL);
        vida.desenharRespingosENeblina(gl, visL, efeitos.hora());
        gl.dispose();
        gm.dispose();

        // Noite: escurece e acende a luz do brinco de cada vaca
        List<jogo.EfeitosMapa.Luz> luzes = new ArrayList<>();
        for (VacaNoMapa v : vacas.values()) {
            luzes.add(new jogo.EfeitosMapa.Luz(v.x * MUNDO_W, v.y * MUNDO_H, (v.fora ? 60 : 38) * k,
                    v.fora ? new Color(255, 70, 70) : new Color(110, 255, 160)));
        }
        efeitos.desenharNoite(g2, w, h, s, -tx / s, -ty / s, luzes);

        // ── Na tela: "!" e plaquinhas com nome (sempre legíveis, sem uma em cima da outra) ──
        List<Rectangle> placas = new ArrayList<>();
        for (Map.Entry<String, VacaNoMapa> e : ordem) {
            VacaNoMapa v = e.getValue();
            double sx = tx + v.x * MUNDO_W * s, sy = ty + v.y * MUNDO_H * s;
            double meia = 20 * k * s;
            boolean selecionado = animalSelecionado != null && e.getKey().equals(animalSelecionado.getNome());
            if (v.fora) {
                double pulo = Math.abs(Math.sin(tempoAnim * 5)) * 5;
                int ix = (int) sx, iy = (int) (sy - meia - 12 - pulo);
                g2.setColor(new Color(220, 40, 40));
                g2.fillOval(ix - 8, iy - 8, 16, 16);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
                g2.drawString("!", ix - 2, iy + 5);
            }
            if (mostrarNomes || v.fora || selecionado || e.getKey().equals(sobMouse)) {
                String nome = e.getKey();
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(nome);
                int px = (int) sx - tw / 2 - 7, py = (int) (sy + meia + 2);
                Rectangle r = new Rectangle(px, py, tw + 14, 17);
                for (int tent = 0; tent < 6; tent++) {
                    boolean bate = false;
                    for (Rectangle o : placas) if (o.intersects(r)) { bate = true; break; }
                    if (!bate) break;
                    r.y += 19;
                }
                placas.add(r);
                py = r.y;
                g2.setColor(new Color(12, 16, 14, 190));
                g2.fillRoundRect(px, py, tw + 14, 17, 9, 9);
                g2.setColor(v.fora ? Tema.RED : Tema.GREEN3);
                g2.fillOval(px + 4, py + 6, 5, 5);
                g2.setColor(v.fora ? new Color(255, 150, 150) : Color.WHITE);
                g2.drawString(nome, px + 11, py + 13);
            }
        }

        if (vacas.isEmpty() && posDentro.isEmpty() && posFora.isEmpty()) {
            g2.setColor(new Color(0, 0, 0, 160));
            g2.fillRoundRect(w / 2 - 110, h / 2 - 16, 220, 32, 12, 12);
            g2.setColor(Tema.TEXT2);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
            String t = "Nenhum animal nesta fazenda";
            g2.drawString(t, w / 2 - g2.getFontMetrics().stringWidth(t) / 2, h / 2 + 5);
        }

        // Vinheta suave nas bordas
        g2.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(w / 2.0, h / 2.0), (float) Math.hypot(w, h) * 0.62f,
                new float[]{0.62f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 90)}));
        g2.fillRect(0, 0, w, h);
        g2.setClip(clip0);

        // ── HUD do jogo ───────────────────────────────────────────────────────
        // Placar: dentro | fora
        int dentro = 0, fora = 0;
        for (VacaNoMapa v : vacas.values()) { if (v.fora) fora++; else dentro++; }
        g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
        FontMetrics fm = g2.getFontMetrics();
        String t1 = dentro + " dentro", t2 = fora + " fora";
        int pw = fm.stringWidth(t1) + fm.stringWidth(t2) + 52;
        g2.setColor(new Color(8, 16, 10, 200));
        g2.fillRoundRect(10, 10, pw, 26, 13, 13);
        g2.setColor(new Color(72, 199, 72, 120));
        g2.drawRoundRect(10, 10, pw, 26, 13, 13);
        g2.setColor(Tema.GREEN3);
        g2.fillOval(20, 19, 8, 8);
        g2.setColor(Color.WHITE);
        g2.drawString(t1, 32, 27);
        int x2 = 32 + fm.stringWidth(t1) + 12;
        g2.setColor(fora > 0 ? Tema.RED : Tema.TEXT3);
        g2.fillOval(x2, 19, 8, 8);
        g2.setColor(fora > 0 ? new Color(255, 150, 150) : Tema.TEXT3);
        g2.drawString(t2, x2 + 12, 27);

        // Relógio do dia (igual ao do jogo): sol ou lua + hora + período
        String rel = efeitos.rotuloHora() + "  " + efeitos.periodo();
        int rw = fm.stringWidth(rel) + 40, rx = 10, ry = h - 36;
        g2.setColor(new Color(8, 16, 10, 200));
        g2.fillRoundRect(rx, ry, rw, 26, 13, 13);
        g2.setColor(new Color(72, 199, 72, 90));
        g2.drawRoundRect(rx, ry, rw, 26, 13, 13);
        if (efeitos.isNoite()) {
            g2.setColor(new Color(220, 228, 255));
            g2.fillOval(rx + 10, ry + 6, 14, 14);
            g2.setColor(new Color(8, 16, 10));
            g2.fillOval(rx + 15, ry + 4, 13, 13);
        } else {
            g2.setColor(new Color(255, 210, 70, 90));
            g2.fillOval(rx + 7, ry + 3, 20, 20);
            g2.setColor(new Color(255, 214, 80));
            g2.fillOval(rx + 11, ry + 7, 12, 12);
        }
        g2.setColor(Color.WHITE);
        g2.drawString(rel, rx + 32, ry + 17);

        // Selo "AO VIVO" piscando
        if (modoAoVivo) {
            double p = 0.5 + 0.5 * Math.sin(tempoAnim * 4);
            int bw = 84, bh = 26, bx = w - bw - 10, by = 10;
            g2.setColor(new Color(110, 15, 15, 210));
            g2.fillRoundRect(bx, by, bw, bh, 13, 13);
            g2.setColor(new Color(255, 80, 80, (int) (120 + 120 * p)));
            g2.drawRoundRect(bx, by, bw, bh, 13, 13);
            g2.setColor(new Color(255, 80, 80, (int) (60 * p)));
            g2.fillOval(bx + 6, by + 6, 14, 14);
            g2.setColor(new Color(255, 90, 90));
            g2.fillOval(bx + 9, by + 9, 8, 8);
            g2.setColor(Color.WHITE);
            g2.drawString("AO VIVO", bx + 26, by + 17);
        }
        String dica = "clique na vaca: ficha";
        int tw = fm.stringWidth(dica);
        g2.setColor(new Color(0, 0, 0, 140));
        g2.fillRoundRect(w - tw - 24, h - 30, tw + 14, 20, 10, 10);
        g2.setColor(Tema.TEXT2);
        g2.drawString(dica, w - tw - 17, h - 16);

        desenharBotaoMundo(g2);
        desenharNotificacoes(g2, w, h);
        g2.dispose();
    }


    // ══════════════════════════════════════════════════════════════════════════
    // MUNDO — todas as fazendas no mesmo mapa (o mesmo do simulador)
    // ══════════════════════════════════════════════════════════════════════════

    private final Backend backendRef;
    private volatile Mundo mundo = Mundo.atual();
    private boolean visaoMundo = false;
    private Consumer<Fazenda> onTrocarFazenda;
    private final Rectangle botaoMundo = new Rectangle();
    private Mundo.Lote loteSobMouse;
    /** Animais de todas as fazendas: x, y (mundo), fora (0/1), índice do lote. */
    private List<double[]> pontosMundo = new ArrayList<>();
    private List<String> nomesMundo = new ArrayList<>();
    private List<jogo.CenarioArtista.Arvore> arvoresBase = List.of();
    private boolean arvoresEspelhadas = false;

    /** Imagens dos lotes para a visão do mundo (feitas uma vez, divididas entre os mapas). */
    private static volatile java.awt.image.BufferedImage loteFazenda, loteVila, loteLivre;
    private static final Object TRAVA_MUNDO = new Object();
    private static volatile boolean preparandoMundo = false;
    private java.awt.image.BufferedImage mundoTela;
    private Object mundoTelaChave;

    /** Chamado quando o usuário clica numa fazenda do mundo (deve trocar a fazenda ativa). */
    public void setOnTrocarFazenda(Consumer<Fazenda> cb) { this.onTrocarFazenda = cb; }
    public boolean isVisaoMundo() { return visaoMundo; }

    public void setVisaoMundo(boolean sim) {
        visaoMundo = sim;
        if (sim) { carregarMundo(); prepararImagensMundo(); }
        loteSobMouse = null;
        setToolTipText(null);
        repaint();
    }

    private void alternarVisaoMundo() { setVisaoMundo(!visaoMundo); }

    /** Monta a planta do mundo com as fazendas do banco (por trás, sem travar). */
    private void carregarMundo() {
        if (backendRef == null) return;
        Fundo.carregar(() -> Mundo.montar(backendRef.fazendaService.listarTodas()), m -> {
            mundo = m;
            Mundo.usar(m);
            mundoTela = null;
            repaint();
        });
    }

    /** A fazenda ativa está com o cenário virado no mundo? (o simulador desenha igual) */
    private boolean espelho() {
        if (fazendaAtiva == null) return false;
        Mundo.Lote l = mundo.loteDaFazenda(fazendaAtiva.getId());
        return l != null && l.espelhoX;
    }

    private void prepararImagensMundo() {
        if (loteFazenda != null || preparandoMundo) return;
        preparandoMundo = true;
        Fundo.executar(() -> {
            try {
                synchronized (TRAVA_MUNDO) {
                    if (loteFazenda == null) {
                        int W = Mundo.LOTE_W, H = Mundo.LOTE_H;
                        java.awt.image.BufferedImage f = new java.awt.image.BufferedImage(W, H, java.awt.image.BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = f.createGraphics();
                        jogo.CenarioArtista.desenharChao(g, 1, false);
                        g.dispose();
                        jogo.Estacao est = jogo.Estacao.atual();
                        est.tingir(f);
                        java.awt.image.BufferedImage v = new java.awt.image.BufferedImage(W, H, java.awt.image.BufferedImage.TYPE_INT_RGB);
                        g = v.createGraphics();
                        jogo.MundoArtista.desenharVila(g, 1);
                        g.dispose();
                        est.tingir(v);
                        java.awt.image.BufferedImage l = new java.awt.image.BufferedImage(W, H, java.awt.image.BufferedImage.TYPE_INT_RGB);
                        g = l.createGraphics();
                        jogo.MundoArtista.desenharTerrenoLivre(g, 1);
                        g.dispose();
                        est.tingir(l);
                        // bordas indo para transparente: o lote se mistura com o campo em volta
                        loteVila = bordaSuave(reduzir(v, W / 4, H / 4), 12);
                        loteLivre = bordaSuave(reduzir(l, W / 4, H / 4), 22);
                        loteFazenda = bordaSuave(reduzir(f, W / 4, H / 4), 22);
                    }
                }
            } finally {
                preparandoMundo = false;
                SwingUtilities.invokeLater(this::repaint);
            }
        });
    }

    /** Copia a imagem com as bordas indo para transparente (largura b px). */
    private static java.awt.image.BufferedImage bordaSuave(java.awt.image.BufferedImage src, int b) {
        int w = src.getWidth(), h = src.getHeight();
        java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        int[] linha = new int[w];
        for (int y = 0; y < h; y++) {
            src.getRGB(0, y, w, 1, linha, 0, w);
            int dy = Math.min(y, h - 1 - y);
            for (int x = 0; x < w; x++) {
                int d = Math.min(dy, Math.min(x, w - 1 - x));
                if (d >= b) { linha[x] |= 0xff000000; continue; }
                double t = d / (double) b;
                t = t * t * (3 - 2 * t);
                linha[x] = (linha[x] & 0xffffff) | ((int) (t * 255) << 24);
            }
            out.setRGB(0, y, w, 1, linha, 0, w);
        }
        return out;
    }

    /** O campo entre as fazendas (estradas, rio, lavouras, matas), já na cor da estação. Feito por trás. */
    private static volatile java.awt.image.BufferedImage campoMundo;
    private static volatile jogo.Campo campoMundoDe;
    private static volatile boolean preparandoCampo = false;
    private static final double ESC_CAMPO = 0.125;

    private void prepararCampoMundo(Mundo m) {
        if (preparandoCampo) return;
        preparandoCampo = true;
        Fundo.executar(() -> {
            try {
                jogo.Campo c = jogo.Campo.de(m);
                if (campoMundoDe == c && campoMundo != null) return;
                jogo.Estacao est = jogo.Estacao.atual();
                int w = (int) Math.ceil(c.largura * ESC_CAMPO), h = (int) Math.ceil(c.altura * ESC_CAMPO);
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                g.scale(ESC_CAMPO, ESC_CAMPO);
                jogo.CampoArtista.desenhar(g, c, new Rectangle(0, 0, c.largura, c.altura), est);
                g.dispose();
                est.tingir(img);
                g = img.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.scale(ESC_CAMPO, ESC_CAMPO);
                for (double[] a : c.arvores) copinha(g, a[0], a[1] - 30, 30, paletaDoCampo((int) a[2], est));
                g.dispose();
                campoMundo = img;
                campoMundoDe = c;
            } finally {
                preparandoCampo = false;
                SwingUtilities.invokeLater(this::repaint);
            }
        });
    }

    private static java.awt.image.BufferedImage reduzir(java.awt.image.BufferedImage src, int w, int h) {
        java.awt.image.BufferedImage atual = src;
        while (atual.getWidth() != w || atual.getHeight() != h) {
            int nw = Math.max(w, atual.getWidth() / 2), nh = Math.max(h, atual.getHeight() / 2);
            java.awt.image.BufferedImage prox = new java.awt.image.BufferedImage(nw, nh, java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D g = prox.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(atual, 0, 0, nw, nh, null);
            g.dispose();
            atual = prox;
        }
        return atual;
    }

    // Enquadramento do mundo inteiro (cabe no painel, centralizado)
    private double escalaMundoTodo() { return Math.min(getWidth() / (double) mundo.largura(), getHeight() / (double) mundo.altura()); }
    private double mundoX() { return (getWidth() - mundo.largura() * escalaMundoTodo()) / 2; }
    private double mundoY() { return (getHeight() - mundo.altura() * escalaMundoTodo()) / 2; }

    private Mundo.Lote loteNaTela(int mx, int my) {
        double s = escalaMundoTodo();
        return mundo.loteEm((mx - mundoX()) / s, (my - mundoY()) / s);
    }

    private void cliqueNoMundo(int mx, int my) {
        Mundo.Lote l = loteNaTela(mx, my);
        if (l == null || l.tipo != Mundo.Tipo.FAZENDA) return;
        boolean jaAtiva = fazendaAtiva != null && fazendaAtiva.getId() == l.fazenda.getId();
        setVisaoMundo(false);
        if (!jaAtiva && onTrocarFazenda != null) onTrocarFazenda.accept(l.fazenda);
    }

    /** Estradas + lotes já no tamanho do painel (refeito só quando muda o tamanho ou o mundo). */
    private java.awt.image.BufferedImage mundoNaTela(int w, int h) {
        if (loteFazenda == null) { prepararImagensMundo(); return null; }
        Mundo m = mundo;
        jogo.Campo cp = jogo.Campo.de(m);
        java.awt.image.BufferedImage campo = campoMundoDe == cp ? campoMundo : null;
        if (campo == null) prepararCampoMundo(m);
        Object chave = List.of(w, h, System.identityHashCode(m), System.identityHashCode(campo));
        if (mundoTela != null && chave.equals(mundoTelaChave)) return mundoTela;
        double s = escalaMundoTodo();
        int iw = Math.max(1, (int) Math.round(m.largura() * s)), ih = Math.max(1, (int) Math.round(m.altura() * s));
        java.awt.image.BufferedImage img = getGraphicsConfiguration() != null
                ? getGraphicsConfiguration().createCompatibleImage(iw, ih)
                : new java.awt.image.BufferedImage(iw, ih, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.scale(s, s);
        if (campo != null) g.drawImage(campo, 0, 0, m.largura(), m.altura(), null);
        else jogo.MundoArtista.desenharFundo(g, m, new Rectangle(0, 0, m.largura(), m.altura()));
        jogo.Estacao est = jogo.Estacao.atual();
        List<jogo.CenarioArtista.Arvore> arvF = arvoresBase;
        for (Mundo.Lote l : m.lotes()) {
            java.awt.image.BufferedImage li = l.tipo == Mundo.Tipo.FAZENDA ? loteFazenda : l.tipo == Mundo.Tipo.CIDADE ? loteVila : loteLivre;
            Graphics2D gl = (Graphics2D) g.create();
            gl.translate(l.x0, l.y0);
            if (l.espelhoX) { gl.translate(Mundo.LOTE_W, 0); gl.scale(-1, 1); }
            gl.drawImage(li, 0, 0, Mundo.LOTE_W, Mundo.LOTE_H, null);
            gl.dispose();
            // Árvores vistas de cima (bolinhas de copa, na cor da estação)
            if (l.tipo == Mundo.Tipo.FAZENDA) {
                int i = 0;
                for (jogo.CenarioArtista.Arvore a : arvF) copinha(g, l.mx(a.copaX()), l.my(a.copaY()), a.raio(), est.paletaCopa(i++ * 37 % 100));
            } else if (l.tipo == Mundo.Tipo.CIDADE) {
                int i = 0;
                for (int[] p : jogo.MundoArtista.ARVORES_VILA) copinha(g, l.mx(p[0]), l.my(p[1] - 40), 30, est.paletaCopa(i++ * 37 % 100));
            }
        }
        g.dispose();
        mundoTela = img;
        mundoTelaChave = chave;
        return img;
    }

    /** Cor da copa de cada tipo de árvore do campo (mundo aberto: caatinga acinzentada, palmeira verde-clara). */
    private static Color[] paletaDoCampo(int tipo, jogo.Estacao est) {
        if (tipo >= jogo.Campo.ARV_PALMEIRA) return new Color[]{new Color(120, 186, 96), new Color(84, 156, 68), new Color(44, 96, 40)};
        if (tipo >= jogo.Campo.ARV_CAATINGA) return new Color[]{new Color(168, 176, 128), new Color(118, 128, 88), new Color(70, 78, 52)};
        if (tipo >= jogo.Campo.ARV_CERRADO) return new Color[]{new Color(168, 172, 100), new Color(116, 124, 64), new Color(62, 70, 36)};
        return est.paletaCopa(tipo % 100);
    }

    private static void copinha(Graphics2D g, double x, double y, double r, Color[] pal) {
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new java.awt.geom.Ellipse2D.Double(x - r + 6, y - r + 8, r * 2, r * 2));
        g.setColor(pal[2]);
        g.fill(new java.awt.geom.Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        g.setColor(pal[1]);
        g.fill(new java.awt.geom.Ellipse2D.Double(x - r * 0.85, y - r * 0.9, r * 1.6, r * 1.6));
        g.setColor(pal[0]);
        g.fill(new java.awt.geom.Ellipse2D.Double(x - r * 0.6, y - r * 0.75, r * 0.8, r * 0.8));
    }

    /** Visão do mundo: todas as fazendas, a Vila, as estradas e os animais de cada fazenda. */
    private void desenharMundo(Graphics2D g, int w, int h) {
        g.setColor(new Color(22, 44, 24));
        g.fillRect(0, 0, w, h);
        java.awt.image.BufferedImage img = mundoNaTela(w, h);
        if (img == null) {
            g.setColor(new Color(0, 0, 0, 150));
            g.fillRoundRect(w / 2 - 110, h / 2 - 16, 220, 32, 12, 12);
            g.setColor(Tema.GREENL);
            g.setFont(new Font("Segoe UI", Font.BOLD, 12));
            String t = "Preparando o mundo" + ".".repeat(1 + (int) (tempoAnim * 2.5) % 3);
            g.drawString(t, w / 2 - 70, h / 2 + 5);
            return;
        }
        double s = escalaMundoTodo(), ox = mundoX(), oy = mundoY();
        g.drawImage(img, (int) Math.round(ox), (int) Math.round(oy), null);
        Mundo m = mundo;
        Mundo.Lote ativo = fazendaAtiva != null ? m.loteDaFazenda(fazendaAtiva.getId()) : null;

        // Lote embaixo do mouse e fazenda ativa
        if (loteSobMouse != null && loteSobMouse.tipo == Mundo.Tipo.FAZENDA && loteSobMouse != ativo) {
            g.setColor(new Color(255, 255, 255, 40));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(ox + loteSobMouse.x0 * s, oy + loteSobMouse.y0 * s,
                    Mundo.LOTE_W * s, Mundo.LOTE_H * s, 10, 10));
        }
        if (ativo != null) {
            double p = 0.5 + 0.5 * Math.sin(tempoAnim * 3);
            g.setStroke(new BasicStroke(2.5f));
            g.setColor(new Color(255, 214, 70, (int) (150 + 100 * p)));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(ox + ativo.x0 * s - 3, oy + ativo.y0 * s - 3,
                    Mundo.LOTE_W * s + 6, Mundo.LOTE_H * s + 6, 12, 12));
            g.setStroke(new BasicStroke(1f));
        }

        // Animais de todas as fazendas (pontinhos; os de fora piscam em vermelho)
        int[][] cont = new int[m.lotes().size()][2];
        for (double[] p : pontosMundo) {
            double x = ox + p[0] * s, y = oy + p[1] * s;
            boolean fora = p[2] > 0;
            int li = (int) p[3];
            if (li >= 0 && li < cont.length) { cont[li][0]++; if (fora) cont[li][1]++; }
            if (fora) {
                double f = (tempoAnim * 0.9) % 1.0, rr = 4 + f * 10;
                g.setColor(new Color(255, 60, 60, (int) (200 * (1 - f))));
                g.draw(new java.awt.geom.Ellipse2D.Double(x - rr, y - rr, rr * 2, rr * 2));
            }
            g.setColor(new Color(0, 0, 0, 120));
            g.fill(new java.awt.geom.Ellipse2D.Double(x - 4, y - 3, 9, 9));
            g.setColor(fora ? new Color(255, 90, 90) : Color.WHITE);
            g.fill(new java.awt.geom.Ellipse2D.Double(x - 3.5, y - 3.5, 7, 7));
        }

        // Nome de cada lote com o resumo
        for (Mundo.Lote l : m.lotes()) {
            double cx = ox + l.centroX() * s, cy = oy + (l.y0 + 160) * s;
            String nome = l.nome();
            String sub = switch (l.tipo) {
                case FAZENDA -> cont[l.indice][0] + (cont[l.indice][0] == 1 ? " animal" : " animais")
                        + (l.bioma != null ? "  ·  " + l.bioma.nome : "")   // mundo aberto: o bioma da fazenda
                        + (cont[l.indice][1] > 0 ? "  ·  " + cont[l.indice][1] + " fora!" : "");
                case CIDADE -> "mercado · loja · veterinário";
                case LIVRE -> "à venda";
            };
            boolean eAtivo = l == ativo;
            Font f1 = new Font("Segoe UI", Font.BOLD, 12), f2 = new Font("Segoe UI", Font.PLAIN, 10);
            FontMetrics m1 = g.getFontMetrics(f1), m2 = g.getFontMetrics(f2);
            int bw = Math.max(m1.stringWidth(nome), m2.stringWidth(sub)) + 20, bh = 34;
            int bx = (int) cx - bw / 2, by = (int) cy;
            Color borda = eAtivo ? new Color(255, 214, 70) : l.tipo == Mundo.Tipo.CIDADE ? new Color(240, 150, 110)
                    : l.tipo == Mundo.Tipo.LIVRE ? new Color(200, 200, 200) : new Color(120, 230, 150);
            g.setColor(new Color(10, 14, 12, 205));
            g.fillRoundRect(bx, by, bw, bh, 12, 12);
            g.setColor(borda);
            g.setStroke(new BasicStroke(eAtivo ? 2f : 1f));
            g.drawRoundRect(bx, by, bw, bh, 12, 12);
            g.setStroke(new BasicStroke(1f));
            g.setFont(f1);
            g.setColor(Color.WHITE);
            g.drawString(nome, (int) cx - m1.stringWidth(nome) / 2, by + 15);
            g.setFont(f2);
            g.setColor(l.tipo == Mundo.Tipo.FAZENDA && cont[l.indice][1] > 0 ? new Color(255, 130, 120) : Tema.TEXT2);
            g.drawString(sub, (int) cx - m2.stringWidth(sub) / 2, by + 28);
        }

        // Fazendeiro do jogo
        if (fazendeiro != null) {
            double fx = ox + fazendeiro.x * s, fy = oy + fazendeiro.y * s;
            double pul = 0.5 + 0.5 * Math.sin(tempoAnim * 4);
            g.setColor(new Color(255, 214, 70, (int) (60 + 60 * pul)));
            g.fill(new java.awt.geom.Ellipse2D.Double(fx - 12, fy - 12, 24, 24));
            g.setColor(new Color(60, 35, 0));
            g.fill(new java.awt.geom.Ellipse2D.Double(fx - 7, fy - 7, 14, 14));
            g.setColor(new Color(255, 214, 70));
            g.fill(new java.awt.geom.Ellipse2D.Double(fx - 5.5, fy - 5.5, 11, 11));
            rotuloFazendeiro(g, fx, fy + 28, 1);   // embaixo do ponto (em cima fica o nome da fazenda)
        }


        // Dica embaixo
        g.setFont(new Font("Segoe UI", Font.BOLD, 11));
        String dica = "clique numa fazenda para entrar nela";
        int tw = g.getFontMetrics().stringWidth(dica);
        g.setColor(new Color(0, 0, 0, 150));
        g.fillRoundRect(w - tw - 24, h - 30, tw + 14, 20, 10, 10);
        g.setColor(Tema.TEXT2);
        g.drawString(dica, w - tw - 17, h - 16);

        // Selo "AO VIVO"
        if (modoAoVivo) {
            double p = 0.5 + 0.5 * Math.sin(tempoAnim * 4);
            int bw = 84, bh = 26, bx = w - bw - 10, by = 10;
            g.setColor(new Color(110, 15, 15, 210));
            g.fillRoundRect(bx, by, bw, bh, 13, 13);
            g.setColor(new Color(255, 80, 80, (int) (120 + 120 * p)));
            g.drawRoundRect(bx, by, bw, bh, 13, 13);
            g.setColor(new Color(255, 90, 90));
            g.fillOval(bx + 9, by + 9, 8, 8);
            g.setColor(Color.WHITE);
            g.drawString("AO VIVO", bx + 26, by + 17);
        }
    }

    /** Botão "Ver mundo" / "Voltar à fazenda" (canto de cima, à esquerda). */
    private void desenharBotaoMundo(Graphics2D g) {
        String t = visaoMundo ? "Voltar à fazenda" : "Ver mundo";
        g.setFont(new Font("Segoe UI", Font.BOLD, 11));
        FontMetrics fm = g.getFontMetrics();
        int bw = fm.stringWidth(t) + 40, bh = 26, bx = 10, by = visaoMundo ? 10 : 42;
        botaoMundo.setBounds(bx, by, bw, bh);
        boolean sob = getMousePosition() != null && botaoMundo.contains(getMousePosition());
        g.setColor(sob ? new Color(30, 60, 36, 230) : new Color(8, 16, 10, 210));
        g.fillRoundRect(bx, by, bw, bh, 13, 13);
        g.setColor(new Color(255, 214, 70, sob ? 230 : 150));
        g.drawRoundRect(bx, by, bw, bh, 13, 13);
        // Globo (círculo com meridiano e linha do equador)
        int gx = bx + 11, gy = by + 6;
        g.setColor(new Color(120, 200, 255));
        g.fillOval(gx, gy, 14, 14);
        g.setColor(new Color(80, 190, 110));
        g.fillOval(gx + 2, gy + 3, 6, 5);
        g.fillOval(gx + 7, gy + 8, 5, 4);
        g.setColor(new Color(255, 255, 255, 160));
        g.drawOval(gx, gy, 14, 14);
        g.drawOval(gx + 4, gy, 6, 14);
        g.drawLine(gx, gy + 7, gx + 14, gy + 7);
        g.setColor(Color.WHITE);
        g.drawString(t, bx + 31, by + 17);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Notificações (da V1)
    // ══════════════════════════════════════════════════════════════════════════

    private void desenharNotificacoes(Graphics2D g, int w, int h) {
        notificacoes.removeIf(Notificacao::expirou);
        int baseY = h - 28;
        for (int i = notificacoes.size() - 1; i >= 0; i--) {
            notificacoes.get(i).desenhar(g, 16, baseY);
            baseY -= 44;
        }
    }

    private static class Notificacao {
        private final String texto;
        private final Color  cor;
        private final long   criado;
        private static final long DURACAO = 4000;

        Notificacao(String texto, Color cor) {
            this.texto  = texto;
            this.cor    = cor;
            this.criado = System.currentTimeMillis();
        }

        boolean expirou() { return System.currentTimeMillis() - criado > DURACAO; }

        void desenhar(Graphics2D g, int x, int y) {
            long age = System.currentTimeMillis() - criado;
            float al = age < 300 ? age / 300f
                     : age > DURACAO - 500 ? (DURACAO - age) / 500f : 1f;
            al = Math.max(0, Math.min(1, al));

            Font f = new Font("SansSerif", Font.BOLD, 12);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(texto), pw = tw + 24, ph = 28;
            int bx = x, by = y - ph;

            g.setColor(new Color(20, 22, 26, (int)(210 * al)));
            g.fillRoundRect(bx, by, pw, ph, 8, 8);

            Stroke s = g.getStroke();
            g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int)(190 * al)));
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(bx, by, pw, ph, 8, 8);
            g.setStroke(s);

            // Barra colorida lateral
            g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), (int)(230 * al)));
            g.fillRoundRect(bx, by + 4, 4, ph - 8, 3, 3);

            g.setColor(new Color(230, 230, 220, (int)(225 * al)));
            g.drawString(texto, bx + 12, by + ph / 2 + fm.getAscent() / 2 - 2);
        }
    }
}
