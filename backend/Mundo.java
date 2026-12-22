package backend;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Mundo — a planta do mapa com várias fazendas.
 *
 * O mapa é uma grade de lotes do mesmo tamanho (1600 x 1200, o cenário de uma fazenda),
 * separados por estradas. Cada fazenda do banco ganha um lote; a cidade fica no lote
 * mais perto do meio; os lotes que sobram ficam livres (terreno à venda no jogo).
 *
 * Copiado do SIRATECH-SIMULADOR — a mesma conta existe lá — as duas precisam dar o mesmo resultado,
 * para a vaca aparecer no mesmo lugar nos dois.
 *
 * Coordenadas: "mundo" = pixels do mapa inteiro; "local" = pixels dentro do lote (0..1600, 0..1200).
 */
public final class Mundo {

    public static final int LOTE_W = 1600;
    public static final int LOTE_H = 1200;
    /** Largura da faixa de estrada entre os lotes. */
    public static final int VAO = 1200;   // campo aberto entre os lotes (estradas, rio, lavouras, pastos, bosques)
    /** Borda de mato em volta do mundo. */
    public static final int MARGEM = 800;
    /**
     * Etapa 9: anel de regiões em volta do mundo antigo (mata ao norte, lago a leste, serra ao sul,
     * cerrado a oeste). Tudo de antes fica igual, só deslocado de ANEL para a direita e para baixo.
     * Save antigo (versão 1) soma ANEL na posição do fazendeiro e do cavalo ao abrir.
     */
    public static final int ANEL = 2000;

    /** Cerca de cada fazenda, em coordenadas locais do lote. */
    public static final int AREA_X1 = 200, AREA_Y1 = 200, AREA_X2 = 1400, AREA_Y2 = 1000;
    public static final double CENTRO_X = 800, CENTRO_Y = 600;

    public enum Tipo { FAZENDA, CIDADE, LIVRE }

    /**
     * Mundo aberto: cada fazenda fica num bioma (o mesmo no jogo e no sistema). A Vila fica no
     * meio, numa área de transição (campo comum). O bioma muda o chão, as árvores, o que se acha
     * no mato e um pouco o clima e o pasto da fazenda.
     */
    public enum Bioma {
        CERRADO("Cerrado", "capim dourado e árvores tortas · a seca pesa mais"),
        MATA("Mata Atlântica", "mata fechada e úmida · a geada pega menos"),
        PANTANAL("Pantanal", "lagoas, brejos e peixes · a cheia é mais forte"),
        SERRA("Serra", "pedras com minério · o capim cresce devagar"),
        PAMPA("Pampa", "campo nativo: o capim cresce rápido · a geada é mais forte"),
        CAATINGA("Caatinga", "mandacaru e chão seco · seca forte, capim devagar");
        public final String nome, desc;
        Bioma(String nome, String desc) { this.nome = nome; this.desc = desc; }
    }

    /** Quanto cada lote sai do lugar da grade (para as fazendas e a Vila não ficarem alinhadas). */
    public static final double DESVIO_X = 340, DESVIO_Y = 320;

    /** Um lote do mapa. */
    public static final class Lote {
        public final int indice, col, lin;
        public final double x0, y0;
        /** Quanto o lote saiu do lugar da grade (mundo aberto: nada alinhado). */
        public final double dx, dy;
        public final Tipo tipo;
        public final Fazenda fazenda;
        /** Cenário virado de lado (lago à direita em vez de à esquerda), para as fazendas não ficarem iguais. */
        public final boolean espelhoX;
        /** Bioma do lote (null na Vila, que fica na transição). */
        public Bioma bioma;

        Lote(int indice, int col, int lin, int cols, Tipo tipo, Fazenda fazenda, boolean espelhoX) {
            this.indice = indice; this.col = col; this.lin = lin;
            java.util.SplittableRandom r = new java.util.SplittableRandom(indice * 7919L + cols * 104729L + 17);
            double sx = r.nextDouble() * 2 - 1, sy = 0.45 + r.nextDouble() * 0.55;
            this.dx = Math.round(sx * DESVIO_X);
            this.dy = Math.round(((col + lin) % 2 == 0 ? -1 : 1) * sy * DESVIO_Y);   // vizinhos: um sobe, o outro desce
            this.x0 = ANEL + MARGEM + col * (double) (LOTE_W + VAO) + dx;
            this.y0 = ANEL + MARGEM + lin * (double) (LOTE_H + VAO) + dy;
            this.tipo = tipo; this.fazenda = fazenda; this.espelhoX = espelhoX;
        }

        /** Onde o lote ficava na grade de antes (saves da versão 2). */
        public double x0Antigo() { return x0 - dx; }
        public double y0Antigo() { return y0 - dy; }

        /** Ponto local do cenário (como desenhado pelo artista) → mundo. */
        public double mx(double lx) { return x0 + (espelhoX ? LOTE_W - lx : lx); }
        public double my(double ly) { return y0 + ly; }
        /** Ponto do mundo → local do cenário. */
        public double lx(double wx) { double l = wx - x0; return espelhoX ? LOTE_W - l : l; }
        public double ly(double wy) { return wy - y0; }

        public double centroX() { return x0 + CENTRO_X; }
        public double centroY() { return y0 + CENTRO_Y; }

        /** Cerca da fazenda em coordenadas do mundo (é simétrica, então o espelho não muda). */
        public double cercaX1() { return x0 + AREA_X1; }
        public double cercaX2() { return x0 + AREA_X2; }
        public double cercaY1() { return y0 + AREA_Y1; }
        public double cercaY2() { return y0 + AREA_Y2; }

        public boolean dentroDaCerca(double wx, double wy) {
            return wx >= cercaX1() && wx <= cercaX2() && wy >= cercaY1() && wy <= cercaY2();
        }

        public boolean contem(double wx, double wy) {
            return wx >= x0 && wx < x0 + LOTE_W && wy >= y0 && wy < y0 + LOTE_H;
        }

        public String nome() {
            return switch (tipo) {
                case FAZENDA -> fazenda.getNome();
                case CIDADE -> "Vila";
                case LIVRE -> "Terreno livre";
            };
        }

        // ── GPS ───────────────────────────────────────────────────────────────
        private double raio() {
            return fazenda != null && fazenda.getRaioMetros() > 0 ? fazenda.getRaioMetros() : 500.0;
        }
        /** Metros por pixel: o raio da fazenda vai do centro até a cerca. */
        private double mppX() { return raio() / ((AREA_X2 - AREA_X1) / 2.0); }
        private double mppY() { return raio() / ((AREA_Y2 - AREA_Y1) / 2.0); }

        public double latitude(double wy) {
            return fazenda.getLatitudeCentro() + (centroY() - wy) * mppY() / 111320.0;
        }
        public double longitude(double wx) {
            double cos = Math.cos(Math.toRadians(fazenda.getLatitudeCentro()));
            return fazenda.getLongitudeCentro() + (wx - centroX()) * mppX() / (111320.0 * cos);
        }
        /** GPS → ponto do mundo {x, y}. */
        public double[] doGps(double lat, double lon) {
            double cos = Math.cos(Math.toRadians(fazenda.getLatitudeCentro()));
            double x = centroX() + (lon - fazenda.getLongitudeCentro()) * 111320.0 * cos / mppX();
            double y = centroY() - (lat - fazenda.getLatitudeCentro()) * 111320.0 / mppY();
            return new double[]{x, y};
        }
    }

    private final List<Lote> lotes;
    private final int cols, linhas;

    private Mundo(List<Lote> lotes, int cols, int linhas) {
        this.lotes = Collections.unmodifiableList(lotes);
        this.cols = cols; this.linhas = linhas;
    }

    private static volatile Mundo atual = montar(List.of());

    /** Mundo em uso (o simulador monta ao carregar as fazendas). */
    public static Mundo atual() { return atual; }
    public static void usar(Mundo m) { atual = m; }

    /**
     * Monta a grade. As fazendas são ordenadas pelo id, então a mesma lista
     * sempre dá o mesmo mapa (no simulador e no sistema).
     */
    public static Mundo montar(List<Fazenda> fazendasEntrada) {
        List<Fazenda> fazendas = new ArrayList<>(fazendasEntrada);
        fazendas.sort(Comparator.comparingInt(Fazenda::getId));
        int celulas = fazendas.size() + 1;
        int cols = (int) Math.ceil(Math.sqrt(celulas));
        int linhas = (int) Math.ceil(celulas / (double) cols);

        // Cidade: a célula mais perto do meio da grade (empate: a de cima, depois a da esquerda)
        double mc = (cols - 1) / 2.0, ml = (linhas - 1) / 2.0;
        int cidade = 0;
        double melhor = Double.MAX_VALUE;
        for (int i = 0; i < cols * linhas; i++) {
            double d = Math.hypot(i % cols - mc, i / cols - ml);
            if (d < melhor - 1e-9) { melhor = d; cidade = i; }
        }

        List<Lote> lotes = new ArrayList<>();
        int f = 0;
        for (int i = 0; i < cols * linhas; i++) {
            int c = i % cols, l = i / cols;
            if (i == cidade) {
                lotes.add(new Lote(i, c, l, cols, Tipo.CIDADE, null, false));
            } else if (f < fazendas.size()) {
                lotes.add(new Lote(i, c, l, cols, Tipo.FAZENDA, fazendas.get(f), f % 2 == 1));
                f++;
            } else {
                lotes.add(new Lote(i, c, l, cols, Tipo.LIVRE, null, false));
            }
        }
        Mundo m = new Mundo(lotes, cols, linhas);
        m.escolherBiomas();
        return m;
    }

    /**
     * Onde cada bioma "puxa" no mapa (fração da largura/altura): mata ao norte, serra ao sul,
     * cerrado a oeste, pantanal a leste, caatinga no nordeste e pampa no sudoeste.
     */
    public static double[] polo(Bioma b) {
        return switch (b) {
            case MATA -> new double[]{0.5, 0.0};
            case SERRA -> new double[]{0.5, 1.0};
            case CERRADO -> new double[]{0.0, 0.5};
            case PANTANAL -> new double[]{1.0, 0.5};
            case CAATINGA -> new double[]{1.0, 0.0};
            case PAMPA -> new double[]{0.0, 1.0};
        };
    }

    /**
     * Cada fazenda ganha um bioma diferente (o que fica mais perto do lado do mapa dela);
     * com mais de 6 fazendas, repete. Terreno livre fica com o bioma mais perto.
     */
    private void escolherBiomas() {
        double w = largura(), h = altura();
        List<Lote> faz = new ArrayList<>(fazendas());
        java.util.Set<Bioma> usados = java.util.EnumSet.noneOf(Bioma.class);
        while (!faz.isEmpty()) {
            if (usados.size() == Bioma.values().length) usados.clear();
            Lote mf = null;
            Bioma mb = null;
            double md = Double.MAX_VALUE;
            for (Lote l : faz)
                for (Bioma b : Bioma.values()) {
                    if (usados.contains(b)) continue;
                    double[] p = polo(b);
                    double d = Math.hypot(l.centroX() / w - p[0], l.centroY() / h - p[1]);
                    if (d < md - 1e-9) { md = d; mf = l; mb = b; }
                }
            mf.bioma = mb;
            usados.add(mb);
            faz.remove(mf);
        }
        for (Lote l : lotes) {
            if (l.tipo != Tipo.LIVRE) continue;
            double md = Double.MAX_VALUE;
            for (Bioma b : Bioma.values()) {
                double[] p = polo(b);
                double d = Math.hypot(l.centroX() / w - p[0], l.centroY() / h - p[1]);
                if (d < md) { md = d; l.bioma = b; }
            }
        }
    }

    /** Bioma da fazenda (null se a fazenda não está no mapa ou é o sítio). */
    public Bioma biomaDaFazenda(int fazendaId) {
        Lote l = loteDaFazenda(fazendaId);
        return l == null ? null : l.bioma;
    }

    /**
     * Save de antes do mundo aberto (versão 2, lotes alinhados): o ponto anda junto com o lote
     * em que estava (ou com o mais perto, se estava no campo).
     */
    public double[] daGradeAntiga(double x, double y) {
        Lote melhor = null;
        double md = Double.MAX_VALUE;
        for (Lote l : lotes) {
            double ax = l.x0Antigo(), ay = l.y0Antigo();
            double cx = Math.max(ax, Math.min(ax + LOTE_W, x)), cy = Math.max(ay, Math.min(ay + LOTE_H, y));
            double d = Math.hypot(x - cx, y - cy);
            if (d < md) { md = d; melhor = l; }
        }
        return melhor == null ? new double[]{x, y} : new double[]{x + melhor.dx, y + melhor.dy};
    }

    public List<Lote> lotes() { return lotes; }
    public int colunas() { return cols; }
    public int linhas() { return linhas; }
    public int largura() { return 2 * ANEL + larguraDentro(); }
    public int altura()  { return 2 * ANEL + alturaDentro(); }
    /** Tamanho do mundo de antes (sem o anel de regiões). */
    public int larguraDentro() { return 2 * MARGEM + cols * LOTE_W + (cols - 1) * VAO; }
    public int alturaDentro()  { return 2 * MARGEM + linhas * LOTE_H + (linhas - 1) * VAO; }

    public List<Lote> fazendas() {
        return lotes.stream().filter(l -> l.tipo == Tipo.FAZENDA).toList();
    }

    public Lote cidade() {
        return lotes.stream().filter(l -> l.tipo == Tipo.CIDADE).findFirst().orElse(null);
    }

    public Lote loteDaFazenda(int fazendaId) {
        for (Lote l : lotes) if (l.tipo == Tipo.FAZENDA && l.fazenda.getId() == fazendaId) return l;
        return null;
    }

    public Lote loteEm(double wx, double wy) {
        for (Lote l : lotes) if (l.contem(wx, wy)) return l;
        return null;
    }
}
