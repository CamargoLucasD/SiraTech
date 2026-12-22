package frontend;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

/**
 * Guia (manual) com capítulos, busca e "Onde fica" — o mesmo no jogo e no sistema.
 * Os textos ficam em resources/guia/*.txt, num formato simples:
 *
 *   # Capítulo                 (começa um capítulo)
 *   ## Assunto                 (começa um assunto dentro do capítulo)
 *   Onde fica: ...             (vira a faixa "Onde fica")
 *   - passo                    (lista de passos)
 *   Dica: ...                  (vira uma caixinha de dica)
 *   qualquer outra linha       (texto normal; linha vazia separa parágrafos)
 *
 * Copiado igual entre SIRATECH-SIMULADOR e SIRATECH.
 */
public class Guia extends JPanel {

    /** Cores da tela, para combinar com o programa onde o guia está. */
    public record Cores(Color fundo, Color card, Color texto, Color textoSec, Color acento, Color borda, Color dica) {}

    /** Um livro do guia (ex.: "Sistema" ou "Jogo"), lido de um arquivo de resources/guia. */
    public record Livro(String nome, String arquivo) {}

    static final class Assunto {
        final String capitulo, titulo;
        final List<String> linhas = new ArrayList<>();
        String busca = "";
        Assunto(String capitulo, String titulo) { this.capitulo = capitulo; this.titulo = titulo; }
    }

    static final class Capitulo {
        final String titulo;
        final List<Assunto> assuntos = new ArrayList<>();
        Capitulo(String titulo) { this.titulo = titulo; }
    }

    /** Item da lista da esquerda: um capítulo (cabeçalho) ou um assunto. */
    private record Item(Capitulo cap, Assunto assunto) {
        @Override public String toString() { return assunto != null ? assunto.titulo : cap.titulo; }
    }

    private final Cores cores;
    private final List<Livro> livros;
    private final Map<String, List<Capitulo>> conteudo = new LinkedHashMap<>();
    private String livroAtual;

    final JTextField campoBusca = new JTextField();
    final DefaultListModel<Item> modelo = new DefaultListModel<>();
    final JList<Item> lista = new JList<>(modelo);
    final JEditorPane texto = new JEditorPane();
    private final List<JToggleButton> botoesLivro = new ArrayList<>();
    private boolean montando = false;

    public Guia(Cores cores, List<Livro> livros) {
        super(new BorderLayout(0, 10));
        this.cores = cores;
        this.livros = livros;
        setOpaque(false);
        setBorder(new EmptyBorder(10, 16, 14, 16));
        for (Livro l : livros) conteudo.put(l.nome(), ler(l.arquivo()));
        livroAtual = livros.get(0).nome();

        add(criarTopo(), BorderLayout.NORTH);
        add(criarCorpo(), BorderLayout.CENTER);
        montarLista();
        if (modelo.size() > 1) lista.setSelectedIndex(1); else if (modelo.size() > 0) lista.setSelectedIndex(0);
    }

    // ── Leitura do arquivo ─────────────────────────────────────────────────────

    static List<Capitulo> ler(String arquivo) {
        List<Capitulo> caps = new ArrayList<>();
        InputStream in = Guia.class.getResourceAsStream("/guia/" + arquivo);
        if (in == null) {
            Capitulo c = new Capitulo("Guia");
            Assunto a = new Assunto(c.titulo, "Guia não encontrado");
            a.linhas.add("O arquivo do guia (" + arquivo + ") não veio junto com o programa.");
            c.assuntos.add(a);
            caps.add(c);
            return caps;
        }
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            Capitulo cap = null;
            Assunto as = null;
            String linha;
            while ((linha = r.readLine()) != null) {
                if (linha.startsWith("\uFEFF")) linha = linha.substring(1);
                if (linha.startsWith("## ")) {
                    if (cap == null) { cap = new Capitulo("Geral"); caps.add(cap); }
                    as = new Assunto(cap.titulo, linha.substring(3).trim());
                    cap.assuntos.add(as);
                } else if (linha.startsWith("# ")) {
                    cap = new Capitulo(linha.substring(2).trim());
                    caps.add(cap);
                    as = null;
                } else if (as != null) {
                    as.linhas.add(linha);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        for (Capitulo c : caps)
            for (Assunto a : c.assuntos)
                a.busca = normalizar(c.titulo + " " + a.titulo + " " + String.join(" ", a.linhas));
        return caps;
    }

    /** Minúsculas e sem acento, para a busca achar "vacina" em "Vacinação". */
    static String normalizar(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    // ── Montagem da tela ───────────────────────────────────────────────────────

    private JComponent criarTopo() {
        JPanel topo = new JPanel(new BorderLayout(10, 0));
        topo.setOpaque(false);

        JPanel esq = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        esq.setOpaque(false);
        if (livros.size() > 1) {
            ButtonGroup grupo = new ButtonGroup();
            for (Livro l : livros) {
                JToggleButton b = new JToggleButton(l.nome().toUpperCase()) {
                    @Override protected void paintComponent(Graphics g0) {
                        Graphics2D g = (Graphics2D) g0.create();
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g.setColor(isSelected() ? cores.acento() : cores.card());
                        g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                        g.setColor(cores.borda());
                        g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                        g.setFont(getFont());
                        FontMetrics fm = g.getFontMetrics();
                        g.setColor(isSelected() ? cores.fundo() : cores.texto());
                        g.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2,
                                (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                        g.dispose();
                    }
                };
                b.setFont(new Font("SansSerif", Font.BOLD, 12));
                b.setPreferredSize(new Dimension(Math.max(96, b.getFontMetrics(b.getFont()).stringWidth(b.getText()) + 30), 30));
                b.setFocusPainted(false);
                b.setBorderPainted(false);
                b.setContentAreaFilled(false);
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                b.setSelected(l.nome().equals(livroAtual));
                b.addActionListener(e -> trocarLivro(l.nome()));
                grupo.add(b);
                botoesLivro.add(b);
                esq.add(b);
            }
        }
        topo.add(esq, BorderLayout.WEST);

        JPanel busca = new JPanel(new BorderLayout(6, 0));
        busca.setOpaque(false);
        JLabel lupa = new JLabel("Buscar:");
        lupa.setFont(new Font("SansSerif", Font.BOLD, 12));
        lupa.setForeground(cores.textoSec());
        busca.add(lupa, BorderLayout.WEST);
        campoBusca.setFont(new Font("SansSerif", Font.PLAIN, 13));
        campoBusca.setBackground(cores.card());
        campoBusca.setForeground(cores.texto());
        campoBusca.setCaretColor(cores.acento());
        campoBusca.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(cores.borda(), 1), new EmptyBorder(5, 8, 5, 8)));
        campoBusca.setToolTipText("Digite uma palavra (ex.: vacina, queijo, cavalo) para achar o assunto");
        campoBusca.setPreferredSize(new Dimension(300, 32));
        campoBusca.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { buscar(); }
            public void removeUpdate(DocumentEvent e) { buscar(); }
            public void changedUpdate(DocumentEvent e) { buscar(); }
        });
        campoBusca.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DOWN) { lista.requestFocusInWindow(); selecionarProximo(lista.getSelectedIndex()); }
            }
        });
        busca.add(campoBusca, BorderLayout.CENTER);
        topo.add(busca, BorderLayout.EAST);
        return topo;
    }

    private JComponent criarCorpo() {
        lista.setBackground(cores.card());
        lista.setForeground(cores.texto());
        lista.setFixedCellHeight(-1);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foco) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, false);
                Item it = (Item) v;
                c.setOpaque(true);
                if (it.assunto() == null) {
                    c.setFont(new Font("SansSerif", Font.BOLD, 12));
                    c.setForeground(sel ? cores.fundo() : cores.acento());
                    c.setText(it.cap().titulo.toUpperCase());
                    c.setBorder(new EmptyBorder(i == 0 ? 6 : 12, 10, 4, 8));
                } else {
                    c.setFont(new Font("SansSerif", Font.PLAIN, 13));
                    c.setForeground(sel ? cores.fundo() : cores.texto());
                    c.setBorder(new EmptyBorder(4, 22, 4, 8));
                }
                c.setBackground(sel ? cores.acento() : cores.card());
                return c;
            }
        });
        lista.addListSelectionListener(e -> { if (!e.getValueIsAdjusting() && !montando) mostrarSelecionado(); });
        JScrollPane scLista = new JScrollPane(lista);
        scLista.setBorder(BorderFactory.createLineBorder(cores.borda(), 1));
        scLista.getVerticalScrollBar().setUnitIncrement(16);
        scLista.setPreferredSize(new Dimension(270, 100));

        texto.setEditable(false);
        texto.setContentType("text/html");
        HTMLEditorKit kit = new HTMLEditorKit();
        StyleSheet css = new StyleSheet();
        css.addRule("body { color: " + hex(cores.texto()) + "; margin: 14px 20px; }");
        css.addRule("h1 { font-size: 150%; color: " + hex(cores.acento()) + "; margin: 0 0 4px 0; }");
        css.addRule("h2 { font-size: 125%; color: " + hex(cores.acento()) + "; margin: 18px 0 4px 0; }");
        css.addRule(".cap { font-size: 80%; color: " + hex(cores.textoSec()) + "; margin: 0; }");
        css.addRule(".onde { background-color: " + hex(cores.fundo()) + "; color: " + hex(cores.texto()) + "; padding: 6px 10px; margin: 6px 0 8px 0; border: 1px solid " + hex(cores.borda()) + "; }");
        css.addRule(".dica { color: " + hex(cores.dica()) + "; margin: 8px 0; }");
        css.addRule("p { margin: 4px 0 6px 0; }");
        css.addRule("li { margin: 2px 0; }");
        css.addRule("ul { margin-top: 2px; margin-bottom: 6px; margin-left: 22px; }");
        css.addRule(".marca { background-color: " + hex(cores.dica()) + "; color: " + hex(cores.fundo()) + "; }");
        css.addRule(".nada { color: " + hex(cores.textoSec()) + "; }");
        kit.setStyleSheet(css);
        texto.setEditorKit(kit);
        texto.setBackground(cores.card());
        texto.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        texto.setFont(new Font("SansSerif", Font.PLAIN, 14));
        texto.setForeground(cores.texto());   // a fonte e a cor vêm do componente (assim o Swing mede o texto certo)
        JScrollPane scTexto = new JScrollPane(texto);
        scTexto.setBorder(BorderFactory.createLineBorder(cores.borda(), 1));
        scTexto.getVerticalScrollBar().setUnitIncrement(18);
        scTexto.getViewport().setBackground(cores.card());

        JPanel corpo = new JPanel(new BorderLayout(10, 0));
        corpo.setOpaque(false);
        corpo.add(scLista, BorderLayout.WEST);
        corpo.add(scTexto, BorderLayout.CENTER);
        return corpo;
    }

    // ── Lista, busca e texto ───────────────────────────────────────────────────

    /** Troca entre os livros do guia (ex.: Sistema / Jogo). */
    public void trocarLivro(String nome) {
        if (!conteudo.containsKey(nome)) return;
        livroAtual = nome;
        for (JToggleButton b : botoesLivro) b.setSelected(b.getText().equalsIgnoreCase(nome));
        montarLista();
        if (campoBusca.getText().isBlank()) { if (modelo.size() > 1) lista.setSelectedIndex(1); }
    }

    /** Abre direto num assunto pelo título (usado pelos botões de ajuda das telas). */
    public boolean abrirAssunto(String titulo) {
        String alvo = normalizar(titulo);
        for (var e : conteudo.entrySet())
            for (Capitulo c : e.getValue())
                for (Assunto a : c.assuntos)
                    if (normalizar(a.titulo).equals(alvo)) {
                        campoBusca.setText("");
                        trocarLivro(e.getKey());
                        for (int i = 0; i < modelo.size(); i++)
                            if (modelo.get(i).assunto() == a) { lista.setSelectedIndex(i); lista.ensureIndexIsVisible(i); }
                        return true;
                    }
        return false;
    }

    private void montarLista() {
        montando = true;
        modelo.clear();
        String[] palavras = palavrasDaBusca();
        for (Capitulo c : conteudo.get(livroAtual)) {
            List<Assunto> achados = new ArrayList<>();
            for (Assunto a : c.assuntos) if (combina(a, palavras)) achados.add(a);
            if (achados.isEmpty()) continue;
            modelo.addElement(new Item(c, null));
            for (Assunto a : achados) modelo.addElement(new Item(c, a));
        }
        montando = false;
    }

    private String[] palavrasDaBusca() {
        String b = normalizar(campoBusca.getText().trim());
        return b.isEmpty() ? new String[0] : b.split("\\s+");
    }

    private static boolean combina(Assunto a, String[] palavras) {
        for (String p : palavras) if (!a.busca.contains(p)) return false;
        return true;
    }

    private void buscar() {
        montarLista();
        String[] palavras = palavrasDaBusca();
        if (palavras.length == 0) {
            if (modelo.size() > 1) lista.setSelectedIndex(1);
            return;
        }
        // Mostra todos os assuntos achados de uma vez, com a palavra marcada
        List<Assunto> achados = new ArrayList<>();
        for (int i = 0; i < modelo.size(); i++) if (modelo.get(i).assunto() != null) achados.add(modelo.get(i).assunto());
        lista.clearSelection();
        if (achados.isEmpty()) {
            // procura nos outros livros para avisar onde tem
            List<String> outros = new ArrayList<>();
            for (var e : conteudo.entrySet()) {
                if (e.getKey().equals(livroAtual)) continue;
                int n = 0;
                for (Capitulo c : e.getValue()) for (Assunto a : c.assuntos) if (combina(a, palavras)) n++;
                if (n > 0) outros.add(e.getKey() + " (" + n + ")");
            }
            String extra = outros.isEmpty() ? "" : "<p>Mas tem no guia: <b>" + esc(String.join(", ", outros)) + "</b> — clique no botão lá em cima.</p>";
            mostrarHtml("<p class='nada'>Nada encontrado para \"" + esc(campoBusca.getText().trim()) + "\".</p>"
                    + "<p class='nada'>Tente outra palavra, mais curta (ex.: <i>vacin</i>, <i>queij</i>).</p>" + extra);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<p class='cap'>").append(achados.size()).append(achados.size() == 1 ? " assunto encontrado" : " assuntos encontrados").append("</p>");
        for (Assunto a : achados) sb.append(assuntoHtml(a, true, palavras));
        mostrarHtml(sb.toString());
    }

    private void selecionarProximo(int de) {
        for (int i = Math.max(0, de + 1); i < modelo.size(); i++)
            if (modelo.get(i).assunto() != null) { lista.setSelectedIndex(i); lista.ensureIndexIsVisible(i); return; }
    }

    private void mostrarSelecionado() {
        Item it = lista.getSelectedValue();
        if (it == null) return;
        String[] palavras = palavrasDaBusca();
        if (it.assunto() != null) {
            mostrarHtml(assuntoHtml(it.assunto(), false, palavras));
        } else {
            StringBuilder sb = new StringBuilder("<h1>" + esc(it.cap().titulo) + "</h1>");
            for (Assunto a : it.cap().assuntos) if (combina(a, palavras)) sb.append(assuntoHtml(a, true, palavras));
            mostrarHtml(sb.toString());
        }
    }

    private void mostrarHtml(String corpo) {
        texto.setText("<html><body>" + corpo + "</body></html>");
        texto.setCaretPosition(0);
    }

    /** Texto do assunto que está na tela agora (sem as marcas de HTML). Usado nos testes. */
    String textoVisivel() {
        try { return texto.getDocument().getText(0, texto.getDocument().getLength()); }
        catch (Exception e) { return ""; }
    }

    private String assuntoHtml(Assunto a, boolean comoSecao, String[] palavras) {
        StringBuilder sb = new StringBuilder();
        if (comoSecao) sb.append("<h2>").append(marcar(a.titulo, palavras)).append("</h2>");
        else sb.append("<p class='cap'>").append(esc(a.capitulo)).append("</p><h1>").append(marcar(a.titulo, palavras)).append("</h1>");
        boolean emLista = false;
        StringBuilder par = new StringBuilder();
        for (String bruta : a.linhas) {
            String l = bruta.strip();
            boolean item = l.startsWith("- ");
            if (!item && emLista) { sb.append("</ul>"); emLista = false; }
            if (l.isEmpty() || item || l.regionMatches(true, 0, "Onde fica:", 0, 10) || l.regionMatches(true, 0, "Dica:", 0, 5)) {
                if (par.length() > 0) { sb.append("<p>").append(par).append("</p>"); par.setLength(0); }
            }
            if (l.isEmpty()) continue;
            if (item) {
                if (!emLista) { sb.append("<ul>"); emLista = true; }
                sb.append("<li>").append(negrito(marcar(l.substring(2), palavras))).append("</li>");
            } else if (l.regionMatches(true, 0, "Onde fica:", 0, 10)) {
                sb.append("<div class='onde'><b>Onde fica:</b> ").append(negrito(marcar(l.substring(10).strip(), palavras))).append("</div>");
            } else if (l.regionMatches(true, 0, "Dica:", 0, 5)) {
                sb.append("<p class='dica'><b>Dica:</b> ").append(negrito(marcar(l.substring(5).strip(), palavras))).append("</p>");
            } else {
                if (par.length() > 0) par.append(' ');
                par.append(negrito(marcar(l, palavras)));
            }
        }
        if (par.length() > 0) sb.append("<p>").append(par).append("</p>");
        if (emLista) sb.append("</ul>");
        return sb.toString();
    }

    /** **texto** vira negrito. */
    private static String negrito(String s) { return s.replaceAll("\\*\\*(.+?)\\*\\*", "<b>$1</b>"); }

    /** Escapa o texto e marca as palavras buscadas (sem ligar para acento). */
    private static String marcar(String s, String[] palavras) {
        if (palavras.length == 0) return esc(s);
        String norm = normalizar(s);
        if (norm.length() != s.length()) return esc(s);   // letra que muda de tamanho: não marca
        boolean[] m = new boolean[s.length()];
        for (String p : palavras) {
            int i = 0;
            while ((i = norm.indexOf(p, i)) >= 0) { for (int k = i; k < i + p.length(); k++) m[k] = true; i += p.length(); }
        }
        StringBuilder sb = new StringBuilder();
        boolean dentro = false;
        for (int i = 0; i < s.length(); i++) {
            if (m[i] && !dentro) { sb.append("<span class='marca'>"); dentro = true; }
            if (!m[i] && dentro) { sb.append("</span>"); dentro = false; }
            sb.append(esc(String.valueOf(s.charAt(i))));
        }
        if (dentro) sb.append("</span>");
        return sb.toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }

    /** Quantos assuntos tem um livro (usado nos testes). */
    int totalAssuntos(String livro) {
        int n = 0;
        for (Capitulo c : conteudo.getOrDefault(livro, List.of())) n += c.assuntos.size();
        return n;
    }

    /** Põe o cursor na busca (ao abrir o guia, já dá para digitar). */
    public void focarBusca() { SwingUtilities.invokeLater(campoBusca::requestFocusInWindow); }
}
