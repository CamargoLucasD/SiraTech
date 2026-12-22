package frontend;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Registro de atividades (quem fez o quê). Fica guardado num arquivo deste computador
 * (pasta do usuário\.siratech\log-atividades.txt), então continua lá ao fechar e abrir o sistema.
 * A lista mostra as 500 mais recentes; o arquivo guarda até 5000 linhas.
 */
public class LogAtividades {
    private static final int NA_TELA = 500, NO_ARQUIVO = 5000;
    private static final List<String> log = new ArrayList<>();
    private static final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
    private static boolean carregado = false;
    private static int linhasNoArquivo = 0;

    /** Onde o log fica guardado (os testes usam outro arquivo com -Dsiratech.log=...). */
    static Path arquivo() {
        String p = System.getProperty("siratech.log");
        return p != null ? Paths.get(p) : Paths.get(System.getProperty("user.home"), ".siratech", "log-atividades.txt");
    }

    public static synchronized void registrar(String usuario, String acao) {
        carregar();
        String linha = sdf.format(new Date()) + " | " + (usuario != null ? usuario : "?") + " | "
                + (acao == null ? "" : acao.replace('\n', ' ').replace('\r', ' '));
        log.add(0, linha);
        if (log.size() > NA_TELA) log.remove(log.size() - 1);
        try {
            Path f = arquivo();
            Files.createDirectories(f.getParent());
            Files.writeString(f, linha + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            if (++linhasNoArquivo > NO_ARQUIVO) encurtar();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** As mais recentes primeiro. */
    public static synchronized List<String> getLogs() {
        carregar();
        return Collections.unmodifiableList(new ArrayList<>(log));
    }

    /** Apaga tudo: a lista e o arquivo. */
    public static synchronized void limpar() {
        carregar();
        log.clear();
        linhasNoArquivo = 0;
        try { Files.deleteIfExists(arquivo()); } catch (IOException e) { e.printStackTrace(); }
    }

    private static void carregar() {
        if (carregado) return;
        carregado = true;
        try {
            Path f = arquivo();
            if (!Files.exists(f)) return;
            List<String> linhas = Files.readAllLines(f, StandardCharsets.UTF_8);
            linhas.removeIf(String::isBlank);
            linhasNoArquivo = linhas.size();
            for (int i = linhas.size() - 1; i >= 0 && log.size() < NA_TELA; i--) log.add(linhas.get(i));
            if (linhasNoArquivo > NO_ARQUIVO) encurtar();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** Arquivo grande demais: fica só com as linhas mais novas. */
    private static void encurtar() throws IOException {
        Path f = arquivo();
        List<String> linhas = Files.readAllLines(f, StandardCharsets.UTF_8);
        linhas.removeIf(String::isBlank);
        List<String> fica = linhas.subList(Math.max(0, linhas.size() - NO_ARQUIVO / 2), linhas.size());
        Files.write(f, fica, StandardCharsets.UTF_8);
        linhasNoArquivo = fica.size();
    }
}
