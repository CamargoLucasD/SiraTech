package frontend;

import javax.swing.*;
import com.formdev.flatlaf.FlatDarkLaf;

/**
 * frontend — ponto de entrada do SIRATECH.
 * MainFrame::new chama o construtor sem parâmetros, que busca Backend.getInstance() internamente.
 */
public class frontend {

    public static void main(String[] args) {
        // Silencia todo output do terminal (logs, prints de debug, etc.)
        //System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
        //System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));

        // FlatLaf Dark — compatível com tema escuro do SIRATECH
        FlatDarkLaf.setup();

        // Cor global para todos os ícones SVG do sistema
        UIManager.put("Objects.Grey", Tema.TEXT3);

        // Tweaks globais para o tema escuro (chaves corretas para FlatLaf)
        UIManager.put("OptionPane.background",              Tema.BG);
        UIManager.put("Panel.background",                   Tema.BG);
        UIManager.put("OptionPane.messageForeground",       Tema.TEXT);

        // Botões — FlatLaf usa essas chaves específicas
        UIManager.put("Button.background",                  Tema.CARD);
        UIManager.put("Button.foreground",                  Tema.TEXT);
        UIManager.put("Button.hoverBackground",             Tema.BG3);
        UIManager.put("Button.pressedBackground",           Tema.BG2);
        UIManager.put("Button.default.background",          Tema.GREEN);
        UIManager.put("Button.default.foreground",          Tema.TEXT);
        UIManager.put("Button.default.hoverBackground",     Tema.GREEN2);
        UIManager.put("Button.arc",                         6);
        UIManager.put("Button.borderWidth",                 1);

        UIManager.put("TextField.background",               Tema.BG3);
        UIManager.put("TextField.foreground",               Tema.TEXT);
        UIManager.put("TextField.caretForeground",          Tema.GREENL);

        UIManager.put("ComboBox.background",                Tema.BG3);
        UIManager.put("ComboBox.foreground",                Tema.TEXT);

        UIManager.put("Label.foreground",                   Tema.TEXT);

        UIManager.put("ScrollPane.background",              Tema.BG3);

        UIManager.put("Table.background",                   Tema.BG3);
        UIManager.put("Table.foreground",                   Tema.TEXT2);
        UIManager.put("Table.selectionBackground",          new java.awt.Color(34, 80, 36));
        UIManager.put("Table.selectionForeground",          Tema.TEXT);

        UIManager.put("TableHeader.background",             Tema.CARD);
        UIManager.put("TableHeader.foreground",             Tema.TEXT3);

        // Cores globais do FlatLaf
        UIManager.put("Component.focusColor",               Tema.GREEN);
        UIManager.put("Component.borderColor",              Tema.BORDER);
        UIManager.put("Component.disabledBorderColor",      Tema.BORDER);

        // Visual de jogo: cantos arredondados, barras de rolagem finas e abas com traço verde
        UIManager.put("Component.arc",                      12);
        UIManager.put("TextComponent.arc",                  12);
        UIManager.put("Button.arc",                         12);
        UIManager.put("Component.borderColor",              new java.awt.Color(46, 84, 50));
        UIManager.put("Component.focusedBorderColor",       Tema.GREEN3);
        UIManager.put("Component.focusWidth",               1);
        UIManager.put("ComboBox.buttonBackground",          Tema.BG3);
        UIManager.put("ComboBox.buttonArrowColor",          Tema.GREENL);
        UIManager.put("ComboBox.popupBackground",           Tema.BG2);
        UIManager.put("ComboBox.selectionBackground",       new java.awt.Color(36, 92, 40));
        UIManager.put("ScrollBar.width",                    10);
        UIManager.put("ScrollBar.thumbArc",                 999);
        UIManager.put("ScrollBar.thumbInsets",              new java.awt.Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.thumb",                    new java.awt.Color(52, 96, 56));
        UIManager.put("ScrollBar.hoverThumbColor",          new java.awt.Color(72, 140, 76));
        UIManager.put("ScrollBar.track",                    Tema.BG2);
        UIManager.put("ScrollBar.showButtons",              false);
        UIManager.put("TabbedPane.underlineColor",          Tema.GREEN3);
        UIManager.put("TabbedPane.inactiveUnderlineColor",  Tema.GREEN);
        UIManager.put("TabbedPane.tabSeparatorsFullHeight", false);
        UIManager.put("TabbedPane.hoverColor",              new java.awt.Color(24, 44, 26));
        UIManager.put("TabbedPane.selectedBackground",      new java.awt.Color(20, 38, 22));
        UIManager.put("TabbedPane.tabHeight",               36);
        UIManager.put("TabbedPane.underlineHeight",         3);
        UIManager.put("ToolTip.background",                 Tema.BG2);
        UIManager.put("ToolTip.foreground",                 Tema.TEXT);
        UIManager.put("PopupMenu.background",               Tema.BG2);

        // Já começa a conectar no banco enquanto a janela abre
        Fundo.executar(backend.HibernateUtil::getSessionFactory);
        SwingUtilities.invokeLater(MainFrame::new);
    }
}
