package jogo;
// Copiado do SIRATECH-SIMULADOR (mesmo campo no jogo e no sistema).

import backend.Mundo;
import backend.Mundo.Bioma;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Campo — o mundo aberto entre as fazendas e a Vila: estradas de terra que serpenteiam da Vila
 * até cada fazenda, trilhas, rio com pontes, lagoas, plantações, pastos, capões de mata,
 * casinhas velhas e o chão de cada bioma (cerrado, mata atlântica, pantanal, serra, pampa e caatinga).
 *
 * Só a planta (onde fica cada coisa), em coordenadas do mundo. Sai sempre igual para o mesmo
 * mundo (semente fixa), no simulador e no sistema. Quem desenha é o CampoArtista.
 * Copiado igual no SIRATECH (sistema), pacote jogo.
 */
public final class Campo {

    // ── Tipos ─────────────────────────────────────────────────────────────────
    public record Estrada(Path2D caminho, double largura, boolean principal) {}
    public record Ponte(double cx, double cy, double angulo, double comprimento, double largura) {
        public Shape forma() {
            AffineTransform t = AffineTransform.getRotateInstance(angulo, cx, cy);
            return t.createTransformedShape(new Rectangle2D.Double(cx - comprimento / 2, cy - largura / 2, comprimento, largura));
        }
    }
    public enum Cultura { MILHO, SOJA, CANA, CAFE }
    public record Lavoura(Rectangle2D r, Cultura cultura, boolean deitada, long semente) {}
    /** Pasto cercado; porteira = lado (0 cima, 1 direita, 2 baixo, 3 esquerda) e posição ao longo dele. */
    public record Pasto(Rectangle2D r, int ladoPorteira, double posPorteira, long semente) {}
    public record Lagoa(Shape forma, double cx, double cy) {}
    public record Casa(double x, double y, double w, double h, long semente) {}
    /** Coisas pequenas: 0 pedra, 1 toco, 2 fardo de feno, 3 espantalho, 4 flores, 5 mato alto, 6 colina (só sombra). */
    public record Coisa(int tipo, double x, double y, double tam, long semente) {
        /** Pedra grande: é um pedregulho que o jogo deixa quebrar (desenhado e bloqueado à parte, no jogo). */
        public boolean pedregulho() { return tipo == PEDRA && tam >= 17; }
    }

    public static final int PEDRA = 0, TOCO = 1, FENO = 2, ESPANTALHO = 3, FLORES = 4, MATO = 5, COLINA = 6, MOITA = 7;
    /** Etapa 9: cupinzeiro (cerrado), rochedo (serra) e folhas secas (chão da mata, só enfeite). */
    public static final int CUPIM = 8, ROCHA = 9, FOLHAS = 10;
    /** Mundo aberto: mandacaru (caatinga, não dá para passar), touceira de brejo (pantanal) e capim baixo do pampa. */
    public static final int CACTO = 11, BREJO = 12, CAPIM = 13;

    /** Tipos de árvore do campo: 0..99 comum, 1000+ mata, 2000+ cerrado, 3000+ caatinga, 4000+ palmeira (pantanal). */
    public static final int ARV_MATA = 1000, ARV_CERRADO = 2000, ARV_CAATINGA = 3000, ARV_PALMEIRA = 4000;

    /**
     * As regiões do mundo aberto (uma para cada bioma). Cada uma tem a sua parada no fim da estrada,
     * na beira do mapa; a área do bioma em volta das fazendas também conta como a região.
     */
    public enum Regiao {
        MATA("Mata Atlântica", "madeira nobre, araçá e cogumelos · veados"),
        LAGO("Pantanal", "lago grande com píer, lagoas e brejos · capivaras"),
        SERRA("Serra", "pedras com minério e o mirante"),
        CERRADO("Cerrado", "pequi, canela-de-ema e mel do mato · seriemas"),
        PAMPA("Pampa", "campo nativo aberto · o capim cresce rápido"),
        CAATINGA("Caatinga", "mandacaru, pedras e chão seco");
        public final String nome, desc;
        Regiao(String nome, String desc) { this.nome = nome; this.desc = desc; }

        /** A região de cada bioma. */
        public static Regiao de(Bioma b) {
            if (b == null) return null;
            return switch (b) {
                case MATA -> MATA; case PANTANAL -> LAGO; case SERRA -> SERRA;
                case CERRADO -> CERRADO; case PAMPA -> PAMPA; case CAATINGA -> CAATINGA;
            };
        }
        public Bioma bioma() {
            return switch (this) {
                case MATA -> Bioma.MATA; case LAGO -> Bioma.PANTANAL; case SERRA -> Bioma.SERRA;
                case CERRADO -> Bioma.CERRADO; case PAMPA -> Bioma.PAMPA; case CAATINGA -> Bioma.CAATINGA;
            };
        }
    }

    // ── Planta ────────────────────────────────────────────────────────────────
    public final Mundo mundo;
    public final int largura, altura;
    public final List<Estrada> estradas = new ArrayList<>();
    public final List<Ponte> pontes = new ArrayList<>();
    public Shape rio;                       // água do rio (null se o mundo for estreito demais)
    public final List<Lagoa> lagoas = new ArrayList<>();
    public final List<Lavoura> lavouras = new ArrayList<>();
    public final List<Pasto> pastos = new ArrayList<>();
    public final List<Casa> casas = new ArrayList<>();
    public final List<Coisa> coisas = new ArrayList<>();
    /** Árvores soltas e de bosque: {x, y (pé do tronco), tipo} (ver ARV_*). */
    public final List<double[]> arvores = new ArrayList<>();
    /** Mata fechada na borda do mundo e nos capões (não dá para entrar). */
    public Shape mata;

    /** Faixa de cada região na beira do mapa (onde ficam a parada, os bichos e o nome no mapa). */
    public final java.util.EnumMap<Regiao, Rectangle2D> regioes = new java.util.EnumMap<>(Regiao.class);
    /** Ponto de parada de cada região (clareira no fim da estrada). */
    public final java.util.EnumMap<Regiao, double[]> paradas = new java.util.EnumMap<>(Regiao.class);
    /** Lago grande (no pantanal, a leste) e o píer de madeira que entra nele. */
    public Shape lagoGrande;
    public final List<Rectangle2D> piers = new ArrayList<>();
    /** Mirante da serra (de onde se vê tudo) e a colmeia do mato no cerrado: {x, y}. */
    public double[] mirante, colmeia;
    /** Tamanho do miolo (onde ficam os lotes) e a largura da beira (o anel). */
    public final int largDentro, altDentro, anel;

    /** Formas das estradas (onde se pode pisar com certeza, junto com as pontes). */
    private final List<Shape> formasEstradas = new ArrayList<>();

    private static final int CEL = 100;
    private boolean[][] ocupado;           // grade de 100 px para espalhar as coisas sem encavalar
    private int gw, gh;
    private final int gW, gH;

    // ── Mapa dos biomas ───────────────────────────────────────────────────────
    /** Célula do mapa de biomas (px do mundo). */
    public static final int BC = 32;
    private byte[] biomaGrade;             // 0 = campo comum (transição da Vila), 1.. = Bioma.ordinal() + 1
    private int bgw, bgh;
    /** Sementes dos biomas: {x, y, código}. */
    private final List<double[]> sementes = new ArrayList<>();
    private static final Bioma[] BIOMAS = Bioma.values();

    private Campo(Mundo m) {
        this.mundo = m;
        this.largura = m.largura();
        this.altura = m.altura();
        this.largDentro = m.larguraDentro();
        this.altDentro = m.alturaDentro();
        this.anel = Mundo.ANEL;
        this.gW = largura;
        this.gH = altura;
        this.gw = (gW + CEL - 1) / CEL;
        this.gh = (gH + CEL - 1) / CEL;
    }

    private static Campo cache;

    /** O campo deste mundo (feito uma vez e guardado). */
    public static synchronized Campo de(Mundo m) {
        if (cache != null && cache.mundo == m) return cache;
        Campo c = new Campo(m);
        c.montar();
        cache = c;
        return c;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Montagem
    // ══════════════════════════════════════════════════════════════════════════

    private void montar() {
        Random r = new Random(7919L * mundo.lotes().size() + 31L * gW + gH);
        ocupado = new boolean[gh][gw];
        // Lotes e a beira do mundo não recebem nada
        for (Mundo.Lote l : mundo.lotes()) marcar(new Rectangle2D.Double(l.x0 - 60, l.y0 - 60, Mundo.LOTE_W + 120, Mundo.LOTE_H + 120));
        int borda = 300;
        marcar(new Rectangle2D.Double(0, 0, gW, borda));
        marcar(new Rectangle2D.Double(0, gH - borda, gW, borda));
        marcar(new Rectangle2D.Double(0, 0, borda, gH));
        marcar(new Rectangle2D.Double(gW - borda, 0, borda, gH));
        // cantos que continuam mata fechada (noroeste e sudeste)
        double a = anel, iw = largDentro, ih = altDentro;
        for (double[] c : new double[][]{{0, 0}, {a + iw, a + ih}})
            marcar(new Rectangle2D.Double(c[0] - 120, c[1] - 120, a + 240, a + 240));

        regioes.put(Regiao.MATA, new Rectangle2D.Double(a, 0, iw, a));
        regioes.put(Regiao.SERRA, new Rectangle2D.Double(a, a + ih, iw, a));
        regioes.put(Regiao.CERRADO, new Rectangle2D.Double(0, a, a, ih));
        regioes.put(Regiao.LAGO, new Rectangle2D.Double(a + iw, a, a, ih));
        regioes.put(Regiao.CAATINGA, new Rectangle2D.Double(a + iw, 0, a, a));
        regioes.put(Regiao.PAMPA, new Rectangle2D.Double(0, a + ih, a, a));

        montarRio();
        escolherParadas();
        montarBiomas();

        List<Path2D> caminhos = new ArrayList<>();
        montarEstradas(caminhos);
        montarLagoGrande(new Random(424243L + mundo.lotes().size()));
        montarMiranteEColmeia(caminhos);
        montarPontes();
        for (Estrada e : estradas) marcar(new BasicStroke((float) (e.largura() + 70)).createStrokedShape(e.caminho()));
        if (rio != null) { marcar(new BasicStroke(110).createStrokedShape(rio)); marcar(rio); }
        for (double[] p : paradas.values()) marcar(new Ellipse2D.Double(p[0] - 170, p[1] - 150, 340, 300));

        montarLagoas(r);
        montarPastos(r);
        montarLavouras(r);
        Area capoes = montarCapoes(r);
        montarCasas(r);
        povoar(r);
        montarCoisas(r);

        // Mata fechada: a beira do mundo, os dois cantos e os capões; abre passagem nas estradas e clareiras
        Area m = new Area(bordaDeFora());
        Random rc = new Random(77L + mundo.lotes().size());
        m.add(canto(0, 0, a, rc));
        m.add(canto(a + iw, a + ih, a, rc));
        m.add(capoes);
        for (Estrada e : estradas)
            m.subtract(new Area(new BasicStroke((float) (e.largura() + 110), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(e.caminho())));
        for (double[] p : paradas.values()) m.subtract(new Area(new Ellipse2D.Double(p[0] - 190, p[1] - 160, 380, 320)));
        if (mirante != null) m.subtract(new Area(new Ellipse2D.Double(mirante[0] - 160, mirante[1] - 150, 320, 260)));
        mata = m;

        for (Estrada e : estradas)
            formasEstradas.add(new BasicStroke((float) e.largura(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(e.caminho()));
    }

    // ── Ruído (chão e fronteiras dos biomas) ──────────────────────────────────
    private static double hash(long i, long j, int s) {
        long x = i * 73856093L ^ j * 19349663L ^ s * 83492791L;
        x ^= (x >>> 13); x *= 0x5bd1e995L; x ^= (x >>> 15);
        return (x & 0xffffff) / (double) 0x1000000;
    }

    private static double ruido(double x, double y, int s) {
        long i = (long) Math.floor(x), j = (long) Math.floor(y);
        double fx = x - i, fy = y - j;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        double a = hash(i, j, s), b = hash(i + 1, j, s), c = hash(i, j + 1, s), d = hash(i + 1, j + 1, s);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    /** Ruído suave em camadas (0..1). */
    static double fbm(double x, double y, int s) {
        return (ruido(x, y, s) * 0.55 + ruido(x * 2.1, y * 2.1, s + 1) * 0.3 + ruido(x * 4.3, y * 4.3, s + 2) * 0.15);
    }

    // ── Rio ───────────────────────────────────────────────────────────────────
    /** Em que vão entre colunas o rio corre (-1 = sem rio). */
    private int colunaRio() { return mundo.colunas() >= 2 ? Math.max(1, mundo.colunas() / 2 + (mundo.colunas() % 2 == 0 ? 0 : 1)) : -1; }

    private double[] rioX;                 // centro do rio a cada 16 px de altura (de -80 até altura + 80)
    private static final double RIO_Y0 = -80, RIO_PASSO = 16;

    /** Centro do rio na altura y (NaN = sem rio). */
    public double xRio(double y) {
        if (rioX == null) return Double.NaN;
        double t = (y - RIO_Y0) / RIO_PASSO;
        int i = (int) Math.max(0, Math.min(rioX.length - 2, Math.floor(t)));
        double f = Math.max(0, Math.min(1, t - i));
        return rioX[i] + (rioX[i + 1] - rioX[i]) * f;
    }

    private double larguraRio(double y) { return 92 + 18 * Math.sin(y / 260.0 + 2); }

    /** O rio desce do norte ao sul pelo vão entre duas colunas, desviando dos lotes. */
    private void montarRio() {
        int c = colunaRio();
        if (c < 0) return;
        // pontos de passagem: o meio do vão em cada linha de lotes e entre as linhas
        List<double[]> pts = new ArrayList<>();
        int lins = mundo.linhas();
        double[] meio = new double[lins];
        for (int l = 0; l < lins; l++) {
            double esq = Double.NaN, dir = Double.NaN;
            for (Mundo.Lote lt : mundo.lotes()) {
                if (lt.lin != l) continue;
                if (lt.col == c - 1) esq = lt.x0 + Mundo.LOTE_W;
                if (lt.col == c) dir = lt.x0;
            }
            if (Double.isNaN(esq)) esq = dir - Mundo.VAO;
            if (Double.isNaN(dir)) dir = esq + Mundo.VAO;
            meio[l] = (esq + dir) / 2;
        }
        double yTopo = anel + Mundo.MARGEM;
        pts.add(new double[]{meio[0] - 380, RIO_Y0});
        pts.add(new double[]{meio[0] + 140, anel * 0.55});
        for (int l = 0; l < lins; l++) {
            double y1 = yTopo + l * (double) (Mundo.LOTE_H + Mundo.VAO);
            pts.add(new double[]{meio[l], y1 - 260});
            pts.add(new double[]{meio[l], y1 + Mundo.LOTE_H / 2.0});
            pts.add(new double[]{meio[l], y1 + Mundo.LOTE_H + 300});
        }
        pts.add(new double[]{meio[lins - 1] - 160, gH - anel * 0.55});
        pts.add(new double[]{meio[lins - 1] + 320, gH - RIO_Y0});
        int n = (int) Math.ceil((gH - 2 * RIO_Y0) / RIO_PASSO) + 1;
        rioX = new double[n];
        for (int i = 0; i < n; i++) {
            double y = RIO_Y0 + i * RIO_PASSO;
            int k = 0;
            while (k + 2 < pts.size() && pts.get(k + 1)[1] < y) k++;
            double[] p0 = pts.get(Math.max(0, k - 1)), p1 = pts.get(k), p2 = pts.get(k + 1), p3 = pts.get(Math.min(pts.size() - 1, k + 2));
            double t = Math.max(0, Math.min(1, (y - p1[1]) / Math.max(1, p2[1] - p1[1])));
            double x = catmull(p0[0], p1[0], p2[0], p3[0], t);
            // curvas do rio: menores perto dos lotes (o vão é estreito), maiores na beira do mapa
            double folga = dentroDoMiolo(y) ? 1 : 2.2;
            x += folga * (70 * Math.sin(y / 340.0 + 0.7) + 30 * Math.sin(y / 133.0 + 2));
            rioX[i] = x;
        }
        Path2D p = new Path2D.Double();
        List<double[]> dir = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double y = RIO_Y0 + i * RIO_PASSO, x = rioX[i], w = larguraRio(y) / 2;
            if (i == 0) p.moveTo(x - w, y); else p.lineTo(x - w, y);
            dir.add(new double[]{x + w, y});
        }
        for (int i = dir.size() - 1; i >= 0; i--) p.lineTo(dir.get(i)[0], dir.get(i)[1]);
        p.closePath();
        rio = p;
    }

    private boolean dentroDoMiolo(double y) { return y > anel + Mundo.MARGEM - 500 && y < anel + altDentro - Mundo.MARGEM + 500; }

    private static double catmull(double p0, double p1, double p2, double p3, double t) {
        double t2 = t * t, t3 = t2 * t;
        return 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    // ── Paradas das regiões ───────────────────────────────────────────────────
    /** Uma parada no fim da estrada de cada região, longe do rio. */
    private void escolherParadas() {
        double a = anel, iw = largDentro, ih = altDentro, cy = a + ih / 2;
        paradas.put(Regiao.MATA, longeDoRio(a * 0.5, a + iw * 0.5, a + iw * 0.36, a + iw * 0.64, a + iw * 0.26));
        paradas.put(Regiao.SERRA, longeDoRio(a + ih + a * 0.4, a + iw * 0.46, a + iw * 0.32, a + iw * 0.6, a + iw * 0.7));
        paradas.put(Regiao.CERRADO, new double[]{a * 0.5, cy - 240});
        paradas.put(Regiao.LAGO, new double[]{a + iw + 480, cy + 100});
        paradas.put(Regiao.CAATINGA, new double[]{a + iw + a * 0.48, a * 0.5});
        paradas.put(Regiao.PAMPA, new double[]{a * 0.5, a + ih + a * 0.5});
    }

    private double[] longeDoRio(double y, double... xs) {
        for (double x : xs) if (rio == null || Math.abs(x - xRio(y)) > 520) return new double[]{x, y};
        return new double[]{xs[0], y};
    }

    // ── Biomas ────────────────────────────────────────────────────────────────
    private void semente(double x, double y, Bioma b) { sementes.add(new double[]{x, y, b == null ? 0 : b.ordinal() + 1}); }

    /**
     * Cada fazenda puxa o seu bioma em volta; a beira do mapa tem o bioma de cada lado
     * (mata ao norte, serra ao sul, cerrado a oeste, pantanal a leste, caatinga no nordeste
     * e pampa no sudoeste); a Vila fica num campo comum. As fronteiras são tortas (ruído).
     */
    private void montarBiomas() {
        double a = anel, iw = largDentro, ih = altDentro;
        // a beira: cada lado tem o seu bioma; a caatinga e o pampa ainda descem/sobem um pedaço dos lados vizinhos
        for (double d : new double[]{a * 0.3, a * 0.82}) {
            for (double x = a + 300; x <= a + iw - 300; x += 1000) {
                semente(x, d, x > a + iw * 0.76 ? Bioma.CAATINGA : Bioma.MATA);
                semente(x, gH - d, x < a + iw * 0.22 ? Bioma.PAMPA : Bioma.SERRA);
            }
            for (double y = a + 300; y <= a + ih - 300; y += 1000) {
                semente(d, y, y > a + ih * 0.74 ? Bioma.PAMPA : Bioma.CERRADO);
                semente(gW - d, y, y < a + ih * 0.26 ? Bioma.CAATINGA : Bioma.PANTANAL);
            }
        }
        for (double i : new double[]{a * 0.3, a * 0.75})
            for (double j : new double[]{a * 0.3, a * 0.75}) {
                semente(a + iw + i, j, Bioma.CAATINGA);
                semente(i, a + ih + j, Bioma.PAMPA);
                semente(i, j, Bioma.MATA);
                semente(a + iw + i, a + ih + j, Bioma.PANTANAL);
            }
        for (var e : paradas.entrySet()) semente(e.getValue()[0], e.getValue()[1], e.getKey().bioma());
        for (Mundo.Lote l : mundo.lotes()) {
            double cx = l.centroX(), cy = l.centroY();
            if (l.tipo == Mundo.Tipo.CIDADE) {
                semente(cx, cy, null);
                for (double[] d : new double[][]{{-900, -500}, {900, -500}, {-900, 500}, {900, 500}, {0, -800}, {0, 800}})
                    semente(cx + d[0], cy + d[1], null);
            } else {
                semente(cx, cy, l.bioma);
                for (double[] d : new double[][]{{-1050, 0}, {1050, 0}, {0, -850}, {0, 850}})
                    semente(cx + d[0], cy + d[1], l.bioma);
            }
        }
        bgw = gW / BC + 1;
        bgh = gH / BC + 1;
        biomaGrade = new byte[bgw * bgh];
        for (int j = 0; j < bgh; j++)
            for (int i = 0; i < bgw; i++)
                biomaGrade[j * bgw + i] = (byte) calcularBioma(i * BC + BC / 2.0, j * BC + BC / 2.0);
    }

    private int calcularBioma(double x, double y) {
        double wx = x + (fbm(x / 1500.0, y / 1500.0, 11) - 0.5) * 1500 + (fbm(x / 420.0, y / 420.0, 31) - 0.5) * 260;
        double wy = y + (fbm(x / 1500.0 + 40, y / 1500.0, 23) - 0.5) * 1500 + (fbm(x / 420.0 + 9, y / 420.0, 37) - 0.5) * 260;
        double md = Double.MAX_VALUE;
        int cod = 0;
        for (double[] s : sementes) {
            double dx = s[0] - wx, dy = s[1] - wy, d = dx * dx + dy * dy;
            if (d < md) { md = d; cod = (int) s[2]; }
        }
        return cod;
    }

    /** Bioma do ponto do mundo (null = campo comum, em volta da Vila). */
    public Bioma biomaEm(double x, double y) {
        int i = (int) Math.floor(x / BC), j = (int) Math.floor(y / BC);
        if (biomaGrade == null || i < 0 || j < 0 || i >= bgw || j >= bgh) return null;
        int c = biomaGrade[j * bgw + i];
        return c == 0 ? null : BIOMAS[c - 1];
    }

    /** Código do bioma na célula (i, j) do mapa de biomas (0 = campo comum), para o artista. */
    public int codigoBioma(int i, int j) {
        if (biomaGrade == null || i < 0 || j < 0 || i >= bgw || j >= bgh) return 0;
        return biomaGrade[j * bgw + i];
    }
    public int biomaLargura() { return bgw; }
    public int biomaAltura() { return bgh; }

    /** Em que região fica o ponto (pelo bioma; null = campo comum em volta da Vila). */
    public Regiao regiaoEm(double x, double y) { return Regiao.de(biomaEm(x, y)); }

    // ── Estradas ──────────────────────────────────────────────────────────────
    /** Saída de um lote: ponto na beira e a direção para fora. */
    private record Saida(double x, double y, double ux, double uy) {}

    private List<Saida> saidas(Mundo.Lote l) {
        double W = Mundo.LOTE_W, H = Mundo.LOTE_H;
        List<Saida> s = new ArrayList<>();
        switch (l.tipo) {
            case FAZENDA -> {
                s.add(new Saida(l.mx(664), l.y0, 0, -1));
                s.add(new Saida(l.mx(620), l.y0 + H, 0, 1));
                s.add(new Saida(l.x0, l.y0 + 504, -1, 0));
                s.add(new Saida(l.x0 + W, l.y0 + 504, 1, 0));
            }
            case CIDADE -> {
                s.add(new Saida(l.x0 + 800, l.y0, 0, -1));
                s.add(new Saida(l.x0 + 800, l.y0 + H, 0, 1));
                s.add(new Saida(l.x0, l.y0 + 505, -1, 0));
                s.add(new Saida(l.x0 + W, l.y0 + 505, 1, 0));
            }
            default -> {
                s.add(new Saida(l.x0 + 800, l.y0, 0, -1));
                s.add(new Saida(l.x0 + 800, l.y0 + H, 0, 1));
                s.add(new Saida(l.x0, l.y0 + 600, -1, 0));
                s.add(new Saida(l.x0 + W, l.y0 + 600, 1, 0));
            }
        }
        return s;
    }

    /** Saídas do lote ordenadas pela que mais aponta para o ponto (x, y). */
    private List<Saida> saidasPara(Mundo.Lote l, double x, double y) {
        List<Saida> s = new ArrayList<>(saidas(l));
        s.sort((p, q) -> Double.compare(alinhamento(q, x, y), alinhamento(p, x, y)));   // a que mais aponta primeiro
        return s;
    }

    private static double alinhamento(Saida s, double x, double y) {
        double dx = x - s.x, dy = y - s.y, d = Math.max(1, Math.hypot(dx, dy));
        return (dx * s.ux + dy * s.uy) / d;
    }

    /**
     * Caminho de terra entre dois pontos: sai reto do lote, faz curvas largas no campo
     * (com umas voltas de leve) e entra reto no outro lote. entraA/entraB = quanto entra no lote.
     */
    private static Path2D caminho(double ax, double ay, double uax, double uay, double bx, double by, double ubx, double uby,
                                  double entraA, double entraB, long semente, double voltas) {
        Random r = new Random(semente);
        double sai = 170;
        double pax = ax + uax * sai, pay = ay + uay * sai, pbx = bx + ubx * sai, pby = by + uby * sai;
        double L = Math.hypot(pbx - pax, pby - pay);
        double k = Math.max(120, L * 0.36);
        double c1x = pax + uax * k, c1y = pay + uay * k, c2x = pbx + ubx * k, c2y = pby + uby * k;
        Path2D p = new Path2D.Double();
        p.moveTo(ax - uax * entraA, ay - uay * entraA);
        p.lineTo(ax, ay);
        int n = Math.max(10, (int) (L / 24));
        double amp = Math.min(150, L * 0.07) * voltas, f = 1 + Math.floor(L / 2200) + r.nextInt(2), fase = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, u = 1 - t;
            double x = u * u * u * pax + 3 * u * u * t * c1x + 3 * u * t * t * c2x + t * t * t * pbx;
            double y = u * u * u * pay + 3 * u * u * t * c1y + 3 * u * t * t * c2y + t * t * t * pby;
            double tx = 3 * u * u * (c1x - pax) + 6 * u * t * (c2x - c1x) + 3 * t * t * (pbx - c2x);
            double ty = 3 * u * u * (c1y - pay) + 6 * u * t * (c2y - c1y) + 3 * t * t * (pby - c2y);
            double tl = Math.max(1e-6, Math.hypot(tx, ty));
            double off = amp * Math.sin(Math.PI * t) * Math.sin(2 * Math.PI * f * t + fase);
            p.lineTo(x - ty / tl * off, y + tx / tl * off);
        }
        p.lineTo(bx, by);
        p.lineTo(bx - ubx * entraB, by - uby * entraB);
        return p;
    }

    /** O caminho não passa por dentro de outro lote nem raspa nele? (os dois da ponta podem) */
    private boolean caminhoLivre(Path2D p, Mundo.Lote a, Mundo.Lote b) {
        List<double[]> pts = amostrar(p, 30);
        for (Mundo.Lote l : mundo.lotes()) {
            Rectangle2D ret = (l == a || l == b)
                ? new Rectangle2D.Double(l.x0 + 40, l.y0 + 40, Mundo.LOTE_W - 80, Mundo.LOTE_H - 80)
                : new Rectangle2D.Double(l.x0 - 90, l.y0 - 90, Mundo.LOTE_W + 180, Mundo.LOTE_H + 180);
            int dentro = 0;
            for (double[] q : pts) if (ret.contains(q[0], q[1])) dentro++;
            // a ponta entra uns 100 px no próprio lote (uns 4 pontos); mais que isso é atravessar
            if (dentro > (l == a || l == b ? 6 : 0)) return false;
        }
        return true;
    }

    /** Liga dois lotes pela melhor saída de cada um (tenta as outras se a primeira atravessa algo). */
    private Path2D ligar(Mundo.Lote a, Mundo.Lote b, long semente, double voltas) {
        List<Saida> sa = saidasPara(a, b.centroX(), b.centroY()), sb = saidasPara(b, a.centroX(), a.centroY());
        for (int i = 0; i < 2; i++)
            for (int j = 0; j < 2; j++) {
                Saida p = sa.get(i), q = sb.get(j);
                if (alinhamento(p, q.x, q.y) < -0.2 || alinhamento(q, p.x, p.y) < -0.2) continue;
                Path2D c = caminho(p.x, p.y, p.ux, p.uy, q.x, q.y, q.ux, q.uy, entra(a), entra(b), semente + i * 7 + j, voltas);
                if (caminhoLivre(c, a, b)) return c;
            }
        return null;
    }

    private static double entra(Mundo.Lote l) { return l.tipo == Mundo.Tipo.CIDADE ? 70 : 100; }

    /**
     * Estradas: da Vila sai uma estrada para cada lote (a mais curta que não atravessa outro lote,
     * em árvore), umas trilhas a mais entre vizinhos, uma estrada até a parada de cada região
     * e trilhas pela beira do mapa ligando as regiões.
     */
    private void montarEstradas(List<Path2D> caminhos) {
        List<Mundo.Lote> nos = new ArrayList<>(mundo.lotes());
        final Mundo.Lote vila = mundo.cidade() != null ? mundo.cidade() : nos.get(0);
        List<Mundo.Lote> ligados = new ArrayList<>(List.of(vila));
        List<Mundo.Lote> faltam = new ArrayList<>(nos);
        faltam.remove(vila);
        java.util.Set<String> pares = new java.util.HashSet<>();
        while (!faltam.isEmpty()) {
            List<Mundo.Lote[]> cand = new ArrayList<>();
            for (Mundo.Lote u : ligados) for (Mundo.Lote v : faltam) cand.add(new Mundo.Lote[]{u, v});
            cand.sort((p, q) -> Double.compare(dist(p[0], p[1]) + (p[0] == vila ? -300 : 0), dist(q[0], q[1]) + (q[0] == vila ? -300 : 0)));
            Mundo.Lote[] feito = null;
            Path2D cam = null;
            for (Mundo.Lote[] c : cand) {
                cam = ligar(c[0], c[1], 9001L * c[0].indice + c[1].indice, 1);
                if (cam != null) { feito = c; break; }
            }
            if (feito == null) {   // nada passa limpo (mundo apertado): liga o mais perto assim mesmo
                feito = cand.get(0);
                Saida p = saidasPara(feito[0], feito[1].centroX(), feito[1].centroY()).get(0);
                Saida q = saidasPara(feito[1], feito[0].centroX(), feito[0].centroY()).get(0);
                cam = caminho(p.x, p.y, p.ux, p.uy, q.x, q.y, q.ux, q.uy, entra(feito[0]), entra(feito[1]), 5L, 0.5);
            }
            boolean daVila = feito[0] == vila || feito[1] == vila;
            estradas.add(new Estrada(cam, daVila ? 62 : 54, true));
            caminhos.add(cam);
            pares.add(chave(feito[0], feito[1]));
            ligados.add(feito[1]);
            faltam.remove(feito[1]);
        }
        // Trilhas a mais entre vizinhos (dá para cortar caminho sem passar pela Vila)
        int extras = 0, maxExtras = Math.max(1, nos.size() / 2);
        List<Mundo.Lote[]> viz = new ArrayList<>();
        for (int i = 0; i < nos.size(); i++)
            for (int j = i + 1; j < nos.size(); j++)
                if (!pares.contains(chave(nos.get(i), nos.get(j))) && dist(nos.get(i), nos.get(j)) < 3600) viz.add(new Mundo.Lote[]{nos.get(i), nos.get(j)});
        viz.sort((p, q) -> Double.compare(dist(p[0], p[1]), dist(q[0], q[1])));
        for (Mundo.Lote[] v : viz) {
            if (extras >= maxExtras) break;
            Path2D cam = ligar(v[0], v[1], 31337L * v[0].indice + v[1].indice, 1.4);
            if (cam == null || cruzaMuito(cam)) continue;
            estradas.add(new Estrada(cam, 40, false));
            caminhos.add(cam);
            extras++;
        }
        // Estrada até a parada de cada região (sai do lote mais perto)
        for (Regiao g : Regiao.values()) {
            double[] pp = paradas.get(g);
            List<Mundo.Lote> perto = new ArrayList<>(nos);
            perto.sort((p, q) -> Double.compare(Math.hypot(p.centroX() - pp[0], p.centroY() - pp[1]), Math.hypot(q.centroX() - pp[0], q.centroY() - pp[1])));
            Path2D feito = null;
            for (Mundo.Lote l : perto.subList(0, Math.min(3, perto.size()))) {
                for (Saida s : saidasPara(l, pp[0], pp[1]).subList(0, 2)) {
                    double dx = s.x - pp[0], dy = s.y - pp[1], d = Math.max(1, Math.hypot(dx, dy));
                    Path2D cam = caminho(s.x, s.y, s.ux, s.uy, pp[0], pp[1], dx / d, dy / d, entra(l), 0, 4242L * (g.ordinal() + 1) + l.indice, 1.2);
                    if (caminhoLivre(cam, l, null)) { feito = cam; break; }
                }
                if (feito != null) break;
            }
            if (feito == null) {
                Mundo.Lote l = perto.get(0);
                Saida s = saidasPara(l, pp[0], pp[1]).get(0);
                double dx = s.x - pp[0], dy = s.y - pp[1], d = Math.max(1, Math.hypot(dx, dy));
                feito = caminho(s.x, s.y, s.ux, s.uy, pp[0], pp[1], dx / d, dy / d, entra(l), 0, 77L + g.ordinal(), 0.6);
            }
            estradas.add(new Estrada(feito, 50, true));
            caminhos.add(feito);
        }
        // Trilhas pela beira do mapa: dá a volta no mundo passando por todas as regiões
        double a = anel, iw = largDentro, ih = altDentro;
        Regiao[] volta = {Regiao.MATA, Regiao.CAATINGA, Regiao.LAGO, Regiao.SERRA, Regiao.PAMPA, Regiao.CERRADO};
        double[][] cantos = {
            {a + iw - 200, a * 0.42},             // mata → caatinga (pelo norte)
            {a + iw + 260, a + ih * 0.22},        // caatinga → pantanal (por fora do lago, do lado de dentro)
            {a + iw - 100, a + ih + a * 0.55},    // pantanal → serra (corta o canto do sudeste pela mata)
            {a + 200, a + ih + a * 0.5},          // serra → pampa
            {a * 0.55, a + ih - 300},             // pampa → cerrado
            {a * 0.55, a * 0.55},                 // cerrado → mata (pelo canto do noroeste, trilha na mata)
        };
        for (int i = 0; i < volta.length; i++) {
            double[] p = paradas.get(volta[i]), q = paradas.get(volta[(i + 1) % volta.length]), c = cantos[i];
            // pontos de passagem tortos ao longo da curva (a trilha vai e volta, não é uma reta)
            Random rr = new Random(555L + i);
            List<double[]> via = new ArrayList<>();
            via.add(p);
            int nv = 3;
            for (int k = 1; k <= nv; k++) {
                double s = k / (double) (nv + 1), u = 1 - s;
                double x = u * u * p[0] + 2 * u * s * c[0] + s * s * q[0];
                double y = u * u * p[1] + 2 * u * s * c[1] + s * s * q[1];
                double tx = 2 * u * (c[0] - p[0]) + 2 * s * (q[0] - c[0]), ty = 2 * u * (c[1] - p[1]) + 2 * s * (q[1] - c[1]);
                double tl = Math.max(1e-6, Math.hypot(tx, ty)), off = (rr.nextDouble() - 0.5) * 2 * 360;
                double vx = Math.max(400, Math.min(gW - 400, x - ty / tl * off)), vy = Math.max(400, Math.min(gH - 400, y + tx / tl * off));
                via.add(new double[]{vx, vy});
            }
            via.add(q);
            Path2D t = new Path2D.Double();
            t.moveTo(p[0], p[1]);
            for (int k = 0; k + 1 < via.size(); k++) {
                double[] v0 = via.get(Math.max(0, k - 1)), v1 = via.get(k), v2 = via.get(k + 1), v3 = via.get(Math.min(via.size() - 1, k + 2));
                for (int z = 1; z <= 16; z++) {
                    double s = z / 16.0;
                    t.lineTo(catmull(v0[0], v1[0], v2[0], v3[0], s), catmull(v0[1], v1[1], v2[1], v3[1], s));
                }
            }
            if (!caminhoLivre(t, null, null)) continue;
            estradas.add(new Estrada(t, 38, false));
            caminhos.add(t);
        }
    }

    private static double dist(Mundo.Lote a, Mundo.Lote b) { return Math.hypot(a.centroX() - b.centroX(), a.centroY() - b.centroY()); }
    private static String chave(Mundo.Lote a, Mundo.Lote b) { return Math.min(a.indice, b.indice) + "-" + Math.max(a.indice, b.indice); }

    /** A trilha nova passa por cima de uma estrada que já existe por muito tempo (ficaria uma em cima da outra)? */
    private boolean cruzaMuito(Path2D cam) {
        List<double[]> pts = amostrar(cam, 40);
        int perto = 0;
        for (double[] q : pts) if (pertoDeEstrada(q[0], q[1], 70)) perto++;
        return perto > pts.size() * 0.25;
    }

    private void montarPontes() {
        if (rio == null) return;
        for (Estrada e : estradas) {
            List<double[]> pts = amostrar(e.caminho(), 6);
            int i = 0;
            while (i < pts.size()) {
                if (!rio.contains(pts.get(i)[0], pts.get(i)[1])) { i++; continue; }
                int j = i;
                while (j + 1 < pts.size() && rio.contains(pts.get(j + 1)[0], pts.get(j + 1)[1])) j++;
                double[] a = pts.get(Math.max(0, i - 1)), b = pts.get(Math.min(pts.size() - 1, j + 1));
                double ang = Math.atan2(b[1] - a[1], b[0] - a[0]);
                double comp = Math.hypot(b[0] - a[0], b[1] - a[1]) + 46;
                pontes.add(new Ponte((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, ang, comp, e.largura() + 18));
                i = j + 1;
            }
        }
    }

    /** Pontos ao longo do caminho, a cada "passo" px. */
    static List<double[]> amostrar(Path2D caminho, double passo) {
        List<double[]> out = new ArrayList<>();
        PathIterator it = caminho.getPathIterator(null, 1.5);
        double[] c = new double[6];
        double px = 0, py = 0, sobra = 0;
        while (!it.isDone()) {
            int tipo = it.currentSegment(c);
            if (tipo == PathIterator.SEG_MOVETO) { px = c[0]; py = c[1]; out.add(new double[]{px, py}); sobra = 0; }
            else if (tipo == PathIterator.SEG_LINETO) {
                double dx = c[0] - px, dy = c[1] - py, d = Math.hypot(dx, dy);
                double t = passo - sobra;
                while (t <= d) { out.add(new double[]{px + dx * t / d, py + dy * t / d}); t += passo; }
                sobra = d - (t - passo);
                px = c[0]; py = c[1];
            }
            it.next();
        }
        return out;
    }

    // ── Lago grande, mirante e colmeia ────────────────────────────────────────
    private void montarLagoGrande(Random r) {
        Rectangle2D rl = regioes.get(Regiao.LAGO);
        double[] pl = paradas.get(Regiao.LAGO);
        double lcx = rl.getX() + 1240, lcy = pl[1] + 60, lrw = 560, lrh = Math.min(altDentro * 0.3, 1500);
        Path2D lago = new Path2D.Double();
        double f1 = r.nextDouble() * 6, f2 = r.nextDouble() * 6;
        for (int i = 0; i <= 90; i++) {
            double ang = i * Math.PI * 2 / 90;
            double q = 1 + 0.08 * Math.sin(3 * ang + f1) + 0.06 * Math.sin(7 * ang + f2) + 0.05 * Math.sin(2 * ang + f2);
            double x = lcx + Math.cos(ang) * lrw * q, y = lcy + Math.sin(ang) * lrh * q;
            if (i == 0) lago.moveTo(x, y); else lago.lineTo(x, y);
        }
        lago.closePath();
        lagoGrande = lago;
        double margem = lcx;
        while (margem > rl.getX() && lago.contains(margem, pl[1])) margem -= 4;
        piers.add(new Rectangle2D.Double(margem - 40, pl[1] - 17, 320, 34));
        marcar(new BasicStroke(160).createStrokedShape(lago));
        marcar(lago);
        marcar(new Rectangle2D.Double(margem - 60, pl[1] - 60, 360, 120));
    }

    private void montarMiranteEColmeia(List<Path2D> caminhos) {
        double[] ps = paradas.get(Regiao.SERRA);
        mirante = new double[]{ps[0] + 120, Math.min(gH - 420, ps[1] + 330)};
        Path2D sobe = new Path2D.Double();
        sobe.moveTo(ps[0], ps[1] + 10);
        sobe.curveTo(ps[0] + 70, ps[1] + 90, mirante[0] - 60, mirante[1] - 110, mirante[0], mirante[1]);
        estradas.add(new Estrada(sobe, 36, false));
        caminhos.add(sobe);
        marcar(new Ellipse2D.Double(mirante[0] - 140, mirante[1] - 140, 280, 240));
        marcar(new BasicStroke(90).createStrokedShape(sobe));
        double[] pc = paradas.get(Regiao.CERRADO);
        colmeia = new double[]{pc[0] + 230, pc[1] - 170};
        marcar(new Ellipse2D.Double(colmeia[0] - 70, colmeia[1] - 70, 140, 120));
    }

    // ── Grade de ocupação ─────────────────────────────────────────────────────
    private void marcar(Shape s) {
        Rectangle b = s.getBounds();
        for (int j = Math.max(0, b.y / CEL); j <= Math.min(gh - 1, (b.y + b.height) / CEL); j++)
            for (int i = Math.max(0, b.x / CEL); i <= Math.min(gw - 1, (b.x + b.width) / CEL); i++)
                if (s instanceof Rectangle2D || s.intersects(i * CEL, j * CEL, CEL, CEL)) ocupado[j][i] = true;
    }

    private boolean livre(Rectangle2D r) {
        int i1 = (int) Math.floor(r.getX() / CEL), j1 = (int) Math.floor(r.getY() / CEL);
        int i2 = (int) Math.floor((r.getMaxX() - 1) / CEL), j2 = (int) Math.floor((r.getMaxY() - 1) / CEL);
        if (i1 < 0 || j1 < 0 || i2 >= gw || j2 >= gh) return false;
        for (int j = j1; j <= j2; j++) for (int i = i1; i <= i2; i++) if (ocupado[j][i]) return false;
        return true;
    }

    private boolean livre(double x, double y) {
        int i = (int) (x / CEL), j = (int) (y / CEL);
        return x >= 0 && y >= 0 && i < gw && j < gh && !ocupado[j][i];
    }

    /** Chance de aceitar uma coisa neste bioma (índice 0 = campo comum, depois a ordem de Bioma). */
    private boolean aceita(Random r, double x, double y, double... chance) {
        Bioma b = biomaEm(x, y);
        return r.nextDouble() < chance[b == null ? 0 : b.ordinal() + 1];
    }

    /** Espalha N retângulos onde couberem (tenta várias vezes); "chance" por bioma (veja aceita). */
    private List<Rectangle2D> espalhar(Random r, int n, int wMin, int wMax, int hMin, int hMax, int folga, boolean soMiolo, double... chance) {
        List<Rectangle2D> out = new ArrayList<>();
        double x0 = soMiolo ? anel - 300 : 0, y0 = soMiolo ? anel - 300 : 0;
        double w0 = soMiolo ? largDentro + 600 : gW, h0 = soMiolo ? altDentro + 600 : gH;
        for (int t = 0; t < n * 600 && out.size() < n; t++) {
            double w = wMin + r.nextInt(wMax - wMin + 1), h = hMin + r.nextInt(hMax - hMin + 1);
            if (r.nextBoolean()) { double tmp = w; w = h; h = tmp; }   // em pé ou deitado, o que couber
            double x = x0 + r.nextDouble() * (w0 - w), y = y0 + r.nextDouble() * (h0 - h);
            x = Math.round(x / 20) * 20.0; y = Math.round(y / 20) * 20.0;
            if (chance.length > 0 && !aceita(r, x + w / 2, y + h / 2, chance)) continue;
            Rectangle2D rr = new Rectangle2D.Double(x, y, w, h);
            if (!livre(new Rectangle2D.Double(x - folga, y - folga, w + folga * 2, h + folga * 2))) continue;
            marcar(new Rectangle2D.Double(x - folga, y - folga, w + folga * 2, h + folga * 2));
            out.add(rr);
        }
        return out;
    }

    //                                       campo  cerr  mata  pant  serra pampa caat
    private static final double[] C_LAGOA   = {0.35, 0.2,  0.25, 1.0,  0.08, 0.4,  0.04};
    private static final double[] C_PASTO   = {0.8,  0.6,  0.25, 0.5,  0.35, 1.0,  0.35};
    private static final double[] C_LAVOURA = {0.9,  1.0,  0.35, 0.25, 0.45, 0.75, 0.2};
    private static final double[] C_CAPAO   = {0.3,  0.25, 1.0,  0.35, 0.2,  0.08, 0.05};

    // ── Lagoas, lavouras, pastos, casas ───────────────────────────────────────
    private void montarLagoas(Random r) {
        int n = Math.max(3, mundo.lotes().size());
        List<Rectangle2D> rs = new ArrayList<>(espalhar(r, n, 200, 340, 150, 240, 50, false, C_LAGOA));
        // brejos do pantanal: lagoinhas rasas
        rs.addAll(espalhar(r, 4 + mundo.lotes().size(), 110, 190, 90, 150, 40, false, 0, 0, 0, 1, 0, 0, 0));
        for (Rectangle2D b : rs) {
            double cx = b.getCenterX(), cy = b.getCenterY(), rw = b.getWidth() / 2 - 10, rh = b.getHeight() / 2 - 10;
            Path2D p = new Path2D.Double();
            double f1 = r.nextDouble() * 6, f2 = r.nextDouble() * 6;
            for (int i = 0; i <= 60; i++) {
                double a = i * Math.PI * 2 / 60;
                double k = 1 + 0.11 * Math.sin(3 * a + f1) + 0.07 * Math.sin(5 * a + f2);
                double x = cx + Math.cos(a) * rw * k, y = cy + Math.sin(a) * rh * k;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.closePath();
            lagoas.add(new Lagoa(p, cx, cy));
        }
    }

    private void montarLavouras(Random r) {
        int n = Math.max(8, mundo.lotes().size() * 3);
        for (Rectangle2D b : espalhar(r, n, 240, 600, 200, 400, 30, true, C_LAVOURA)) {
            Bioma bi = biomaEm(b.getCenterX(), b.getCenterY());
            Cultura c;
            if (bi == Bioma.CERRADO) c = r.nextBoolean() ? Cultura.SOJA : Cultura.MILHO;
            else if (bi == Bioma.MATA || bi == Bioma.SERRA) c = r.nextInt(3) == 0 ? Cultura.CANA : Cultura.CAFE;
            else if (bi == Bioma.PAMPA) c = r.nextBoolean() ? Cultura.SOJA : Cultura.MILHO;
            else if (bi == Bioma.CAATINGA) c = Cultura.MILHO;
            else c = Cultura.values()[r.nextInt(Cultura.values().length)];
            lavouras.add(new Lavoura(b, c, r.nextBoolean(), r.nextLong()));
        }
    }

    private void montarPastos(Random r) {
        int n = Math.max(3, mundo.lotes().size() * 2 / 3 + 1);
        for (Rectangle2D b : espalhar(r, n, 380, 600, 260, 400, 30, true, C_PASTO)) {
            // porteira virada para a estrada mais perto
            double[][] meios = {{b.getCenterX(), b.getY()}, {b.getMaxX(), b.getCenterY()}, {b.getCenterX(), b.getMaxY()}, {b.getX(), b.getCenterY()}};
            int melhor = 0;
            double md = Double.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                double d = distanciaEstrada(meios[i][0], meios[i][1]);
                if (d < md) { md = d; melhor = i; }
            }
            pastos.add(new Pasto(b, melhor, 0.3 + r.nextDouble() * 0.4, r.nextLong()));
        }
    }

    private double distanciaEstrada(double x, double y) {
        double md = Double.MAX_VALUE;
        for (Estrada e : estradas) {
            if (!e.principal()) continue;
            for (double[] p : amostrar(e.caminho(), 40)) md = Math.min(md, Math.hypot(p[0] - x, p[1] - y));
        }
        return md;
    }

    /** Capões: manchas de mata fechada no meio do campo (mais na mata atlântica). */
    private Area montarCapoes(Random r) {
        int n = Math.max(5, mundo.lotes().size() + 2);
        Area a = new Area();
        for (Rectangle2D b : espalhar(r, n, 260, 560, 220, 440, 20, false, C_CAPAO)) {
            double cx = b.getCenterX(), cy = b.getCenterY(), rw = b.getWidth() / 2, rh = b.getHeight() / 2;
            Path2D p = new Path2D.Double();
            double f1 = r.nextDouble() * 6, f2 = r.nextDouble() * 6;
            for (int i = 0; i <= 48; i++) {
                double ang = i * Math.PI * 2 / 48;
                double k = 0.84 + 0.12 * Math.sin(3 * ang + f1) + 0.07 * Math.sin(7 * ang + f2);
                double x = cx + Math.cos(ang) * rw * k, y = cy + Math.sin(ang) * rh * k;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.closePath();
            a.add(new Area(p));
            // árvores grandes na beirada do capão
            for (int i = 0; i < 10; i++) {
                double ang = r.nextDouble() * Math.PI * 2;
                double x = cx + Math.cos(ang) * (rw + 34), y = cy + Math.sin(ang) * (rh + 30);
                if (livre(x, y) && !pertoDeArvore(x, y, 46)) addArvore(x, y, tipoArvore(r, biomaEm(x, y), true));
            }
        }
        return a;
    }

    private void montarCasas(Random r) {
        int n = Math.max(2, mundo.lotes().size() / 2 + 1);
        // perto da estrada: procura pontos na beira dos caminhos principais (no miolo)
        List<double[]> beira = new ArrayList<>();
        for (Estrada e : estradas) if (e.principal()) beira.addAll(amostrar(e.caminho(), 200));
        java.util.Collections.shuffle(beira, r);
        for (double[] p : beira) {
            if (casas.size() >= n) break;
            if (p[0] < anel || p[1] < anel || p[0] > anel + largDentro || p[1] > anel + altDentro) continue;
            for (int lado = -1; lado <= 1; lado += 2) {
                double x = p[0] + lado * 240 - 60, y = p[1] + lado * 210 - 50;
                if (!livre(new Rectangle2D.Double(x - 30, y - 30, 180, 160))) continue;
                marcar(new Rectangle2D.Double(x - 30, y - 30, 180, 160));
                casas.add(new Casa(x, y, 120, 100, r.nextLong()));
                break;
            }
        }
    }

    // ── Árvores (grade de vizinhança para não encavalar) ──────────────────────
    private final Map<Long, List<double[]>> arvoresPorCelula = new HashMap<>();

    private void addArvore(double x, double y, int tipo) {
        double[] a = {x, y, tipo};
        arvores.add(a);
        arvoresPorCelula.computeIfAbsent(((long) (x / CEL) << 32) | ((long) (y / CEL) & 0xffffffffL), k -> new ArrayList<>()).add(a);
    }

    private boolean pertoDeArvore(double x, double y, double d) {
        int i1 = (int) Math.floor((x - d) / CEL), i2 = (int) Math.floor((x + d) / CEL);
        int j1 = (int) Math.floor((y - d) / CEL), j2 = (int) Math.floor((y + d) / CEL);
        for (int i = i1; i <= i2; i++)
            for (int j = j1; j <= j2; j++) {
                List<double[]> l = arvoresPorCelula.get(((long) i << 32) | (j & 0xffffffffL));
                if (l == null) continue;
                for (double[] a : l) if (Math.abs(a[0] - x) < d && Math.abs(a[1] - y) < d && Math.hypot(a[0] - x, a[1] - y) < d) return true;
            }
        return false;
    }

    /** Tipo de árvore para o bioma (grande = árvore de beira de capão). */
    private static int tipoArvore(Random r, Bioma b, boolean grande) {
        if (b == null) return r.nextInt(100);
        return switch (b) {
            case MATA -> ARV_MATA + r.nextInt(100);
            case CERRADO -> ARV_CERRADO + r.nextInt(100);
            case CAATINGA -> ARV_CAATINGA + r.nextInt(100);
            case PANTANAL -> grande || r.nextInt(5) < 2 ? r.nextInt(100) : ARV_PALMEIRA + r.nextInt(100);
            default -> r.nextInt(100);
        };
    }

    boolean naAgua(double x, double y) {
        if (rio != null && rio.contains(x, y)) return true;
        if (lagoGrande != null && lagoGrande.contains(x, y)) return true;
        for (Lagoa l : lagoas) if (l.forma().contains(x, y)) return true;
        return false;
    }

    /** Pode pôr uma coisa/árvore aqui (livre, fora da água e longe da estrada)? */
    private boolean cabe(double x, double y, double folga) {
        return livre(x, y) && livre(x + folga, y) && livre(x - folga, y) && !naAgua(x, y);
    }

    /**
     * O que nasce em cada bioma, no mundo todo (fora dos lotes, das estradas e da água):
     * a mata é fechada, o cerrado tem árvores tortas e cupinzeiros, a serra tem rochedos e
     * pedregulhos com minério, o pantanal tem palmeiras e brejos, o pampa é campo aberto com
     * flores, a caatinga tem mandacaru, árvores secas e pedras. Em volta da Vila, bosques comuns.
     */
    private void povoar(Random r) {
        // 1. Árvores: a mata atlântica é fechada (grade apertada)...
        for (double y = 0; y < gH; y += 78)
            for (double x = 0; x < gW; x += 78) {
                double px = x + (r.nextDouble() - 0.5) * 46 + 39, py = y + (r.nextDouble() - 0.5) * 46 + 39;
                if (biomaEm(px, py) != Bioma.MATA || r.nextDouble() > 0.92 || !cabe(px, py, 26)) continue;
                addArvore(px, py, ARV_MATA + r.nextInt(100));
            }
        // ...e o resto, uma passada em grade com tremida
        for (double y = 0; y < gH; y += 80)
            for (double x = 0; x < gW; x += 80) {
                double px = x + r.nextDouble() * 70, py = y + r.nextDouble() * 70;
                Bioma b = biomaEm(px, py);
                double chance, espaco;
                if (b == null) { chance = 0.035; espaco = 90; }
                else switch (b) {
                    case MATA -> { chance = 0; espaco = 62; }   // já feita acima
                    case CERRADO -> { chance = 0.14; espaco = 150; }
                    case CAATINGA -> { chance = 0.2; espaco = 120; }
                    case PANTANAL -> { chance = 0.08; espaco = 120; }
                    case SERRA -> { chance = 0.045; espaco = 140; }
                    default -> { chance = 0.014; espaco = 200; }   // pampa: quase sem árvore
                }
                if (r.nextDouble() > chance || !cabe(px, py, 30) || pertoDeArvore(px, py, espaco)) continue;
                addArvore(px, py, tipoArvore(r, b, false));
            }
        // bosques no campo comum e no pantanal (capões de árvores soltas)
        int nb = Math.max(6, mundo.lotes().size() * 2);
        for (int k = 0; k < nb; k++) {
            double cx = 0, cy = 0;
            boolean achou = false;
            for (int t = 0; t < 300 && !achou; t++) {
                cx = 300 + r.nextDouble() * (gW - 600);
                cy = 300 + r.nextDouble() * (gH - 600);
                Bioma b = biomaEm(cx, cy);
                achou = livre(cx, cy) && (b == null || b == Bioma.PANTANAL || b == Bioma.SERRA || b == Bioma.PAMPA && r.nextInt(3) == 0);
            }
            if (!achou) continue;
            double raio = 140 + r.nextDouble() * 200;
            int qtd = (int) (raio * raio / 1500);
            for (int i = 0; i < qtd; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * raio;
                double x = cx + Math.cos(a) * d * 1.25, y = cy + Math.sin(a) * d * 0.85;
                if (!cabe(x, y, 30) || pertoDeArvore(x, y, 38)) continue;
                addArvore(x, y, tipoArvore(r, biomaEm(x, y), false));
            }
        }
        // linha de árvores ao longo de algumas estradas
        for (Estrada e : estradas) {
            if (!e.principal()) continue;
            for (double[] p : amostrar(e.caminho(), 130)) {
                if (r.nextDouble() > 0.18) continue;
                for (int lado = -1; lado <= 1; lado += 2) {
                    double x = p[0] + lado * 4, y = p[1] + lado * 80;
                    Bioma b = biomaEm(x, y);
                    if (b == Bioma.PAMPA || b == Bioma.CAATINGA) continue;
                    if (livre(x, y) && !pertoDeArvore(x, y, 60) && !naAgua(x, y)) addArvore(x, y, tipoArvore(r, b, false));
                }
            }
        }
        // 2. Coisas grandes que bloqueiam (cupinzeiro, rochedo, pedregulho, mandacaru)
        for (double y = 0; y < gH; y += 110)
            for (double x = 0; x < gW; x += 110) {
                double px = x + r.nextDouble() * 100, py = y + r.nextDouble() * 100;
                Bioma b = biomaEm(px, py);
                if (b == null || !cabe(px, py, 40) || pertoDeEstrada(px, py, 90)) continue;
                double s = r.nextDouble();
                switch (b) {
                    case CERRADO -> { if (s < 0.05) grande(CUPIM, px, py, 15 + r.nextDouble() * 12, 40, r); }
                    case SERRA -> {
                        if (s < 0.06) grande(ROCHA, px, py, 50 + r.nextDouble() * 70, 0, r);
                        else if (s < 0.24) grande(PEDRA, px, py, 17 + r.nextDouble() * 9, 30, r);   // pedregulho (picareta)
                    }
                    case CAATINGA -> {
                        if (s < 0.16) grande(CACTO, px, py, 16 + r.nextDouble() * 14, 30, r);
                        else if (s < 0.2) grande(PEDRA, px, py, 17 + r.nextDouble() * 8, 30, r);
                        else if (s < 0.22) grande(ROCHA, px, py, 40 + r.nextDouble() * 30, 0, r);
                    }
                    case PAMPA -> { if (s < 0.012) grande(PEDRA, px, py, 17 + r.nextDouble() * 6, 30, r); }
                    default -> { }
                }
            }
        // 3. Chão miúdo de cada bioma (enfeite, não bloqueia)
        for (double y = 0; y < gH; y += 44)
            for (double x = 0; x < gW; x += 44) {
                double px = x + r.nextDouble() * 40, py = y + r.nextDouble() * 40;
                if (!livre(px, py) || naAgua(px, py)) continue;
                Bioma b = biomaEm(px, py);
                double s = r.nextDouble();
                int tipo = -1;
                double tam = 0;
                if (b == null) {
                    if (s < 0.06) { tipo = MATO; tam = 18 + r.nextDouble() * 22; }
                    else if (s < 0.09) { tipo = FLORES; tam = 18 + r.nextDouble() * 20; }
                    else if (s < 0.11) { tipo = MOITA; tam = 12 + r.nextDouble() * 12; }
                } else switch (b) {
                    case MATA -> {
                        if (s < 0.3) { tipo = FOLHAS; tam = 14 + r.nextDouble() * 14; }
                        else if (s < 0.41) { tipo = MOITA; tam = 12 + r.nextDouble() * 12; }
                        else if (s < 0.47) { tipo = FLORES; tam = 14 + r.nextDouble() * 12; }
                        else if (s < 0.475) { tipo = TOCO; tam = 9 + r.nextDouble() * 6; }
                    }
                    case CERRADO -> {
                        if (s < 0.2) { tipo = MATO; tam = 20 + r.nextDouble() * 26; }
                        else if (s < 0.25) { tipo = MOITA; tam = 13 + r.nextDouble() * 12; }
                        else if (s < 0.33) { tipo = FLORES; tam = 16 + r.nextDouble() * 20; }
                    }
                    case SERRA -> {
                        if (s < 0.06) { tipo = PEDRA; tam = 6 + r.nextDouble() * 8; }
                        else if (s < 0.14) { tipo = MATO; tam = 16 + r.nextDouble() * 20; }
                        else if (s < 0.16) { tipo = FLORES; tam = 14 + r.nextDouble() * 14; }
                    }
                    case PANTANAL -> {
                        if (s < 0.1) { tipo = BREJO; tam = 14 + r.nextDouble() * 14; }
                        else if (s < 0.2) { tipo = MATO; tam = 18 + r.nextDouble() * 24; }
                        else if (s < 0.24) { tipo = MOITA; tam = 12 + r.nextDouble() * 12; }
                        else if (s < 0.29) { tipo = FLORES; tam = 16 + r.nextDouble() * 20; }
                    }
                    case PAMPA -> {
                        if (s < 0.16) { tipo = CAPIM; tam = 16 + r.nextDouble() * 18; }
                        else if (s < 0.27) { tipo = FLORES; tam = 16 + r.nextDouble() * 22; }
                        else if (s < 0.29) { tipo = MOITA; tam = 10 + r.nextDouble() * 8; }
                    }
                    case CAATINGA -> {
                        if (s < 0.06) { tipo = PEDRA; tam = 5 + r.nextDouble() * 8; }
                        else if (s < 0.11) { tipo = MATO; tam = 14 + r.nextDouble() * 14; }
                        else if (s < 0.13) { tipo = MOITA; tam = 10 + r.nextDouble() * 8; }
                        else if (s < 0.135) { tipo = TOCO; tam = 8 + r.nextDouble() * 5; }
                    }
                }
                if (tipo < 0) continue;
                if ((tipo == PEDRA || tipo == TOCO) && pertoDeArvore(px, py, 40)) continue;
                coisas.add(new Coisa(tipo, px, py, tam, r.nextLong()));
            }
    }

    private void grande(int tipo, double x, double y, double tam, double folga, Random r) {
        coisas.add(new Coisa(tipo, x, y, tam, r.nextLong()));
        if (tipo == ROCHA) marcar(new Rectangle2D.Double(x - tam - 30, y - tam * 0.6 - 30, tam * 2 + 60, tam * 1.2 + 60));
        else marcar(new Rectangle2D.Double(x - folga, y - folga, folga * 2, folga * 2));
    }

    private void montarCoisas(Random r) {
        // colinas: só uma sombra suave no chão (mais na serra)
        for (int i = 0; i < Math.max(10, mundo.lotes().size() * 4); i++) {
            double x = r.nextDouble() * gW, y = r.nextDouble() * gH;
            double t = biomaEm(x, y) == Bioma.SERRA ? 1.5 : 1;
            coisas.add(new Coisa(COLINA, x, y, (260 + r.nextDouble() * 320) * t, r.nextLong()));
        }
        // fardos de feno nos pastos e espantalho no meio do milho
        for (Pasto p : pastos) {
            Rectangle2D b = p.r();
            int n = 2 + r.nextInt(3);
            for (int i = 0; i < n; i++)
                coisas.add(new Coisa(FENO, b.getX() + 60 + r.nextDouble() * (b.getWidth() - 120), b.getY() + 60 + r.nextDouble() * (b.getHeight() - 120), 22, r.nextLong()));
        }
        for (Lavoura l : lavouras)
            if (l.cultura() == Cultura.MILHO || r.nextDouble() < 0.3)
                coisas.add(new Coisa(ESPANTALHO, l.r().getCenterX(), l.r().getCenterY(), 20, r.nextLong()));
    }

    // ── Beira do mundo ────────────────────────────────────────────────────────
    private static double[] perimetro(double t, double largura, double altura) {
        double total = 2.0 * (largura + altura), d = t * total;
        if (d < largura) return new double[]{d, 0, 0, 1};
        d -= largura;
        if (d < altura) return new double[]{largura, d, -1, 0};
        d -= altura;
        if (d < largura) return new double[]{largura - d, altura, 0, -1};
        d -= largura;
        return new double[]{0, altura - d, 1, 0};
    }

    private final Map<Estrada, List<double[]>> pontosDaEstrada = new java.util.IdentityHashMap<>();

    private boolean pertoDeEstrada(double x, double y, double d) {
        for (Estrada e : estradas) {
            Rectangle2D b = e.caminho().getBounds2D();
            if (x < b.getX() - d || x > b.getMaxX() + d || y < b.getY() - d || y > b.getMaxY() + d) continue;
            for (double[] p : pontosDaEstrada.computeIfAbsent(e, k -> amostrar(k.caminho(), 30)))
                if (Math.abs(p[0] - x) < d && Math.abs(p[1] - y) < d) return true;
        }
        return false;
    }

    /** Mata fechada na beira do mundo (borda torta). */
    private Area bordaDeFora() {
        Area fora = new Area(new Rectangle2D.Double(-200, -200, largura + 400, altura + 400));
        Path2D dentro = new Path2D.Double();
        int passos = 600;
        for (int i = 0; i <= passos; i++) {
            double t = i / (double) passos;
            double[] p = perimetro(t, largura, altura);
            double fundo = 270 + 120 * (fbm(t * 40, 3.7, 51) - 0.5) * 2 + 34 * Math.sin(t * 337 + 1);
            double x = p[0] + p[2] * fundo, y = p[1] + p[3] * fundo;
            if (i == 0) dentro.moveTo(x, y); else dentro.lineTo(x, y);
        }
        dentro.closePath();
        fora.subtract(new Area(dentro));
        return fora;
    }

    /** Canto do mapa: mata fechada, com a beirada recortada em bolas. */
    private static Area canto(double x, double y, double lado, Random r) {
        Area c = new Area(new Rectangle2D.Double(x + 60, y + 60, lado - 120, lado - 120));
        for (int i = 0; i < 48; i++) {
            double t = r.nextDouble(), rr = 90 + r.nextDouble() * 140;
            double[][] beiras = {{x + t * lado, y + 60}, {x + t * lado, y + lado - 60}, {x + 60, y + t * lado}, {x + lado - 60, y + t * lado}};
            double[] b = beiras[i % 4];
            c.add(new Area(new Ellipse2D.Double(b[0] - rr, b[1] - rr, rr * 2, rr * 2)));
        }
        return c;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Por onde se anda
    // ══════════════════════════════════════════════════════════════════════════

    private static final int GC = 4;   // grade de colisão: 4 x 4 px
    private byte[] grade;              // 1 bit por célula (imagem preto/branco)
    private int gcw, gch, linhaBytes;

    /** Tudo que bloqueia o fazendeiro no campo (fora dos lotes). Estradas e pontes sempre deixam passar. */
    public List<Shape> obstaculos() {
        List<Shape> a = new ArrayList<>();
        if (mata != null) a.add(mata);
        if (rio != null) a.add(rio);
        for (Lagoa l : lagoas) a.add(l.forma());
        for (Lavoura l : lavouras) a.add(new RoundRectangle2D.Double(l.r().getX() + 6, l.r().getY() + 6, l.r().getWidth() - 12, l.r().getHeight() - 12, 20, 20));
        for (Pasto p : pastos) a.add(cercaDoPasto(p));
        for (Casa c : casas) a.add(new Rectangle2D.Double(c.x(), c.y() + 18, c.w(), c.h() - 18));
        if (lagoGrande != null) a.add(lagoGrande);
        if (colmeia != null) a.add(new Ellipse2D.Double(colmeia[0] - 16, colmeia[1] - 8, 32, 14));
        for (Coisa c : coisas) {
            double s = c.tam();
            switch (c.tipo()) {
                case PEDRA -> { if (!c.pedregulho()) a.add(new Ellipse2D.Double(c.x() - s * 0.8, c.y() - s * 0.45, s * 1.6, s * 0.9)); }
                case TOCO -> a.add(new Ellipse2D.Double(c.x() - s * 0.7, c.y() - s * 0.4, s * 1.4, s * 0.8));
                case FENO -> a.add(new Ellipse2D.Double(c.x() - s, c.y() - s * 0.6, s * 2, s * 1.2));
                case CUPIM -> a.add(new Ellipse2D.Double(c.x() - s * 0.9, c.y() - s * 0.5, s * 1.8, s));
                case ROCHA -> a.add(new Ellipse2D.Double(c.x() - s, c.y() - s * 0.55, s * 2, s * 1.0));
                case CACTO -> a.add(new Ellipse2D.Double(c.x() - s * 0.45, c.y() - s * 0.3, s * 0.9, s * 0.6));
                default -> { }
            }
        }
        return a;
    }

    /** As quatro cercas do pasto, com a abertura da porteira. */
    public static Area cercaDoPasto(Pasto p) {
        Area a = new Area();
        Rectangle2D b = p.r();
        double t = 6, abre = 70;
        double[][] lados = {
            {b.getX(), b.getY(), b.getMaxX(), b.getY()}, {b.getMaxX(), b.getY(), b.getMaxX(), b.getMaxY()},
            {b.getX(), b.getMaxY(), b.getMaxX(), b.getMaxY()}, {b.getX(), b.getY(), b.getX(), b.getMaxY()}};
        for (int i = 0; i < 4; i++) {
            double[] s = lados[i];
            Rectangle2D seg = new Rectangle2D.Double(Math.min(s[0], s[2]) - t, Math.min(s[1], s[3]) - t,
                Math.abs(s[2] - s[0]) + t * 2, Math.abs(s[3] - s[1]) + t * 2);
            Area as = new Area(seg);
            if (i == p.ladoPorteira()) {
                double[] g = porteira(p);
                as.subtract(new Area(new Rectangle2D.Double(g[0] - abre / 2, g[1] - abre / 2, abre, abre)));
            }
            a.add(as);
        }
        return a;
    }

    /** Centro da porteira do pasto {x, y}. */
    public static double[] porteira(Pasto p) {
        Rectangle2D b = p.r();
        double f = p.posPorteira();
        return switch (p.ladoPorteira()) {
            case 0 -> new double[]{b.getX() + b.getWidth() * f, b.getY()};
            case 1 -> new double[]{b.getMaxX(), b.getY() + b.getHeight() * f};
            case 2 -> new double[]{b.getX() + b.getWidth() * f, b.getMaxY()};
            default -> new double[]{b.getX(), b.getY() + b.getHeight() * f};
        };
    }

    /** Monta a grade de colisão (pinta os obstáculos numa imagem preto e branco de 1/4 do tamanho). */
    public synchronized void prepararGrade() {
        if (grade != null) return;
        gcw = (largura + GC - 1) / GC;
        gch = (altura + GC - 1) / GC;
        BufferedImage img = new BufferedImage(gcw, gch, BufferedImage.TYPE_BYTE_BINARY);
        Graphics2D g = img.createGraphics();
        g.scale(1.0 / GC, 1.0 / GC);
        g.setColor(java.awt.Color.WHITE);
        for (Shape s : obstaculos()) g.fill(s);
        g.setColor(java.awt.Color.BLACK);
        for (Shape s : formasEstradas) g.fill(s);
        for (Ponte p : pontes) g.fill(p.forma());
        for (Rectangle2D p : piers) g.fill(p);
        g.dispose();
        grade = ((DataBufferByte) img.getRaster().getDataBuffer()).getData();
        linhaBytes = (gcw + 7) / 8;
    }

    /** O ponto do mundo (fora dos lotes) está bloqueado no campo? */
    public boolean bloqueado(double wx, double wy) {
        if (grade == null) prepararGrade();
        int i = (int) (wx / GC), j = (int) (wy / GC);
        if (i < 0 || j < 0 || i >= gcw || j >= gch) return true;
        return (grade[j * linhaBytes + (i >> 3)] & (0x80 >> (i & 7))) != 0;
    }

    /** O ponto fica numa estrada ou ponte? */
    public boolean naEstrada(double wx, double wy) {
        for (Shape s : formasEstradas) if (s.getBounds2D().contains(wx, wy) && s.contains(wx, wy)) return true;
        for (Ponte p : pontes) if (p.forma().contains(wx, wy)) return true;
        for (Rectangle2D p : piers) if (p.contains(wx, wy)) return true;
        return false;
    }
}
