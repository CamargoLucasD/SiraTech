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

    /** Formas das estradas (onde se pode pisar com certeza, junto com as pontes). */
    private final List<Shape> formasEstradas = new ArrayList<>();

    private static final int CEL = 100;
    private boolean[][] ocupado;           // grade de 100 px para espalhar as coisas sem encavalar
    private final int gw, gh;

    private Campo(Mundo m) {
        this.mundo = m;
        this.largura = m.largura();
        this.altura = m.altura();
        this.gw = (largura + CEL - 1) / CEL;
        this.gh = (altura + CEL - 1) / CEL;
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
        Random r = new Random(7919L * mundo.lotes().size() + 31L * largura + altura);
        ocupado = new boolean[gh][gw];
        // Lotes e a borda do mundo não recebem nada
        for (Mundo.Lote l : mundo.lotes()) marcar(new Rectangle2D.Double(l.x0 - 40, l.y0 - 40, Mundo.LOTE_W + 80, Mundo.LOTE_H + 80));
        int borda = 330;
        marcar(new Rectangle2D.Double(0, 0, largura, borda));
        marcar(new Rectangle2D.Double(0, altura - borda, largura, borda));
        marcar(new Rectangle2D.Double(0, 0, borda, altura));
        marcar(new Rectangle2D.Double(largura - borda, 0, borda, altura));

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
    }

    // ── Mata da borda ─────────────────────────────────────────────────────────
    private void montarMata(Random r) {
        Area fora = new Area(new Rectangle2D.Double(-200, -200, largura + 400, altura + 400));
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
    private double[] perimetro(double t) {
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
        double xa = 120, xb = largura - 120, ya = 120, yb = altura - 120;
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
            double yE = lote.y0 + 504;
            // esquerda e direita (só para dentro do mundo: na borda é mata)
            if (lote.col > 0)
                estradas.add(new Estrada(ramal(lote.x0 + 100, yE, xEstrada(lote.col, yE), yE, true), larg, false));
            if (lote.col < cols - 1)
                estradas.add(new Estrada(ramal(lote.x0 + Mundo.LOTE_W - 100, yE, xEstrada(lote.col + 1, yE), yE, true), larg, false));
            // em cima (e embaixo na Vila)
            double xC = vila ? lote.x0 + 800 : lote.mx(664);
            if (lote.lin > 0)
                estradas.add(new Estrada(ramal(xC, lote.y0 + (vila ? 60 : 100), xC, yEstrada(lote.lin, xC), false), vila ? 70 : 46, false));
            if (vila && lote.lin < lins - 1)
                estradas.add(new Estrada(ramal(xC, lote.y0 + Mundo.LOTE_H - 60, xC, yEstrada(lote.lin + 1, xC), false), 70, false));
            // porteira de baixo das fazendas
            if (!vila && lote.lin < lins - 1) {
                double xB = lote.mx(620);
                estradas.add(new Estrada(ramal(xB, lote.y0 + Mundo.LOTE_H - 100, xB, yEstrada(lote.lin + 1, xB), false), 40, false));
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
        for (double y = -60; y <= altura + 60; y += 16) {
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
            double x = r.nextDouble() * (largura - w), y = r.nextDouble() * (altura - h);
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
                cx = 260 + r.nextDouble() * (largura - 520);
                cy = 260 + r.nextDouble() * (altura - 520);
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
            double x = r.nextDouble() * largura, y = r.nextDouble() * altura;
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

    private boolean naAgua(double x, double y) {
        if (rio != null && rio.contains(x, y)) return true;
        for (Lagoa l : lagoas) if (l.forma().contains(x, y)) return true;
        return false;
    }

    private void montarCoisas(Random r) {
        // colinas: só uma sombra suave no chão
        for (int i = 0; i < Math.max(6, mundo.lotes().size() * 2); i++)
            coisas.add(new Coisa(COLINA, r.nextDouble() * largura, r.nextDouble() * altura, 260 + r.nextDouble() * 320, r.nextLong()));
        // pedras, tocos, flores e mato alto nos lugares livres
        for (int t = 0; t < 7000; t++) {
            double x = 250 + r.nextDouble() * (largura - 500), y = 250 + r.nextDouble() * (altura - 500);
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
        for (Coisa c : coisas) {
            double s = c.tam();
            switch (c.tipo()) {
                case PEDRA -> { if (!c.pedregulho()) a.add(new Ellipse2D.Double(c.x() - s * 0.8, c.y() - s * 0.45, s * 1.6, s * 0.9)); }
                case TOCO -> a.add(new Ellipse2D.Double(c.x() - s * 0.7, c.y() - s * 0.4, s * 1.4, s * 0.8));
                case FENO -> a.add(new Ellipse2D.Double(c.x() - s, c.y() - s * 0.6, s * 2, s * 1.2));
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
        return false;
    }
}
