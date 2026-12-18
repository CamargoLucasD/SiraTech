package jogo;
// Copiado do SIRATECH-SIMULADOR (mesmo campo no jogo e no sistema).

import backend.Mundo;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Campo — o interior entre as fazendas e a Vila: estradas de terra com curvas, rio com pontes,
 * lagoas, plantações em fileiras, pastos cercados, bosques, casinhas velhas, pedras e feno.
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

    /** Etapa 9: as quatro regiões do anel em volta do mundo antigo. */
    public enum Regiao {
        MATA("Mata fechada", "madeira nobre, araçá e cogumelos · veados"),
        LAGO("Lago grande", "peixes grandes no píer · capivaras"),
        SERRA("Serra", "pedras com minério e o mirante"),
        CERRADO("Cerrado", "pequi, canela-de-ema e mel do mato · seriemas");
        public final String nome, desc;
        Regiao(String nome, String desc) { this.nome = nome; this.desc = desc; }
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
    /** Árvores soltas e de bosque: {x, y (pé do tronco), tipo 0..99}. */
    public final List<double[]> arvores = new ArrayList<>();
    /** Mata fechada na borda do mundo (não dá para entrar). */
    public Shape mata;

    // ── Etapa 9: o anel de regiões ────────────────────────────────────────────
    /** Retângulo de cada região (coordenadas do mundo). */
    public final java.util.EnumMap<Regiao, Rectangle2D> regioes = new java.util.EnumMap<>(Regiao.class);
    /** Ponto de parada de cada região (clareira no fim da estrada). */
    public final java.util.EnumMap<Regiao, double[]> paradas = new java.util.EnumMap<>(Regiao.class);
    /** Lago grande (a leste) e o píer de madeira que entra nele. */
    public Shape lagoGrande;
    public final List<Rectangle2D> piers = new ArrayList<>();
    /** Mirante da serra (de onde se vê tudo) e a colmeia do mato no cerrado: {x, y}. */
    public double[] mirante, colmeia;
    /** Tamanho do mundo de antes e o deslocamento (o anel). */
    public final int largDentro, altDentro, anel;

    /** Formas das estradas (onde se pode pisar com certeza, junto com as pontes). */
    private final List<Shape> formasEstradas = new ArrayList<>();

    private static final int CEL = 100;
    private boolean[][] ocupado;           // grade de 100 px para espalhar as coisas sem encavalar
    private int gw, gh;
    /** Tamanho usado ao montar: primeiro o mundo de antes (igual ao que era), depois o mundo inteiro. */
    private int gW, gH;

    private Campo(Mundo m) {
        this.mundo = m;
        this.largura = m.largura();
        this.altura = m.altura();
        this.largDentro = m.larguraDentro();
        this.altDentro = m.alturaDentro();
        this.anel = Mundo.ANEL;
        this.gW = largDentro;
        this.gH = altDentro;
        this.gw = (gW + CEL - 1) / CEL;
        this.gh = (gH + CEL - 1) / CEL;
    }

    // Lotes nas coordenadas do mundo de antes (sem o anel): a montagem do miolo fica igual à de sempre
    private double x0(Mundo.Lote l) { return l.x0 - anel; }
    private double y0(Mundo.Lote l) { return l.y0 - anel; }
    private double mx(Mundo.Lote l, double lx) { return l.mx(lx) - anel; }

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

    /** Estrada da faixa à esquerda da coluna c (1..colunas-1): perto do lote da esquerda, sobra campo do outro lado. */
    private double xColuna(int c) {
        return Mundo.MARGEM + c * (double) (Mundo.LOTE_W + Mundo.VAO) - Mundo.VAO + 260;
    }

    /** Estrada da faixa acima da linha l (1..linhas-1): perto do lote de cima. */
    private double yLinha(int l) {
        return Mundo.MARGEM + l * (double) (Mundo.LOTE_H + Mundo.VAO) - Mundo.VAO + 260;
    }

    /** Em que faixa vertical o rio corre (-1 = sem rio). */
    private int colunaRio() { return mundo.colunas() >= 2 ? Math.max(1, mundo.colunas() / 2 + (mundo.colunas() % 2 == 0 ? 0 : 1)) : -1; }

    /** Estrada horizontal ondulada da linha l: y em função de x. */
    private double yEstrada(int l, double x) {
        return yLinha(l) + 55 * Math.sin(x / 460.0 + l * 1.7) + 20 * Math.sin(x / 173.0 + l);
    }

    /** Estrada vertical ondulada da coluna c: x em função de y. */
    private double xEstrada(int c, double y) {
        return xColuna(c) + 55 * Math.sin(y / 430.0 + c * 2.3) + 20 * Math.sin(y / 151.0 + c);
    }

    private void montar() {
        // 1. O miolo: o mundo de antes, montado exatamente como sempre (mesma semente, mesmo tamanho)...
        Random r = new Random(7919L * mundo.lotes().size() + 31L * gW + gH);
        ocupado = new boolean[gh][gw];
        // Lotes e a borda do mundo não recebem nada
        for (Mundo.Lote l : mundo.lotes()) marcar(new Rectangle2D.Double(x0(l) - 40, y0(l) - 40, Mundo.LOTE_W + 80, Mundo.LOTE_H + 80));
        int borda = 330;
        marcar(new Rectangle2D.Double(0, 0, gW, borda));
        marcar(new Rectangle2D.Double(0, gH - borda, gW, borda));
        marcar(new Rectangle2D.Double(0, 0, borda, gH));
        marcar(new Rectangle2D.Double(gW - borda, 0, borda, gH));

        montarMata(r);
        montarEstradas();
        montarRio();
        montarPontes();
        for (Estrada e : estradas) marcar(new BasicStroke((float) (e.largura() + 70)).createStrokedShape(e.caminho()));
        if (rio != null) marcar(new BasicStroke(90).createStrokedShape(rio));
        if (rio != null) marcarForma(rio);

        montarLagoas(r);
        montarPastos(r);
        montarLavouras(r);
        montarCapoes(r);
        montarCasas(r);
        montarBosques(r);
        montarCoisas(r);
        // 2. ...depois empurrado para dentro do anel, e 3. as regiões novas em volta
        deslocar(anel);
        montarAnel(new Random(424243L + mundo.lotes().size()));
    }

    // ── Mata da borda ─────────────────────────────────────────────────────────
    private void montarMata(Random r) {
        Area fora = new Area(new Rectangle2D.Double(-200, -200, gW + 400, gH + 400));
        Path2D dentro = new Path2D.Double();
        int passos = 240;
        for (int i = 0; i <= passos; i++) {
            double t = i / (double) passos;
            double[] p = perimetro(t);
            double fundo = 230 + 60 * Math.sin(t * 73) + 30 * Math.sin(t * 191 + 1);
            double x = p[0] + p[2] * fundo, y = p[1] + p[3] * fundo;
            if (i == 0) dentro.moveTo(x, y); else dentro.lineTo(x, y);
        }
        dentro.closePath();
        fora.subtract(new Area(dentro));
        mata = fora;
    }

    /** Ponto do contorno do mundo (t = 0..1) e a direção para dentro. */
    private double[] perimetro(double t) { return perimetro(t, gW, gH); }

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

    // ── Estradas ──────────────────────────────────────────────────────────────
    private void montarEstradas() {
        int cols = mundo.colunas(), lins = mundo.linhas();
        // As estradas principais atravessam o mundo de mata a mata (somem dentro da mata da borda)
        double xa = 120, xb = gW - 120, ya = 120, yb = gH - 120;
        for (int l = 1; l < lins; l++) {
            Path2D p = new Path2D.Double();
            for (double x = xa; x <= xb; x += 20) {
                double y = yEstrada(l, x);
                if (x == xa) p.moveTo(x, y); else p.lineTo(x, y);
            }
            estradas.add(new Estrada(p, 64, true));
        }
        for (int c = 1; c < cols; c++) {
            Path2D p = new Path2D.Double();
            for (double y = ya; y <= yb; y += 20) {
                double x = xEstrada(c, y);
                if (y == ya) p.moveTo(x, y); else p.lineTo(x, y);
            }
            estradas.add(new Estrada(p, 64, true));
        }
        // Entradas de cada lote: um ramal com curva suave até a estrada mais perto
        for (Mundo.Lote lote : mundo.lotes()) {
            if (lote.tipo == Mundo.Tipo.LIVRE) continue;
            boolean vila = lote.tipo == Mundo.Tipo.CIDADE;
            double larg = vila ? 70 : 48;
            double yE = y0(lote) + 504;
            // esquerda e direita (só para dentro do mundo: na borda é mata)
            if (lote.col > 0)
                estradas.add(new Estrada(ramal(x0(lote) + 100, yE, xEstrada(lote.col, yE), yE, true), larg, false));
            if (lote.col < cols - 1)
                estradas.add(new Estrada(ramal(x0(lote) + Mundo.LOTE_W - 100, yE, xEstrada(lote.col + 1, yE), yE, true), larg, false));
            // em cima (e embaixo na Vila)
            double xC = vila ? x0(lote) + 800 : mx(lote, 664);
            if (lote.lin > 0)
                estradas.add(new Estrada(ramal(xC, y0(lote) + (vila ? 60 : 100), xC, yEstrada(lote.lin, xC), false), vila ? 70 : 46, false));
            if (vila && lote.lin < lins - 1)
                estradas.add(new Estrada(ramal(xC, y0(lote) + Mundo.LOTE_H - 60, xC, yEstrada(lote.lin + 1, xC), false), 70, false));
            // porteira de baixo das fazendas
            if (!vila && lote.lin < lins - 1) {
                double xB = mx(lote, 620);
                estradas.add(new Estrada(ramal(xB, y0(lote) + Mundo.LOTE_H - 100, xB, yEstrada(lote.lin + 1, xB), false), 40, false));
            }
        }
        for (Estrada e : estradas)
            formasEstradas.add(new BasicStroke((float) e.largura(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(e.caminho()));
    }

    /** Ramal de (x1,y1) até (x2,y2) com uma curva em S leve. */
    private static Path2D ramal(double x1, double y1, double x2, double y2, boolean horizontal) {
        Path2D p = new Path2D.Double();
        p.moveTo(x1, y1);
        double d = horizontal ? x2 - x1 : y2 - y1;
        double desvio = Math.signum(d) * Math.min(70, Math.abs(d) * 0.18);
        if (horizontal) p.curveTo(x1 + d * 0.35, y1 + desvio, x1 + d * 0.65, y2 - desvio, x2, y2);
        else p.curveTo(x1 + desvio, y1 + d * 0.35, x2 - desvio, y1 + d * 0.65, x2, y2);
        return p;
    }

    // ── Rio ───────────────────────────────────────────────────────────────────
    private double xRio(double y) {
        double base = Mundo.MARGEM + colunaRio() * (double) (Mundo.LOTE_W + Mundo.VAO) - Mundo.VAO / 2.0 + 230;
        return base + 90 * Math.sin(y / 380.0) + 35 * Math.sin(y / 150.0 + 1);
    }

    private double larguraRio(double y) { return 92 + 18 * Math.sin(y / 260.0 + 2); }

    private void montarRio() {
        if (colunaRio() < 0) return;
        Path2D p = new Path2D.Double();
        List<double[]> dir = new ArrayList<>();
        for (double y = -60; y <= gH + 60; y += 16) {
            double x = xRio(y), w = larguraRio(y) / 2;
            if (y == -60) p.moveTo(x - w, y); else p.lineTo(x - w, y);
            dir.add(new double[]{x + w, y});
        }
        for (int i = dir.size() - 1; i >= 0; i--) p.lineTo(dir.get(i)[0], dir.get(i)[1]);
        p.closePath();
        rio = p;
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

    // ── Grade de ocupação ─────────────────────────────────────────────────────
    private void marcar(Shape s) {
        Rectangle b = s.getBounds();
        for (int j = Math.max(0, b.y / CEL); j <= Math.min(gh - 1, (b.y + b.height) / CEL); j++)
            for (int i = Math.max(0, b.x / CEL); i <= Math.min(gw - 1, (b.x + b.width) / CEL); i++)
                if (s instanceof Rectangle2D || s.intersects(i * CEL, j * CEL, CEL, CEL)) ocupado[j][i] = true;
    }

    private void marcarForma(Shape s) { marcar(s); }

    private boolean livre(Rectangle2D r) {
        int i1 = (int) Math.floor(r.getX() / CEL), j1 = (int) Math.floor(r.getY() / CEL);
        int i2 = (int) Math.floor((r.getMaxX() - 1) / CEL), j2 = (int) Math.floor((r.getMaxY() - 1) / CEL);
        if (i1 < 0 || j1 < 0 || i2 >= gw || j2 >= gh) return false;
        for (int j = j1; j <= j2; j++) for (int i = i1; i <= i2; i++) if (ocupado[j][i]) return false;
        return true;
    }

    private boolean livre(double x, double y) {
        int i = (int) (x / CEL), j = (int) (y / CEL);
        return i >= 0 && j >= 0 && i < gw && j < gh && !ocupado[j][i];
    }

    /** Espalha N retângulos onde couberem (tenta várias vezes). */
    private List<Rectangle2D> espalhar(Random r, int n, int wMin, int wMax, int hMin, int hMax, int folga) {
        List<Rectangle2D> out = new ArrayList<>();
        for (int t = 0; t < n * 500 && out.size() < n; t++) {
            double w = wMin + r.nextInt(wMax - wMin + 1), h = hMin + r.nextInt(hMax - hMin + 1);
            if (r.nextBoolean()) { double tmp = w; w = h; h = tmp; }   // em pé ou deitado, o que couber
            double x = r.nextDouble() * (gW - w), y = r.nextDouble() * (gH - h);
            x = Math.round(x / CEL) * CEL; y = Math.round(y / CEL) * CEL;
            Rectangle2D rr = new Rectangle2D.Double(x, y, w, h);
            if (!livre(new Rectangle2D.Double(x - folga, y - folga, w + folga * 2, h + folga * 2))) continue;
            marcar(new Rectangle2D.Double(x - folga, y - folga, w + folga * 2, h + folga * 2));
            out.add(rr);
        }
        return out;
    }

    // ── Lagoas, lavouras, pastos, casas ───────────────────────────────────────
    private void montarLagoas(Random r) {
        int n = Math.max(2, mundo.lotes().size() / 2);
        for (Rectangle2D b : espalhar(r, n, 200, 340, 150, 240, 50)) {
            double cx = b.getCenterX(), cy = b.getCenterY(), rw = b.getWidth() / 2 - 10, rh = b.getHeight() / 2 - 10;
            Path2D p = new Path2D.Double();
            double f1 = r.nextDouble() * 6, f2 = r.nextDouble() * 6;
            for (int i = 0; i <= 60; i++) {
                double a = i * Math.PI * 2 / 60;
                double k = 1 + 0.09 * Math.sin(3 * a + f1) + 0.06 * Math.sin(5 * a + f2);
                double x = cx + Math.cos(a) * rw * k, y = cy + Math.sin(a) * rh * k;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.closePath();
            lagoas.add(new Lagoa(p, cx, cy));
        }
    }

    private void montarLavouras(Random r) {
        int n = Math.max(8, mundo.lotes().size() * 3);
        Cultura[] cs = Cultura.values();
        int k = 0;
        for (Rectangle2D b : espalhar(r, n, 240, 600, 200, 400, 30)) {
            lavouras.add(new Lavoura(b, cs[(k++ + r.nextInt(2)) % cs.length], r.nextBoolean(), r.nextLong()));
        }
    }

    private void montarPastos(Random r) {
        int n = Math.max(3, mundo.lotes().size() * 2 / 3);
        for (Rectangle2D b : espalhar(r, n, 380, 600, 260, 400, 30)) {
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

    /** Capões: manchas de mata fechada no meio do campo (entram junto com a mata da borda). */
    private void montarCapoes(Random r) {
        int n = Math.max(4, mundo.lotes().size());
        Area a = new Area(mata);
        for (Rectangle2D b : espalhar(r, n, 260, 520, 220, 420, 20)) {
            double cx = b.getCenterX(), cy = b.getCenterY(), rw = b.getWidth() / 2, rh = b.getHeight() / 2;
            Path2D p = new Path2D.Double();
            double f1 = r.nextDouble() * 6, f2 = r.nextDouble() * 6;
            for (int i = 0; i <= 48; i++) {
                double ang = i * Math.PI * 2 / 48;
                double k = 0.86 + 0.1 * Math.sin(3 * ang + f1) + 0.06 * Math.sin(7 * ang + f2);
                double x = cx + Math.cos(ang) * rw * k, y = cy + Math.sin(ang) * rh * k;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.closePath();
            a.add(new Area(p));
            // árvores grandes na beirada do capão
            for (int i = 0; i < 10; i++) {
                double ang = r.nextDouble() * Math.PI * 2;
                double x = cx + Math.cos(ang) * (rw + 34), y = cy + Math.sin(ang) * (rh + 30);
                if (livre(x, y) && !pertoDeArvore(x, y, 46)) arvores.add(new double[]{x, y, r.nextInt(100)});
            }
        }
        mata = a;
    }

    private void montarCasas(Random r) {
        int n = Math.max(2, mundo.lotes().size() / 2 + 1);
        // perto da estrada: procura pontos na beira dos caminhos principais
        List<double[]> beira = new ArrayList<>();
        for (Estrada e : estradas) if (e.principal()) beira.addAll(amostrar(e.caminho(), 200));
        java.util.Collections.shuffle(beira, r);
        for (double[] p : beira) {
            if (casas.size() >= n) break;
            for (int lado = -1; lado <= 1; lado += 2) {
                double x = p[0] + lado * 240 - 60, y = p[1] + lado * 210 - 50;
                Rectangle2D rr = new Rectangle2D.Double(x, y, 120, 100);
                if (!livre(new Rectangle2D.Double(x - 30, y - 30, 180, 160))) continue;
                marcar(new Rectangle2D.Double(x - 30, y - 30, 180, 160));
                casas.add(new Casa(x, y, 120, 100, r.nextLong()));
                break;
            }
        }
    }

    private void montarBosques(Random r) {
        int n = Math.max(8, mundo.lotes().size() * 3);
        for (int b = 0; b < n; b++) {
            double cx = 0, cy = 0;
            boolean achou = false;
            for (int t = 0; t < 200 && !achou; t++) {
                cx = 260 + r.nextDouble() * (gW - 520);
                cy = 260 + r.nextDouble() * (gH - 520);
                achou = livre(cx, cy);
            }
            if (!achou) continue;
            double raio = 160 + r.nextDouble() * 220;
            int qtd = (int) (raio * raio / 1500);
            for (int i = 0; i < qtd; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * raio;
                double x = cx + Math.cos(a) * d * 1.25, y = cy + Math.sin(a) * d * 0.85;
                if (!livre(x, y) || !livre(x + 30, y) || !livre(x - 30, y)) continue;
                if (pertoDeArvore(x, y, 38)) continue;
                arvores.add(new double[]{x, y, r.nextInt(100)});
            }
        }
        // Árvores soltas pelo campo
        for (int t = 0; t < 6000; t++) {
            double x = r.nextDouble() * gW, y = r.nextDouble() * gH;
            if (r.nextDouble() > 0.12 || !livre(x, y) || !livre(x + 40, y) || !livre(x - 40, y)) continue;
            if (pertoDeArvore(x, y, 90)) continue;
            arvores.add(new double[]{x, y, r.nextInt(100)});
        }
        // Linha de árvores ao longo de algumas estradas
        for (Estrada e : estradas) {
            if (!e.principal()) continue;
            for (double[] p : amostrar(e.caminho(), 130)) {
                if (r.nextDouble() > 0.22) continue;
                for (int lado = -1; lado <= 1; lado += 2) {
                    double x = p[0] + lado * 4, y = p[1] + lado * 78;
                    if (livre(x, y) && !pertoDeArvore(x, y, 60) && !naAgua(x, y)) arvores.add(new double[]{x, y, r.nextInt(100)});
                }
            }
        }
    }

    private boolean pertoDeArvore(double x, double y, double d) {
        for (double[] a : arvores) if (Math.abs(a[0] - x) < d && Math.abs(a[1] - y) < d && Math.hypot(a[0] - x, a[1] - y) < d) return true;
        return false;
    }

    boolean naAgua(double x, double y) {
        if (rio != null && rio.contains(x, y)) return true;
        if (lagoGrande != null && lagoGrande.contains(x, y)) return true;
        for (Lagoa l : lagoas) if (l.forma().contains(x, y)) return true;
        return false;
    }

    private void montarCoisas(Random r) {
        // colinas: só uma sombra suave no chão
        for (int i = 0; i < Math.max(6, mundo.lotes().size() * 2); i++)
            coisas.add(new Coisa(COLINA, r.nextDouble() * gW, r.nextDouble() * gH, 260 + r.nextDouble() * 320, r.nextLong()));
        // pedras, tocos, flores e mato alto nos lugares livres
        for (int t = 0; t < 7000; t++) {
            double x = 250 + r.nextDouble() * (gW - 500), y = 250 + r.nextDouble() * (gH - 500);
            if (!livre(x, y) || naAgua(x, y)) continue;
            double s = r.nextDouble();
            int tipo = s < 0.04 ? PEDRA : s < 0.07 ? TOCO : s < 0.32 ? MOITA : s < 0.62 ? FLORES : MATO;
            if ((tipo == PEDRA || tipo == TOCO) && pertoDeArvore(x, y, 40)) continue;
            double tam = tipo == PEDRA ? 10 + r.nextDouble() * 16 : tipo == TOCO ? 9 + r.nextDouble() * 5
                : tipo == MOITA ? 12 + r.nextDouble() * 14 : 18 + r.nextDouble() * 26;
            coisas.add(new Coisa(tipo, x, y, tam, r.nextLong()));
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

    // ══════════════════════════════════════════════════════════════════════════
    // Etapa 9: o anel de regiões
    // ══════════════════════════════════════════════════════════════════════════

    /** Empurra tudo o que foi montado (no mundo de antes) para o lugar certo no mundo grande. */
    private void deslocar(double d) {
        AffineTransform t = AffineTransform.getTranslateInstance(d, d);
        List<Estrada> es = new ArrayList<>(estradas);
        estradas.clear();
        for (Estrada e : es) estradas.add(new Estrada(new Path2D.Double(e.caminho(), t), e.largura(), e.principal()));
        List<Ponte> ps = new ArrayList<>(pontes);
        pontes.clear();
        for (Ponte p : ps) pontes.add(new Ponte(p.cx() + d, p.cy() + d, p.angulo(), p.comprimento(), p.largura()));
        if (rio != null) rio = new Path2D.Double(rio, t);
        List<Lagoa> ls = new ArrayList<>(lagoas);
        lagoas.clear();
        for (Lagoa l : ls) lagoas.add(new Lagoa(new Path2D.Double(l.forma(), t), l.cx() + d, l.cy() + d));
        List<Lavoura> lv = new ArrayList<>(lavouras);
        lavouras.clear();
        for (Lavoura l : lv) lavouras.add(new Lavoura(mover(l.r(), d), l.cultura(), l.deitada(), l.semente()));
        List<Pasto> pa = new ArrayList<>(pastos);
        pastos.clear();
        for (Pasto p : pa) pastos.add(new Pasto(mover(p.r(), d), p.ladoPorteira(), p.posPorteira(), p.semente()));
        List<Casa> cs = new ArrayList<>(casas);
        casas.clear();
        for (Casa c : cs) casas.add(new Casa(c.x() + d, c.y() + d, c.w(), c.h(), c.semente()));
        List<Coisa> co = new ArrayList<>(coisas);
        coisas.clear();
        for (Coisa c : co) coisas.add(new Coisa(c.tipo(), c.x() + d, c.y() + d, c.tam(), c.semente()));
        for (double[] a : arvores) { a[0] += d; a[1] += d; }
        if (mata != null) mata = new Area(mata).createTransformedArea(t);
        formasEstradas.clear();
    }

    private static Rectangle2D mover(Rectangle2D r, double d) {
        return new Rectangle2D.Double(r.getX() + d, r.getY() + d, r.getWidth(), r.getHeight());
    }

    /** Em que região do anel fica o ponto (null = mundo de antes ou mata fechada). */
    public Regiao regiaoEm(double x, double y) {
        for (var e : regioes.entrySet()) if (e.getValue().contains(x, y)) return e.getKey();
        return null;
    }

    /** Quanto as estradas principais entram em cada região (múltiplo de 20: os pontos de dentro ficam iguais). */
    private static final int ENTRA_OESTE = 1400, ENTRA_LESTE = 640, ENTRA_NORTE = 1400, ENTRA_SUL = 1400;

    private void montarAnel(Random r) {
        double a = anel, iw = largDentro, ih = altDentro;
        regioes.put(Regiao.MATA, new Rectangle2D.Double(a, 0, iw, a));
        regioes.put(Regiao.SERRA, new Rectangle2D.Double(a, a + ih, iw, a));
        regioes.put(Regiao.CERRADO, new Rectangle2D.Double(0, a, a, ih));
        regioes.put(Regiao.LAGO, new Rectangle2D.Double(a + iw, a, a, ih));

        // Grade de ocupação nova, do mundo inteiro: o miolo e as bordas não recebem nada
        gW = largura; gH = altura;
        gw = (gW + CEL - 1) / CEL; gh = (gH + CEL - 1) / CEL;
        ocupado = new boolean[gh][gw];
        marcar(new Rectangle2D.Double(a - 260, a - 260, iw + 520, ih + 520));
        int borda = 300;
        marcar(new Rectangle2D.Double(0, 0, gW, borda));
        marcar(new Rectangle2D.Double(0, gH - borda, gW, borda));
        marcar(new Rectangle2D.Double(0, 0, borda, gH));
        marcar(new Rectangle2D.Double(gW - borda, 0, borda, gH));
        for (double[] c : new double[][]{{0, 0}, {a + iw, 0}, {0, a + ih}, {a + iw, a + ih}})
            marcar(new Rectangle2D.Double(c[0] - 120, c[1] - 120, a + 240, a + 240));

        // 1. Rio mais comprido: atravessa a mata e a serra (o pedaço de dentro fica igual)
        if (colunaRio() >= 0) {
            Path2D p = new Path2D.Double();
            List<double[]> dir = new ArrayList<>();
            for (double y = -a - 60; y <= ih + a + 60; y += 16) {
                double x = xRio(y), w = larguraRio(y) / 2;
                if (y == -a - 60) p.moveTo(x - w + a, y + a); else p.lineTo(x - w + a, y + a);
                dir.add(new double[]{x + w + a, y + a});
            }
            for (int i = dir.size() - 1; i >= 0; i--) p.lineTo(dir.get(i)[0], dir.get(i)[1]);
            p.closePath();
            rio = p;
        }

        // 2. Estradas principais entram nas regiões e acabam numa clareira (o ponto de parada)
        List<Path2D> novos = new ArrayList<>();   // pedaços novos de caminho (para as pontes e para abrir a mata)
        List<double[]> pontasN = new ArrayList<>(), pontasS = new ArrayList<>();
        int cols = mundo.colunas(), lins = mundo.linhas(), k = 0;
        for (int l = 1; l < lins; l++, k++) {
            Path2D p = new Path2D.Double();
            for (double x = 120 - ENTRA_OESTE; x <= iw - 120 + ENTRA_LESTE; x += 20) {
                double y = yEstrada(l, x);
                if (x == 120 - ENTRA_OESTE) p.moveTo(x + a, y + a); else p.lineTo(x + a, y + a);
            }
            estradas.set(k, new Estrada(p, 64, true));
            if (l == 1) {
                double xo = 120 - ENTRA_OESTE, xl = iw - 120 + ENTRA_LESTE;
                paradas.put(Regiao.CERRADO, new double[]{xo + a + 40, yEstrada(l, xo) + a});
                paradas.put(Regiao.LAGO, new double[]{xl + a - 40, yEstrada(l, xl) + a});
            }
            novos.add(p);
        }
        for (int c = 1; c < cols; c++, k++) {
            Path2D p = new Path2D.Double();
            for (double y = 120 - ENTRA_NORTE; y <= ih - 120 + ENTRA_SUL; y += 20) {
                double x = xEstrada(c, y);
                if (y == 120 - ENTRA_NORTE) p.moveTo(x + a, y + a); else p.lineTo(x + a, y + a);
            }
            estradas.set(k, new Estrada(p, 64, true));
            double yn = 120 - ENTRA_NORTE, ys = ih - 120 + ENTRA_SUL;
            pontasN.add(new double[]{xEstrada(c, yn) + a, yn + a + 40});
            pontasS.add(new double[]{xEstrada(c, ys) + a, ys + a - 40});
            novos.add(p);
        }
        // Mundo pequeno (sem estrada de um lado): uma trilha até o lote mais perto
        if (!paradas.containsKey(Regiao.CERRADO)) trilhaReserva(Regiao.CERRADO, novos);
        if (!paradas.containsKey(Regiao.LAGO)) trilhaReserva(Regiao.LAGO, novos);
        if (pontasN.isEmpty()) pontasN.add(trilhaReserva(Regiao.MATA, novos));
        if (pontasS.isEmpty()) pontasS.add(trilhaReserva(Regiao.SERRA, novos));
        paradas.putIfAbsent(Regiao.MATA, pontasN.get(0));
        paradas.putIfAbsent(Regiao.SERRA, pontasS.get(0));
        // Trilhas ligando as pontas das estradas (dá para passear pela mata e pela serra);
        // se o rio corta a região, a trilha atravessa numa ponte até uma clareira do outro lado
        List<double[]> trilhaN = new ArrayList<>(pontasN), trilhaS = new ArrayList<>(pontasS);
        if (colunaRio() >= 0) {
            double[] un = trilhaN.get(trilhaN.size() - 1), us = trilhaS.get(trilhaS.size() - 1);
            double xrn = xRio(un[1] - a) + a, xrs = xRio(us[1] - a) + a;
            if (xrn > un[0]) trilhaN.add(new double[]{Math.min(a + iw - 500, xrn + 700), un[1] + 60});
            if (xrs > us[0]) trilhaS.add(new double[]{Math.min(a + iw - 500, xrs + 700), us[1] - 60});
            for (List<double[]> t : List.of(trilhaN, trilhaS)) {
                double[] f = t.get(t.size() - 1);
                if (!t.equals(pontasN) && !t.equals(pontasS)) marcar(new Ellipse2D.Double(f[0] - 170, f[1] - 140, 340, 280));
            }
        }
        trilhaEntre(trilhaN, 110, novos);
        trilhaEntre(trilhaS, -110, novos);

        // 3. Lago grande, com areia e um píer de madeira de frente para a estrada
        Rectangle2D rl = regioes.get(Regiao.LAGO);
        double[] pl = paradas.get(Regiao.LAGO);
        double lcx = rl.getX() + 1240, lcy = rl.getCenterY(), lrw = 560, lrh = ih * 0.34;
        Path2D lago = new Path2D.Double();
        double f1 = r.nextDouble() * 6, f2 = r.nextDouble() * 6;
        for (int i = 0; i <= 90; i++) {
            double ang = i * Math.PI * 2 / 90;
            double q = 1 + 0.07 * Math.sin(3 * ang + f1) + 0.05 * Math.sin(7 * ang + f2);
            double x = lcx + Math.cos(ang) * lrw * q, y = lcy + Math.sin(ang) * lrh * q;
            if (i == 0) lago.moveTo(x, y); else lago.lineTo(x, y);
        }
        lago.closePath();
        lagoGrande = lago;
        double margem = lcx;
        while (margem > rl.getX() && lago.contains(margem, pl[1])) margem -= 4;
        piers.add(new Rectangle2D.Double(margem - 40, pl[1] - 17, 320, 34));
        marcar(new BasicStroke(160).createStrokedShape(lago));
        marcarForma(lago);
        marcar(new Rectangle2D.Double(margem - 60, pl[1] - 60, 360, 120));

        // Estradas, rio e clareiras ficam livres
        for (Path2D p : novos) marcar(new BasicStroke(130).createStrokedShape(p));
        if (rio != null) marcar(new BasicStroke(110).createStrokedShape(rio));
        for (double[] p : paradas.values()) marcar(new Ellipse2D.Double(p[0] - 170, p[1] - 150, 340, 300));

        // 4. Mirante (na serra, um pouco abaixo da trilha) e colmeia do mato (no cerrado, perto da clareira)
        double[] ps = pontasS.size() > 1 ? new double[]{(pontasS.get(0)[0] + pontasS.get(1)[0]) / 2, (pontasS.get(0)[1] + pontasS.get(1)[1]) / 2} : pontasS.get(0);
        mirante = new double[]{ps[0], Math.min(gH - 420, ps[1] + 250)};
        Path2D sobe = new Path2D.Double();
        sobe.moveTo(ps[0], ps[1] - 30);
        sobe.curveTo(ps[0] + 40, ps[1] + 60, mirante[0] - 40, mirante[1] - 80, mirante[0], mirante[1]);
        estradas.add(new Estrada(sobe, 36, false));
        novos.add(sobe);
        marcar(new Ellipse2D.Double(mirante[0] - 140, mirante[1] - 140, 280, 240));
        marcar(new BasicStroke(90).createStrokedShape(sobe));
        double[] pc = paradas.get(Regiao.CERRADO);
        colmeia = new double[]{pc[0] + 230, pc[1] - 170};
        marcar(new Ellipse2D.Double(colmeia[0] - 70, colmeia[1] - 70, 140, 120));

        // 5. Pontes onde os caminhos novos cruzam o rio
        if (rio != null) for (Path2D p : novos) pontesEm(p, novos.indexOf(p) < cols - 1 + lins - 1 ? 64 : 40);

        // 6. Mata: borda de fora, cantos fechados e o que já era; abre passagem nos caminhos novos
        Area m = mata == null ? new Area() : new Area(mata);
        m.add(bordaDeFora());
        for (double[] c : new double[][]{{0, 0}, {a + iw, 0}, {0, a + ih}, {a + iw, a + ih}}) m.add(canto(c[0], c[1], a, r));
        Area dentroDoMiolo = new Area(new Rectangle2D.Double(a + 480, a + 480, iw - 960, ih - 960));
        for (Path2D p : novos) {
            Area corredor = new Area(new BasicStroke(170, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(p));
            corredor.subtract(dentroDoMiolo);
            m.subtract(corredor);
        }
        for (double[] p : paradas.values()) m.subtract(new Area(new Ellipse2D.Double(p[0] - 190, p[1] - 160, 380, 320)));
        for (List<double[]> t : List.of(trilhaN, trilhaS)) {   // clareira do outro lado do rio
            double[] f = t.get(t.size() - 1);
            m.subtract(new Area(new Ellipse2D.Double(f[0] - 190, f[1] - 160, 380, 320)));
        }
        mata = m;

        // 7. O que tem em cada região
        regiaoMata(r);
        regiaoCerrado(r);
        regiaoSerra(r);
        regiaoLago(r);

        for (Estrada e : estradas)
            formasEstradas.add(new BasicStroke((float) e.largura(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(e.caminho()));
    }

    /** Mundo com 0 ou 1 fazenda: não tem estrada daquele lado; abre uma trilha do lote mais perto até a região. */
    private double[] trilhaReserva(Regiao g, List<Path2D> novos) {
        Rectangle2D rg = regioes.get(g);
        Mundo.Lote melhor = null;
        double md = Double.MAX_VALUE;
        for (Mundo.Lote l : mundo.lotes()) {
            double d = Math.hypot(l.centroX() - rg.getCenterX(), l.centroY() - rg.getCenterY());
            if (d < md) { md = d; melhor = l; }
        }
        double sx, sy, ex, ey;
        switch (g) {
            case CERRADO -> { sx = melhor.x0 + 60; sy = melhor.y0 + 505; ex = 720; ey = sy; }
            case LAGO -> { sx = melhor.x0 + Mundo.LOTE_W - 60; sy = melhor.y0 + 505; ex = rg.getX() + 520; ey = sy; }
            case MATA -> { sx = melhor.centroX(); sy = melhor.y0 + 60; ex = sx; ey = 720; }
            default -> { sx = melhor.centroX(); sy = melhor.y0 + Mundo.LOTE_H - 60; ex = sx; ey = altura - 720; }
        }
        Path2D p = ramal(sx, sy, ex, ey, g == Regiao.CERRADO || g == Regiao.LAGO);
        estradas.add(new Estrada(p, 48, false));
        novos.add(p);
        double[] fim = {ex, ey};
        paradas.put(g, fim);
        return fim;
    }

    /** Trilha de terra ligando as pontas (em curva, para baixo ou para cima conforme "barriga"). */
    private void trilhaEntre(List<double[]> pontas, double barriga, List<Path2D> novos) {
        for (int i = 0; i + 1 < pontas.size(); i++) {
            double[] p = pontas.get(i), q = pontas.get(i + 1);
            Path2D t = new Path2D.Double();
            t.moveTo(p[0], p[1]);
            double d = q[0] - p[0];
            t.curveTo(p[0] + d * 0.3, p[1] + barriga, q[0] - d * 0.3, q[1] - barriga * 0.6, q[0], q[1]);
            estradas.add(new Estrada(t, 40, false));
            novos.add(t);
        }
    }

    /** Ponte em cada trecho do caminho que passa por cima do rio. */
    private void pontesEm(Path2D caminho, double largura) {
        List<double[]> pts = amostrar(caminho, 6);
        int i = 0;
        while (i < pts.size()) {
            double[] p0 = pts.get(i);
            boolean dentroDoMiolo = p0[0] > anel && p0[0] < anel + largDentro && p0[1] > anel && p0[1] < anel + altDentro;
            if (dentroDoMiolo || !rio.contains(p0[0], p0[1])) { i++; continue; }
            int j = i;
            while (j + 1 < pts.size() && rio.contains(pts.get(j + 1)[0], pts.get(j + 1)[1])) j++;
            double[] pa = pts.get(Math.max(0, i - 1)), pb = pts.get(Math.min(pts.size() - 1, j + 1));
            double ang = Math.atan2(pb[1] - pa[1], pb[0] - pa[0]);
            double comp = Math.hypot(pb[0] - pa[0], pb[1] - pa[1]) + 46;
            pontes.add(new Ponte((pa[0] + pb[0]) / 2, (pa[1] + pb[1]) / 2, ang, comp, largura + 18));
            i = j + 1;
        }
    }

    /** Mata fechada na beira do mundo grande. */
    private Area bordaDeFora() {
        Area fora = new Area(new Rectangle2D.Double(-200, -200, largura + 400, altura + 400));
        Path2D dentro = new Path2D.Double();
        int passos = 480;
        for (int i = 0; i <= passos; i++) {
            double t = i / (double) passos;
            double[] p = perimetro(t, largura, altura);
            double fundo = 250 + 70 * Math.sin(t * 131) + 34 * Math.sin(t * 337 + 1);
            double x = p[0] + p[2] * fundo, y = p[1] + p[3] * fundo;
            if (i == 0) dentro.moveTo(x, y); else dentro.lineTo(x, y);
        }
        dentro.closePath();
        fora.subtract(new Area(dentro));
        return fora;
    }

    /** Canto do anel: mata fechada, com a beirada recortada em bolas. */
    private static Area canto(double x, double y, double lado, Random r) {
        Area c = new Area(new Rectangle2D.Double(x - 40, y - 40, lado + 80, lado + 80));
        for (int i = 0; i < 40; i++) {
            double t = r.nextDouble(), rr = 70 + r.nextDouble() * 90;
            double[][] beiras = {{x + t * lado, y - 40}, {x + t * lado, y + lado + 40}, {x - 40, y + t * lado}, {x + lado + 40, y + t * lado}};
            double[] b = beiras[i % 4];
            c.add(new Area(new Ellipse2D.Double(b[0] - rr, b[1] - rr, rr * 2, rr * 2)));
        }
        return c;
    }

    /** Pontos de uma grade com tremida dentro da região (só onde está livre). */
    private List<double[]> grade(Rectangle2D area, double passo, double tremida, Random r) {
        List<double[]> out = new ArrayList<>();
        for (double y = area.getY() + passo / 2; y < area.getMaxY(); y += passo)
            for (double x = area.getX() + passo / 2; x < area.getMaxX(); x += passo) {
                double px = x + (r.nextDouble() - 0.5) * tremida, py = y + (r.nextDouble() - 0.5) * tremida;
                if (area.contains(px, py) && livre(px, py)) out.add(new double[]{px, py});
            }
        return out;
    }

    /** Pontos soltos ao acaso dentro da região (só onde está livre). */
    private List<double[]> soltos(Rectangle2D area, int n, Random r) {
        List<double[]> out = new ArrayList<>();
        for (int t = 0; t < n * 6 && out.size() < n; t++) {
            double x = area.getX() + r.nextDouble() * area.getWidth(), y = area.getY() + r.nextDouble() * area.getHeight();
            if (livre(x, y) && !naAgua(x, y)) out.add(new double[]{x, y});
        }
        return out;
    }

    private boolean pertoDeEstrada(double x, double y, double d) {
        for (Estrada e : estradas) {
            Rectangle2D b = e.caminho().getBounds2D();
            if (x < b.getX() - d || x > b.getMaxX() + d || y < b.getY() - d || y > b.getMaxY() + d) continue;
            for (double[] p : amostrar(e.caminho(), 30)) if (Math.abs(p[0] - x) < d && Math.abs(p[1] - y) < d) return true;
        }
        return false;
    }

    /** Mata (norte): árvores altas bem juntas, folhas no chão, moitas de araçá e cogumelos nas sombras. */
    private void regiaoMata(Random r) {
        Rectangle2D g = regioes.get(Regiao.MATA);
        for (int i = 0; i < 3; i++) {   // clareiras
            double cx = g.getX() + 500 + r.nextDouble() * (g.getWidth() - 1000), cy = g.getY() + 600 + r.nextDouble() * (g.getHeight() - 1100);
            if (!livre(cx, cy)) continue;
            marcar(new Ellipse2D.Double(cx - 170, cy - 130, 340, 260));
            for (int f = 0; f < 10; f++) coisas.add(new Coisa(FLORES, cx + (r.nextDouble() - 0.5) * 260, cy + (r.nextDouble() - 0.5) * 180, 18 + r.nextDouble() * 20, r.nextLong()));
        }
        for (double[] p : grade(g, 82, 46, r)) arvores.add(new double[]{p[0], p[1], 1000 + r.nextInt(100)});
        for (double[] p : soltos(g, 2600, r)) coisas.add(new Coisa(FOLHAS, p[0], p[1], 14 + r.nextDouble() * 14, r.nextLong()));
        for (double[] p : soltos(g, 900, r)) coisas.add(new Coisa(MOITA, p[0], p[1] + 20, 12 + r.nextDouble() * 12, r.nextLong()));
        for (double[] p : soltos(g, 600, r)) coisas.add(new Coisa(FLORES, p[0] + 20, p[1] + 26, 14 + r.nextDouble() * 12, r.nextLong()));
        for (double[] p : soltos(g, 70, r)) coisas.add(new Coisa(TOCO, p[0] + 30, p[1] + 20, 9 + r.nextDouble() * 6, r.nextLong()));
    }

    /** Cerrado (oeste): capim dourado, árvores tortas espaçadas, cupinzeiros, pequizeiros e canela-de-ema. */
    private void regiaoCerrado(Random r) {
        Rectangle2D g = regioes.get(Regiao.CERRADO);
        for (double[] p : grade(g, 230, 150, r)) arvores.add(new double[]{p[0], p[1], 2000 + r.nextInt(100)});
        for (double[] p : soltos(g, 46, r)) {
            if (pertoDeEstrada(p[0], p[1], 70)) continue;
            coisas.add(new Coisa(CUPIM, p[0], p[1], 15 + r.nextDouble() * 12, r.nextLong()));
            marcar(new Rectangle2D.Double(p[0] - 40, p[1] - 40, 80, 80));
        }
        for (double[] p : soltos(g, 1800, r)) coisas.add(new Coisa(MATO, p[0], p[1], 20 + r.nextDouble() * 26, r.nextLong()));
        for (double[] p : soltos(g, 420, r)) coisas.add(new Coisa(MOITA, p[0], p[1], 13 + r.nextDouble() * 12, r.nextLong()));
        for (double[] p : soltos(g, 900, r)) coisas.add(new Coisa(FLORES, p[0], p[1], 16 + r.nextDouble() * 20, r.nextLong()));
    }

    /** Serra (sul): rochedos, cascalho e pedregulhos que às vezes têm minério. */
    private void regiaoSerra(Random r) {
        Rectangle2D g = regioes.get(Regiao.SERRA);
        for (double[] p : soltos(g, 80, r)) {
            if (pertoDeEstrada(p[0], p[1], 110)) continue;
            double tam = 50 + r.nextDouble() * 70;
            coisas.add(new Coisa(ROCHA, p[0], p[1], tam, r.nextLong()));
            marcar(new Rectangle2D.Double(p[0] - tam - 30, p[1] - tam * 0.6 - 30, tam * 2 + 60, tam * 1.2 + 60));
        }
        for (double[] p : soltos(g, 160, r)) {
            if (pertoDeEstrada(p[0], p[1], 60)) continue;
            coisas.add(new Coisa(PEDRA, p[0], p[1], 17 + r.nextDouble() * 9, r.nextLong()));   // pedregulho (picareta)
            marcar(new Rectangle2D.Double(p[0] - 30, p[1] - 30, 60, 60));
        }
        for (double[] p : soltos(g, 420, r)) coisas.add(new Coisa(PEDRA, p[0], p[1], 6 + r.nextDouble() * 8, r.nextLong()));
        for (double[] p : soltos(g, 700, r)) coisas.add(new Coisa(MATO, p[0], p[1], 16 + r.nextDouble() * 20, r.nextLong()));
        for (double[] p : soltos(g, 160, r)) coisas.add(new Coisa(FLORES, p[0], p[1], 14 + r.nextDouble() * 14, r.nextLong()));
        for (double[] p : grade(g, 380, 260, r)) if (r.nextDouble() < 0.55) arvores.add(new double[]{p[0], p[1], r.nextInt(100)});
    }

    /** Lago grande (leste): margem de areia, árvores em volta, moitas e capim. */
    private void regiaoLago(Random r) {
        Rectangle2D g = regioes.get(Regiao.LAGO);
        for (double[] p : grade(g, 170, 110, r)) if (r.nextDouble() < 0.55) arvores.add(new double[]{p[0], p[1], r.nextInt(100)});
        for (double[] p : soltos(g, 700, r)) coisas.add(new Coisa(MATO, p[0], p[1], 18 + r.nextDouble() * 24, r.nextLong()));
        for (double[] p : soltos(g, 300, r)) coisas.add(new Coisa(MOITA, p[0], p[1], 12 + r.nextDouble() * 12, r.nextLong()));
        for (double[] p : soltos(g, 400, r)) coisas.add(new Coisa(FLORES, p[0], p[1], 16 + r.nextDouble() * 20, r.nextLong()));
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
