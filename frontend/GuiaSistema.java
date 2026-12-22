package frontend;

import java.awt.*;
import java.awt.event.KeyEvent;
import javax.swing.*;

/**
 * Janela do guia no sistema (botão GUIA no topo ou tecla F1 em qualquer tela).
 * Abre no livro "Sistema SiraTech"; o livro "Jogo" explica o simulador.
 */
public final class GuiaSistema {

    private static JDialog janela;
    private static Guia guia;

    private GuiaSistema() {}

    /** Guia com as cores do sistema. */
    static Guia novoGuia() {
        return new Guia(new Guia.Cores(Tema.BG, Tema.CARD, Tema.TEXT, Tema.TEXT2, Tema.GREENL, Tema.BORDER, Tema.AMBER),
                java.util.List.of(new Guia.Livro("Sistema SiraTech", "sistema.txt"), new Guia.Livro("Jogo", "jogo.txt")));
    }

    /** Abre (ou traz para a frente) a janela do guia. */
    public static void abrir(Component perto) {
        if (janela == null) {
            Window dono = perto == null ? null : SwingUtilities.getWindowAncestor(perto);
            janela = new JDialog(dono, "Guia do SiraTech — como fazer cada coisa", Dialog.ModalityType.MODELESS);
            guia = novoGuia();
            JPanel fundo = new JPanel(new BorderLayout());
            fundo.setBackground(Tema.BG);
            fundo.add(guia, BorderLayout.CENTER);
            janela.setContentPane(fundo);
            janela.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
            janela.getRootPane().registerKeyboardAction(e -> janela.setVisible(false),
                    KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
            Dimension tela = Toolkit.getDefaultToolkit().getScreenSize();
            janela.setSize(Math.min(1100, tela.width - 80), Math.min(760, tela.height - 100));
            janela.setLocationRelativeTo(dono);
        }
        janela.setVisible(true);
        janela.toFront();
        guia.focarBusca();
    }

    /** Liga a tecla F1 numa janela para abrir o guia. */
    public static void ligarF1(JRootPane raiz) {
        raiz.registerKeyboardAction(e -> abrir(raiz), KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** Para os testes. */
    static JDialog janela() { return janela; }
    static Guia guia() { return guia; }
}
