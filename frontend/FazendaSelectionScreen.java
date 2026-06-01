package frontend;

import backend.*;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import javax.swing.*;

public class FazendaSelectionScreen extends JPanel {

    private final MainFrame mainFrame;
    private final Backend   backend;

    private static FlatSVGIcon ico(String name, int size) {
        try {
            return new FlatSVGIcon("icons/" + name + ".svg", size, size);
        } catch (Exception e) {
            return null;
        }
    }

    public FazendaSelectionScreen(MainFrame frame, Backend backend) {
        this.mainFrame = frame;
        this.backend   = backend;
        setBackground(Tema.BG);
        setLayout(new GridBagLayout());
        construir();
    }

    public void atualizar() {
        removeAll();
        construir();
        revalidate();
        repaint();
    }

    private void construir() {
        JPanel box = new JPanel();
        box.setBackground(Tema.BG);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setMaximumSize(new Dimension(700, Integer.MAX_VALUE));

        // ── Cabeçalho ─────────────────────────────────────────────────────────
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel icoFaz = new JLabel(ico("map-pin", 32));
        icoFaz.setAlignmentX(Component.CENTER_ALIGNMENT);
        header.add(icoFaz);
        header.add(Box.createVerticalStrut(10));

        JLabel titulo = Tema.criarLabel("SELECIONE A FAZENDA", new Font("Segoe UI", Font.BOLD, 20), Tema.GREENL);
        titulo.setAlignmentX(Component.CENTER_ALIGNMENT);
        header.add(titulo);

        String nomeUser = backend.authService.getUsuarioAtual() != null
                ? backend.authService.getUsuarioAtual().getNomeCompleto() : "";
        JLabel sub = Tema.criarLabel("Bem-vindo, " + nomeUser + ". Escolha a fazenda para acessar.", Tema.F_BODY, Tema.TEXT3);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        header.add(Box.createVerticalStrut(6));
        header.add(sub);

        box.add(header);
        box.add(Box.createVerticalStrut(24));

        // ── Separador ─────────────────────────────────────────────────────────
        box.add(Tema.criarSeparador());
        box.add(Box.createVerticalStrut(20));

        // ── Cards das fazendas ────────────────────────────────────────────────
        List<Fazenda> fazendas = backend.fazendaService.listarTodas();

        if (fazendas.isEmpty()) {
            JLabel vazio = Tema.criarLabel("Nenhuma fazenda cadastrada. Acesse FAZENDAS para criar uma.",
                    Tema.F_BODY, Tema.AMBER);
            vazio.setAlignmentX(Component.CENTER_ALIGNMENT);
            box.add(vazio);
        } else {
            // Grid responsivo: até 3 colunas
            int cols = Math.min(fazendas.size(), 3);
            JPanel grid = new JPanel(new GridLayout(0, cols, 14, 14));
            grid.setOpaque(false);
            grid.setAlignmentX(Component.CENTER_ALIGNMENT);

            for (Fazenda f : fazendas) {
                grid.add(criarCardFazenda(f));
            }
            box.add(grid);
        }

        box.add(Box.createVerticalStrut(28));

        // ── Botão logout ──────────────────────────────────────────────────────
        JButton btnSair = Tema.criarBotaoSecundario("SAIR / TROCAR USUÁRIO");
        btnSair.setIcon(ico("log-out", 14));
        btnSair.setIconTextGap(6);
        btnSair.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnSair.addActionListener(e -> {
            LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Logout na seleção de fazenda");
            backend.authService.logout();
            mainFrame.irParaLogin();
        });
        box.add(btnSair);

        add(box);
    }

    private JPanel criarCardFazenda(Fazenda f) {
        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Tema.CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.setColor(Tema.BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            }
        };
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        card.setPreferredSize(new Dimension(200, 170));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        // Barra verde no topo
        JPanel barra = new JPanel();
        barra.setBackground(Tema.GREEN);
        barra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 3));
        barra.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Ícone + nome
        JLabel icoL = new JLabel(ico("database", 18));
        icoL.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel nome = Tema.criarLabel(f.getNome(), new Font("Segoe UI", Font.BOLD, 14), Tema.GREENL);
        nome.setAlignmentX(Component.CENTER_ALIGNMENT);
        nome.setHorizontalAlignment(SwingConstants.CENTER);

        // Localização
        String locStr = (f.getMunicipio() != null ? f.getMunicipio() : "") +
                        (f.getEstado() != null ? "/" + f.getEstado() : "");
        JLabel loc = Tema.criarLabel(locStr, Tema.F_SMALL, Tema.TEXT3);
        loc.setAlignmentX(Component.CENTER_ALIGNMENT);
        loc.setHorizontalAlignment(SwingConstants.CENTER);

        // Total de animais
        int totalAnimais = backend.animalService.totalAnimaisPorFazenda(f.getId());
        JLabel animaisLbl = Tema.criarLabel(totalAnimais + " animais", Tema.F_SMALL, Tema.CYAN);
        animaisLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        animaisLbl.setHorizontalAlignment(SwingConstants.CENTER);

        card.add(barra);
        card.add(Box.createVerticalStrut(12));
        card.add(icoL);
        card.add(Box.createVerticalStrut(8));
        card.add(nome);
        card.add(Box.createVerticalStrut(4));
        card.add(loc);
        card.add(Box.createVerticalStrut(4));
        card.add(animaisLbl);

        // Hover
        card.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                barra.setBackground(Tema.GREENL);
                nome.setForeground(Tema.CYAN);
                card.repaint();
            }
            public void mouseExited(MouseEvent e) {
                barra.setBackground(Tema.GREEN);
                nome.setForeground(Tema.GREENL);
                card.repaint();
            }
            public void mouseClicked(MouseEvent e) {
                entrarFazenda(f);
            }
        });

        return card;
    }

    private void entrarFazenda(Fazenda f) {
        backend.authService.setFazendaAtiva(f);
        LogAtividades.registrar(backend.authService.getUsuarioLogado(), "Selecionou fazenda: " + f.getNome());
        mainFrame.onFazendaTrocada();
    }
}
