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
    private static final double[][] POSICOES_DENTRO = {
        {0.22,0.38},{0.48,0.50},{0.63,0.28},{0.38,0.62},
        {0.54,0.70},{0.30,0.55},{0.70,0.55},{0.58,0.35},
        {0.42,0.42},{0.25,0.65},{0.68,0.45},{0.50,0.30}
    };
    private static final double[][] POSICOES_FORA = {
        {0.90,0.16},{0.04,0.84},{0.92,0.80},{0.05,0.12}
    };
    private static final double[][] TRILHA = {
        {0.90,0.16},{0.86,0.20},{0.82,0.25},{0.77,0.28},{0.72,0.32}
    };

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
                mostrarNomes = !mostrarNomes;
                repaint();
            }
        });
        setToolTipText("Clique para mostrar/ocultar nomes");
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
                rel[0] = Math.max(0.02, Math.min(0.98, rel[0]));
                rel[1] = Math.max(0.02, Math.min(0.98, rel[1]));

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

        return new double[]{ 0.5 + nx * 0.40, 0.5 + ny * 0.40 };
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
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        for (VacaNoMapa v : vacas.values()) {
            // Sem o simulador ligado, as vacas passeiam devagar perto do seu lugar
            if (!modoAoVivo) {
                v.troca -= dt;
                if (v.troca <= 0) {
                    double r = v.fora ? 0.015 : 0.05;
                    v.alvoX = v.ancX + (rnd.nextDouble() - 0.5) * r * 2;
                    v.alvoY = v.ancY + (rnd.nextDouble() - 0.5) * r * 2;
                    v.troca = 3 + rnd.nextDouble() * 5;
                    int p = rnd.nextInt(10);
                    v.pose = p < 3 ? VacaArtista.Pose.COMENDO : p < 4 ? VacaArtista.Pose.DESCANSANDO : VacaArtista.Pose.ANDANDO;
                }
            }
            double dx = (v.alvoX - v.x) * w, dy = (v.alvoY - v.y) * h;
            double dist = Math.hypot(dx, dy);
            double vel = modoAoVivo ? Math.max(20, dist * 1.2) : 14;   // pixels por segundo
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

    /** Desenha o pasto uma vez (e de novo só se o tamanho do mapa mudar). */
    private volatile String fundoPedido = "";

    /** Pasto pronto do tamanho certo; se ainda não existe, é desenhado por trás (a tela não trava). */
    private java.awt.image.BufferedImage fundo(int w, int h) {
        if (fundoCache != null && fundoCache.getWidth() == w && fundoCache.getHeight() == h) return fundoCache;
        String pedido = w + "x" + h;
        if (!pedido.equals(fundoPedido)) {
            fundoPedido = pedido;
            Fundo.executar(() -> {
                java.awt.image.BufferedImage img = gerarFundo(w, h);
                SwingUtilities.invokeLater(() -> {
                    if (pedido.equals(fundoPedido)) { fundoCache = img; repaint(); }
                });
            });
        }
        return fundoCache; // o anterior (esticado) ou null enquanto desenha
    }

    private java.awt.image.BufferedImage gerarFundo(int w, int h) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(11);

        // Grama com manchas suaves (ruído em baixa resolução ampliado)
        int lw = w / 10 + 2, lh = h / 10 + 2;
        java.awt.image.BufferedImage baixa = new java.awt.image.BufferedImage(lw, lh, java.awt.image.BufferedImage.TYPE_INT_RGB);
        double[][] ruido = new double[lh / 4 + 3][lw / 4 + 3];
        for (double[] linha : ruido) for (int i = 0; i < linha.length; i++) linha[i] = r.nextDouble();
        for (int y = 0; y < lh; y++) for (int x = 0; x < lw; x++) {
            double fx = x / 4.0, fy = y / 4.0;
            int ix = (int) fx, iy = (int) fy;
            double tx = fx - ix, ty = fy - iy;
            tx = tx * tx * (3 - 2 * tx); ty = ty * ty * (3 - 2 * ty);
            double n = (ruido[iy][ix] * (1 - tx) + ruido[iy][ix + 1] * tx) * (1 - ty)
                     + (ruido[iy + 1][ix] * (1 - tx) + ruido[iy + 1][ix + 1] * tx) * ty;
            Color c = Tema.misturar(new Color(56, 118, 46), new Color(116, 174, 70), n);
            baixa.setRGB(x, y, c.getRGB());
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(baixa, -10, -10, lw * 10, lh * 10, null);
        // Folhinhas de grama
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < w * h / 60; i++) {
            double x = r.nextDouble() * w, y = r.nextDouble() * h;
            g.setColor(r.nextBoolean() ? new Color(150, 205, 100, 150) : new Color(36, 86, 34, 150));
            g.draw(new java.awt.geom.Line2D.Double(x, y, x + (r.nextDouble() - 0.5) * 2.5, y - 3 - r.nextDouble() * 3));
        }
        // Caminho de terra
        java.awt.geom.Path2D cam = new java.awt.geom.Path2D.Double();
        cam.moveTo(-10, h * 0.78);
        cam.curveTo(w * 0.3, h * 0.70, w * 0.55, h * 0.92, w + 10, h * 0.80);
        g.setStroke(new BasicStroke(30, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(120, 120, 64, 90));
        g.draw(cam);
        g.setStroke(new BasicStroke(22, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(170, 134, 86));
        g.draw(cam);
        g.setStroke(new BasicStroke(10, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(194, 162, 112, 150));
        g.draw(cam);
        // Lago no canto
        double lx = w * 0.80, ly = h * 0.22, lrx = w * 0.10, lry = h * 0.09;
        java.awt.geom.Ellipse2D lago = new java.awt.geom.Ellipse2D.Double(lx - lrx, ly - lry, lrx * 2, lry * 2);
        g.setStroke(new BasicStroke(14));
        g.setColor(new Color(204, 182, 132));
        g.draw(lago);
        g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(lx, ly), (float) lrx,
            new float[]{0f, 1f}, new Color[]{new Color(30, 96, 166), new Color(84, 176, 214)}));
        g.fill(lago);
        g.setColor(new Color(255, 255, 255, 60));
        g.fill(new java.awt.geom.Ellipse2D.Double(lx - lrx * 0.6, ly - lry * 0.7, lrx * 0.8, lry * 0.4));
        // Flores
        Color[] cores = {new Color(244, 90, 130), new Color(255, 214, 70), new Color(186, 120, 230), new Color(250, 250, 250)};
        for (int i = 0; i < 90; i++) {
            double x = r.nextDouble() * w, y = r.nextDouble() * h;
            g.setColor(cores[r.nextInt(cores.length)]);
            g.fill(new java.awt.geom.Ellipse2D.Double(x, y, 3, 3));
        }
        // Cerca de madeira acompanhando o limite da área
        int m = 18;
        java.awt.geom.RoundRectangle2D lim = new java.awt.geom.RoundRectangle2D.Double(m, m, w - m * 2, h - m * 2, 26, 26);
        g.setColor(new Color(0, 0, 0, 60));
        g.setStroke(new BasicStroke(3.4f));
        g.draw(new java.awt.geom.RoundRectangle2D.Double(m + 1, m + 4, w - m * 2, h - m * 2, 26, 26));
        g.setColor(new Color(132, 90, 48));
        g.setStroke(new BasicStroke(3f));
        g.draw(lim);
        g.setColor(new Color(168, 122, 70));
        g.setStroke(new BasicStroke(1f));
        g.draw(lim);
        java.awt.geom.PathIterator it = lim.getPathIterator(null, 1.0);
        double[] c = new double[6];
        double px = Double.NaN, py = 0, acum = 0;
        while (!it.isDone()) {
            int tipo = it.currentSegment(c);
            if (tipo != java.awt.geom.PathIterator.SEG_CLOSE) {
                if (!Double.isNaN(px)) acum += Math.hypot(c[0] - px, c[1] - py);
                if (Double.isNaN(px) || acum >= 34) {
                    acum = 0;
                    g.setColor(new Color(0, 0, 0, 70));
                    g.fill(new java.awt.geom.Ellipse2D.Double(c[0] - 3, c[1], 9, 5));
                    g.setPaint(new GradientPaint((float) c[0] - 3, 0, new Color(168, 122, 70), (float) c[0] + 3, 0, new Color(86, 56, 28)));
                    g.fill(new java.awt.geom.RoundRectangle2D.Double(c[0] - 3, c[1] - 9, 6, 11, 3, 3));
                }
                px = c[0]; py = c[1];
            }
            it.next();
        }
        // Árvores fora da cerca (cantos e bordas)
        double[][] arv = {{0.03, 0.10}, {0.97, 0.06}, {0.02, 0.55}, {0.98, 0.50}, {0.05, 0.96}, {0.95, 0.95},
            {0.30, 0.02}, {0.62, 0.02}, {0.45, 0.99}, {0.75, 0.99}, {0.18, 0.99}};
        for (double[] a : arv) desenharArvore(g, a[0] * w, a[1] * h, 16 + r.nextInt(10), r);
        // Vinheta
        int b = 50;
        Color c0 = new Color(0, 0, 0, 90), c1 = new Color(0, 0, 0, 0);
        g.setPaint(new GradientPaint(0, 0, c0, 0, b, c1));         g.fillRect(0, 0, w, b);
        g.setPaint(new GradientPaint(0, h, c0, 0, h - b, c1));     g.fillRect(0, h - b, w, b);
        g.setPaint(new GradientPaint(0, 0, c0, b, 0, c1));         g.fillRect(0, 0, b, h);
        g.setPaint(new GradientPaint(w, 0, c0, w - b, 0, c1));     g.fillRect(w - b, 0, b, h);
        g.dispose();
        return img;
    }

    private static void desenharArvore(Graphics2D g, double x, double y, double r, Random rnd) {
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new java.awt.geom.Ellipse2D.Double(x - r * 0.9 + 6, y - r * 0.4 + 8, r * 2, r * 1.1));
        boolean ipe = rnd.nextInt(5) == 0;
        Color claro = ipe ? new Color(255, 230, 110) : new Color(124, 188, 84);
        Color medio = ipe ? new Color(230, 180, 40) : new Color(52, 120, 50);
        Color escuro = ipe ? new Color(150, 100, 20) : new Color(22, 70, 34);
        for (int i = 0; i < 6; i++) {
            double a = i * 1.05, d = i == 0 ? 0 : r * 0.45;
            double bx = x + Math.cos(a) * d, by = y + Math.sin(a) * d, br = r * (0.5 + rnd.nextDouble() * 0.2);
            g.setColor(Tema.misturar(escuro, Color.BLACK, 0.3));
            g.fill(new java.awt.geom.Ellipse2D.Double(bx - br - 1, by - br - 1, br * 2 + 2, br * 2 + 2));
            g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(bx - br * 0.4, by - br * 0.5), (float) (br * 1.5),
                new float[]{0f, 0.55f, 1f}, new Color[]{claro, medio, escuro}));
            g.fill(new java.awt.geom.Ellipse2D.Double(bx - br, by - br, br * 2, br * 2));
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g2 = (Graphics2D) g0.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,      RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,    RenderingHints.VALUE_STROKE_PURE);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) { g2.dispose(); return; }

        // Pasto (feito uma vez) com cantos arredondados
        Shape clip0 = g2.getClip();
        g2.clip(new java.awt.geom.RoundRectangle2D.Double(0, 0, w, h, 14, 14));
        java.awt.image.BufferedImage pasto = fundo(w, h);
        if (pasto != null) g2.drawImage(pasto, 0, 0, w, h, null);
        else { g2.setPaint(new GradientPaint(0, 0, new Color(70, 134, 56), 0, h, new Color(52, 110, 44))); g2.fillRect(0, 0, w, h); }

        // Limite da área (linha brilhante tracejada andando)
        int m = 18;
        g2.setColor(new Color(0, 220, 200, 40));
        g2.setStroke(new BasicStroke(6f));
        g2.drawRoundRect(m, m, w - m * 2, h - m * 2, 26, 26);
        g2.setColor(new Color(120, 255, 230, 190));
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10,
            new float[]{10, 7}, (float) (tempoAnim * 14)));
        g2.drawRoundRect(m, m, w - m * 2, h - m * 2, 26, 26);

        // Trilha do animal fora (modo estático)
        if (!modoAoVivo && !posFora.isEmpty()) {
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10, new float[]{4, 5}, 0));
            for (int i = 0; i < TRILHA.length - 1; i++) {
                g2.setColor(new Color(255, 90, 90, 60 + i * 35));
                g2.drawLine((int) (TRILHA[i][0] * w), (int) (TRILHA[i][1] * h),
                            (int) (TRILHA[i + 1][0] * w), (int) (TRILHA[i + 1][1] * h));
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

        // Vacas (as de cima primeiro, para dar profundidade)
        List<Map.Entry<String, VacaNoMapa>> ordem = new ArrayList<>(vacas.entrySet());
        ordem.sort((a, b) -> Double.compare(a.getValue().y, b.getValue().y));
        double escala = Math.max(0.55, Math.min(1.0, Math.min(w, h) / 520.0));
        for (Map.Entry<String, VacaNoMapa> e : ordem) {
            VacaNoMapa v = e.getValue();
            double ax = v.x * w, ay = v.y * h;
            boolean selecionado = animalSelecionado != null && e.getKey().equals(animalSelecionado.getNome());

            if (v.fora) {
                for (int k = 0; k < 2; k++) {
                    double f = ((tempoAnim * 0.9 + k * 0.5) % 1.0);
                    double rr = (14 + f * 30) * escala;
                    g2.setColor(new Color(255, 60, 60, (int) (210 * (1 - f))));
                    g2.setStroke(new BasicStroke((float) (3 * (1 - f) + 0.6)));
                    g2.draw(new java.awt.geom.Ellipse2D.Double(ax - rr, ay - rr * 0.8, rr * 2, rr * 1.6));
                }
            }
            if (selecionado) {
                double rr = 26 * escala;
                g2.setColor(new Color(255, 225, 70, 220));
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f,
                    new float[]{8f, 5f}, (float) (tempoAnim * 30)));
                g2.draw(new java.awt.geom.Ellipse2D.Double(ax - rr, ay - rr * 0.8, rr * 2, rr * 1.6));
            }
            // sombra
            Graphics2D gs = (Graphics2D) g2.create();
            gs.translate(ax + 4, ay + 5);
            gs.rotate(v.ang + Math.PI / 2);
            gs.scale(escala, escala);
            gs.setColor(new Color(0, 0, 0, 60));
            gs.fill(new java.awt.geom.Ellipse2D.Double(-11, -19, 22, 38));
            gs.dispose();
            // vaca
            Graphics2D gc = (Graphics2D) g2.create();
            gc.translate(ax, ay);
            gc.rotate(v.ang + Math.PI / 2);
            gc.scale(escala, escala);
            VacaArtista.Pose pose = v.andando ? VacaArtista.Pose.ANDANDO : v.pose;
            VacaArtista.desenhar(gc, v.pelagem, pose, v.passo, v.andando, tempoAnim, v.semente);
            gc.dispose();
            // "!" pulando em cima da vaca fora da área
            if (v.fora) {
                double pulo = Math.abs(Math.sin(tempoAnim * 5)) * 5;
                int ix = (int) ax, iy = (int) (ay - 30 * escala - pulo);
                g2.setColor(new Color(220, 40, 40));
                g2.fillOval(ix - 8, iy - 8, 16, 16);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
                g2.drawString("!", ix - 2, iy + 5);
            }
            // plaquinha com nome
            if (mostrarNomes || v.fora || selecionado) {
                String nome = e.getKey();
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(nome);
                int px = (int) ax - tw / 2 - 7, py = (int) (ay + 20 * escala);
                g2.setColor(new Color(12, 16, 14, 190));
                g2.fillRoundRect(px, py, tw + 14, 17, 9, 9);
                g2.setColor(v.fora ? Tema.RED : Tema.GREEN3);
                g2.fillOval(px + 4, py + 6, 5, 5);
                g2.setColor(v.fora ? new Color(255, 150, 150) : Color.WHITE);
                g2.drawString(nome, px + 11, py + 13);
            }
        }

        // Sombras de nuvens passando
        for (int i = 0; i < 3; i++) {
            double cx = ((tempoAnim * 9 + i * w / 2.2) % (w + 400)) - 200;
            double cy = h * (0.25 + i * 0.28);
            g2.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(cx, cy), 160f,
                new float[]{0f, 1f}, new Color[]{new Color(0, 20, 0, 45), new Color(0, 20, 0, 0)}));
            g2.fill(new java.awt.geom.Ellipse2D.Double(cx - 160, cy - 90, 320, 180));
        }
        g2.setClip(clip0);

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
        } else {
            String dica = "clique: mostrar nomes";
            int tw = fm.stringWidth(dica);
            g2.setColor(new Color(0, 0, 0, 140));
            g2.fillRoundRect(w - tw - 24, h - 30, tw + 14, 20, 10, 10);
            g2.setColor(Tema.TEXT2);
            g2.drawString(dica, w - tw - 17, h - 16);
        }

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
