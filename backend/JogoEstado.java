package backend;

import java.io.StringReader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * JogoEstado — o progresso do jogo como o sistema enxerga (só leitura).
 * Lê o texto que o simulador grava em jogo_save (mesmo formato de backend.Jogo do simulador).
 */
public class JogoEstado {

    public static final int CANTEIROS = 8;
    public static final double TANQUE_MAX = 30, COCHO_SEGUNDOS = 180;

    /** Mesmos dados do catálogo do simulador. */
    public enum Cultura {
        CAPIM("Capim", 45, 5, 1, null), MILHO("Milho", 90, 12, 1, null), SOJA("Soja", 150, 24, 2, null),
        MELANCIA("Melancia", 170, 42, 2, "VERAO"), ABOBORA("Abóbora", 160, 38, 2, "OUTONO"),
        MORANGO("Morango", 140, 17, 3, "INVERNO"), GIRASSOL("Girassol", 120, 22, 2, "PRIMAVERA");
        public final String nome; public final int segundos, precoVenda, nivelMinimo;
        /** Estação da planta (null = o ano todo): fora dela só nasce na estufa do sítio do jogo. */
        public final String estacao;
        Cultura(String n, int s, int p, int nv, String e) { nome = n; segundos = s; precoVenda = p; nivelMinimo = nv; estacao = e; }
        /** Dá para plantar nas fazendas agora? (a estação do jogo é a do mês de verdade) */
        public boolean daEstacao() { return estacao == null || estacao.equals(estacaoAgora()); }
        public String nomeEstacao() {
            return estacao == null ? "o ano todo" : switch (estacao) { case "OUTONO" -> "outono"; case "INVERNO" -> "inverno"; case "PRIMAVERA" -> "primavera"; default -> "verão"; };
        }
    }

    /** Mesma regra do simulador: dez-fev verão, mar-mai outono, jun-ago inverno, set-nov primavera. */
    public static String estacaoAgora() {
        int m = java.time.LocalDate.now().getMonthValue();
        return m == 12 || m <= 2 ? "VERAO" : m <= 5 ? "OUTONO" : m <= 8 ? "INVERNO" : "PRIMAVERA";
    }

    public static final class Canteiro {
        public Cultura cultura; public double progresso; public boolean regado;
        public boolean pronto() { return cultura != null && progresso >= 1; }
    }

    public static final class Horta {
        public final Canteiro[] canteiros = new Canteiro[CANTEIROS];
        public double tanque, cocho;
        Horta() { for (int i = 0; i < CANTEIROS; i++) canteiros[i] = new Canteiro(); }
        public int prontos() { int n = 0; for (Canteiro c : canteiros) if (c.pronto()) n++; return n; }
        public int vazios() { int n = 0; for (Canteiro c : canteiros) if (c.cultura == null) n++; return n; }
        public int semAgua() { int n = 0; for (Canteiro c : canteiros) if (c.cultura != null && !c.regado && !c.pronto()) n++; return n; }
    }

    public static final class Missao {
        public String tipo; public int alvo, feito, moedas, xp; public boolean resgatada;
        public boolean completa() { return feito >= alvo; }
        public String texto() {
            String t = switch (tipo) {
                case "PLANTAR" -> "Plante %d canteiros";
                case "COLHER" -> "Colha %d itens da horta";
                case "LEITE" -> "Colete %d litros de leite";
                case "VENDER" -> "Ganhe %d moedas no Mercado";
                case "RESGATAR" -> "Resgate %d vaca fugida";
                case "ALIMENTAR" -> "Encha o cocho %d vez";
                default -> tipo + " %d";
            };
            t = String.format(t, alvo);
            return alvo > 1 ? t.replace("vaca fugida", "vacas fugidas").replace(" vez", " vezes") : t;
        }
    }

    public boolean existe;
    public long moedas = 300;
    public int xp;
    /** Onde o fazendeiro (personagem do jogo) está no mundo; NaN = ainda não andou. */
    public double jogadorX = Double.NaN, jogadorY = Double.NaN;
    public String jogadorLugar = "";
    /** Etapa 15: clima forte, Defesa Civil, proteções e seguro rural (linhas que o simulador grava). */
    public final List<String> clima = new ArrayList<>();
    public LocalDateTime atualizadoEm;
    public final Map<String, Integer> celeiro = new TreeMap<>();
    public final Map<Integer, Horta> hortas = new HashMap<>();
    public final List<Missao> missoes = new ArrayList<>();

    public static int xpDoNivel(int n) { return 50 * (n - 1) * n; }
    public int nivel() { int n = 1; while (xp >= xpDoNivel(n + 1)) n++; return n; }
    public double progressoNivel() {
        int n = nivel();
        return (xp - xpDoNivel(n)) / (double) (xpDoNivel(n + 1) - xpDoNivel(n));
    }
    public Horta horta(int fazendaId) { return hortas.computeIfAbsent(fazendaId, k -> new Horta()); }
    public int qtd(String item) { return celeiro.getOrDefault(item, 0); }

    /** O simulador grava pelo menos a cada 30 s enquanto está aberto. */
    public boolean aoVivo() {
        return atualizadoEm != null && atualizadoEm.isAfter(LocalDateTime.now().minusSeconds(75));
    }

    /** Coisas juntadas no jogo (madeira, pedra, peixes, frutas): nome e preço base — igual ao Jogo.Extra do simulador. */
    private static final Map<String, Object[]> EXTRAS = new LinkedHashMap<>();
    static {
        Object[][] t = {
            {"MADEIRA", "Madeira", 6}, {"PEDRA", "Pedra", 5}, {"LAMBARI", "Lambari", 8}, {"TILAPIA", "Tilápia", 14},
            {"TRAIRA", "Traíra", 20}, {"PIAU", "Piau", 16}, {"BAGRE", "Bagre", 18}, {"PACU", "Pacu", 26},
            {"TUCUNARE", "Tucunaré", 34}, {"DOURADO", "Dourado", 60}, {"AMORA", "Amora", 6}, {"PITANGA", "Pitanga", 7},
            {"GOIABA", "Goiaba", 8}, {"COGUMELO", "Cogumelo", 10}, {"MEXERICA", "Mexerica", 8}, {"PINHAO", "Pinhão", 9},
            {"JABUTICABA", "Jabuticaba", 9}, {"FLOR", "Flor do campo", 5},
            {"OVO", "Ovo", 9}, {"MEL", "Mel silvestre", 45},
            {"OMELETE", "Omelete", 40}, {"BOLO_MILHO", "Bolo de milho", 70}, {"PAMONHA", "Pamonha", 55},
            {"SALADA_FRUTAS", "Salada de frutas", 45}, {"PEIXE_ASSADO", "Peixe assado", 75}, {"DOCE_LEITE", "Doce de leite", 120},
            {"TRUFA", "Trufa", 80}, {"LA", "Lã", 28}, {"FRITADA_TRUFA", "Fritada com trufa", 210},
            {"QUEIJO", "Queijo minas", 90}, {"NOVELO", "Novelo de lã", 70}, {"CACHECOL", "Cachecol de lã", 260},
            {"SUCO", "Suco de fruta", 35}, {"GELEIA", "Geleia caseira", 110},
            // etapa 7: pesqueiro, mina, joias e irrigador
            {"PINTADO", "Pintado", 48}, {"PIRAIBA", "Piraíba", 130},
            {"COBRE", "Minério de cobre", 15}, {"PRATA", "Minério de prata", 30}, {"OURO", "Pepita de ouro", 70},
            {"AMETISTA", "Ametista", 90}, {"ESMERALDA", "Esmeralda", 160}, {"RUBI", "Rubi", 240}, {"DIAMANTE", "Diamante", 500},
            {"ANEL", "Anel de ametista", 340}, {"COLAR", "Colar de esmeralda", 560}, {"BROCHE", "Broche de rubi", 760},
            {"ANEL_DIAMANTE", "Anel de diamante", 1600}, {"IRRIGADOR", "Irrigador", 120},
            // etapa 8: frutas do pomar, artefatos antigos e os pratos das receitas novas
            {"LARANJA", "Laranja", 14}, {"MANGA", "Manga", 18}, {"CAJU", "Caju", 16}, {"ABACATE", "Abacate", 22},
            {"PONTA_FLECHA", "Ponta de flecha", 90}, {"CACO_VASO", "Caco de vaso de barro", 70}, {"ESPORA", "Espora antiga", 80},
            {"MOEDA_ANTIGA", "Moeda do Império", 150}, {"FOSSIL", "Fóssil de concha", 220}, {"ESTATUETA", "Estatueta de pedra-sabão", 420},
            {"PAO_QUEIJO", "Pão de queijo", 150}, {"MOQUECA", "Moqueca de peixe", 190}, {"DOCE_ABOBORA", "Doce de abóbora", 130},
            {"VITAMINA", "Vitamina de abacate", 120}, {"BOLO_LARANJA", "Bolo de laranja", 170}, {"SORVETE_MANGA", "Sorvete de manga", 150},
            // etapa 9: o que só tem nas regiões novas (mata, cerrado e lago grande)
            {"ARACA", "Araçá", 12}, {"PEQUI", "Pequi", 18}, {"FLOR_CERRADO", "Canela-de-ema", 30}, {"MADEIRA_NOBRE", "Madeira nobre", 40},
            {"TAMBAQUI", "Tambaqui", 38}, {"CORVINA", "Corvina", 24}, {"PIRARUCU", "Pirarucu", 180}};
        for (Object[] r : t) EXTRAS.put((String) r[0], new Object[]{r[1], r[2]});
    }

    /** Enfeites do sítio (etapa 5) — igual ao Jogo.Deco do simulador. */
    private static final Map<String, String> DECOS = Map.of("FLORES", "canteiro de flores", "CAMINHO", "pedras do caminho",
        "BANCO", "banco de madeira", "LAMPIAO", "lampião", "ESPANTALHO", "espantalho", "POCO", "poço de pedra", "CATAVENTO", "cata-vento",
        "VASO", "vaso de barro com flores", "BALANCO", "balanço de corda");

    /** Mudas do pomar (etapa 8) — igual ao Jogo.Arvore do simulador. */
    private static final Map<String, String> MUDAS = Map.of("LARANJEIRA", "laranjeira", "MANGUEIRA", "mangueira",
        "CAJUEIRO", "cajueiro", "ABACATEIRO", "abacateiro", "JABUTICABEIRA", "jabuticabeira");

    /** Este item tem preço no Mercado? */
    public static boolean vende(String item) {
        if ("LEITE".equals(item) || EXTRAS.containsKey(item)) return true;
        try { Cultura.valueOf(item); return true; } catch (Exception e) { return false; }
    }

    /** Mesmo preço do dia que o Mercado do jogo usa. */
    public static int precoHoje(String item) {
        int base = "LEITE".equals(item) ? 4 : EXTRAS.containsKey(item) ? (Integer) EXTRAS.get(item)[1] : Cultura.valueOf(item).precoVenda;
        long semente = LocalDate.now().toEpochDay() * 31 + item.hashCode();
        double variacao = 0.8 + new Random(semente).nextDouble() * 0.4;
        return Math.max(1, (int) Math.round(base * variacao));
    }

    public static String nomeItem(String item) {
        if ("LEITE".equals(item)) return "Leite (L)";
        if ("RACAO".equals(item)) return "Ração";
        if (item.startsWith("semente:")) return "Semente de " + nomeItem(item.substring(8)).toLowerCase();
        if (item.startsWith("deco:")) return "Enfeite: " + DECOS.getOrDefault(item.substring(5), item.substring(5).toLowerCase());
        if (item.startsWith("muda:")) return "Muda de " + MUDAS.getOrDefault(item.substring(5), item.substring(5).toLowerCase());
        if (EXTRAS.containsKey(item)) return (String) EXTRAS.get(item)[0];
        try { return Cultura.valueOf(item).nome; } catch (Exception e) { return item; }
    }

    /** Lê o texto gravado pelo simulador. */
    public static JogoEstado de(JogoSave save) {
        JogoEstado e = new JogoEstado();
        if (save == null || save.getDados() == null) return e;
        e.existe = true;
        e.atualizadoEm = save.getAtualizadoEm();
        Properties p = new Properties();
        try { p.load(new StringReader(save.getDados())); } catch (Exception ex) { return e; }
        e.moedas = Long.parseLong(p.getProperty("moedas", "300"));
        e.xp = Integer.parseInt(p.getProperty("xp", "0"));
        for (String l : p.getProperty("climaPainel", "").split("\\|")) if (!l.isBlank()) e.clima.add(l.trim());   // etapa 15
        try {
            e.jogadorX = Double.parseDouble(p.getProperty("jogador.x", "NaN"));
            e.jogadorY = Double.parseDouble(p.getProperty("jogador.y", "NaN"));
            e.jogadorLugar = p.getProperty("jogador.lugar", "");
            // etapa 9: save de antes do anel de regiões (versão 1): o mundo foi empurrado ANEL para dentro
            if ("1".equals(p.getProperty("versao", "1")) && !Double.isNaN(e.jogadorX)) { e.jogadorX += Mundo.ANEL; e.jogadorY += Mundo.ANEL; }
            // mundo aberto: save de antes (versão 1 ou 2, lotes alinhados) — anda junto com o lote em que estava
            if (!"3".equals(p.getProperty("versao", "1")) && !Double.isNaN(e.jogadorX) && Mundo.atual().lotes().size() > 1) {
                double[] q = Mundo.atual().daGradeAntiga(e.jogadorX, e.jogadorY);
                e.jogadorX = q[0]; e.jogadorY = q[1];
            }
        } catch (Exception ex) { e.jogadorX = e.jogadorY = Double.NaN; }
        for (String k : p.stringPropertyNames()) {
            try {
                String v = p.getProperty(k);
                if (k.startsWith("inv.")) e.celeiro.put(k.substring(4), Integer.parseInt(v));
                else if (k.startsWith("faz.")) {
                    String[] partes = k.split("\\.");
                    Horta h = e.horta(Integer.parseInt(partes[1]));
                    if (partes[2].equals("tanque")) h.tanque = Double.parseDouble(v);
                    else if (partes[2].equals("cocho")) h.cocho = Double.parseDouble(v);
                    else if (partes[2].startsWith("c")) {
                        String[] c = v.split(";");
                        Canteiro can = h.canteiros[Integer.parseInt(partes[2].substring(1))];
                        can.cultura = Cultura.valueOf(c[0]);
                        can.progresso = Double.parseDouble(c[1]);
                        can.regado = Boolean.parseBoolean(c[2]);
                    }
                }
            } catch (Exception ignorado) {}
        }
        String dia = p.getProperty("missoes.dia");
        if (dia != null && LocalDate.parse(dia).equals(LocalDate.now())) {
            for (int i = 0; i < 3; i++) {
                String v = p.getProperty("missao." + i);
                if (v == null) continue;
                try {
                    String[] c = v.split(";");
                    Missao m = new Missao();
                    m.tipo = c[0]; m.alvo = Integer.parseInt(c[1]); m.feito = Integer.parseInt(c[2]);
                    m.moedas = Integer.parseInt(c[3]); m.xp = Integer.parseInt(c[4]); m.resgatada = Boolean.parseBoolean(c[5]);
                    e.missoes.add(m);
                } catch (Exception ignorado) {}
            }
        }
        return e;
    }
}
