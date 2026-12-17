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
                    arvoresMundo = jogo.CenarioArtista.criarArvores(1);
                    chaoMundo = img;
                }
            }
            SwingUtilities.invokeLater(() -> {
                // Cada mapa tem suas árvores (a transparência da copa é de cada um)
                arvores = jogo.CenarioArtista.criarArvores(1);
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
        efeitos.setHora(horaReal());
        List<jogo.EfeitosMapa.Bicho> bichos = new ArrayList<>();
        for (VacaNoMapa v : vacas.values()) {
            String estado = v.fora ? "FORA_DA_AREA"
                    : v.andando ? "ANDANDO"
                    : v.pose == VacaArtista.Pose.COMENDO ? "COMENDO"
                    : v.pose == VacaArtista.Pose.DESCANSANDO ? "DESCANSANDO" : "PARADA";
            bichos.add(new jogo.EfeitosMapa.Bicho(v.x * MUNDO_W, v.y * MUNDO_H, v.andando ? 1.2 : 0, estado));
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
        g2.drawImage(chao, (int) Math.round(tx), (int) Math.round(ty), null);

        // ── Mundo (mesmas coordenadas do simulador) ───────────────────────────
        Graphics2D gm = (Graphics2D) g2.create();
        gm.translate(tx, ty);
        gm.scale(s, s);
        Rectangle vis = new Rectangle((int) (-tx / s) - 60, (int) (-ty / s) - 60, (int) (w / s) + 120, (int) (h / s) + 120);
        vida.desenharChaoMolhado(gm, vis);
        efeitos.desenharChao(gm, vis);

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

        // Copas das árvores por cima das vacas (ficam transparentes se tiver vaca embaixo)
        double vento = 0.6 + 0.4 * Math.sin(tempoAnim * 0.13);
        for (jogo.CenarioArtista.Arvore a : arvores) jogo.CenarioArtista.desenharCopa(gm, a, tempoAnim, vento);

        // Vida: partículas, borboletas, pássaros, nuvens e neblina da manhã
        efeitos.desenharParticulas(gm, vis);
        vida.desenharAr(gm, vis);
        efeitos.desenharNuvens(gm, vis);
        vida.desenharRespingosENeblina(gm, vis, efeitos.hora());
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

        desenharNotificacoes(g2, w, h);
        g2.dispose();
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
