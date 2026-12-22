package backend;

import org.hibernate.Session;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;

/**
 * Backup de verdade do banco (que fica na internet, no Supabase).
 * Só LÊ o banco: copia cada tabela para uma planilha (CSV, abre no Excel) e junta
 * tudo num arquivo .zip na pasta "Documentos\SiraTech Backups" do computador.
 */
public class BackupService {

    /** Resultado de um backup: o arquivo criado e quantas linhas cada tabela tinha. */
    public record Resultado(File arquivo, Map<String, Integer> linhas) {
        public int totalLinhas() { return linhas.values().stream().mapToInt(Integer::intValue).sum(); }
    }

    /** Pasta padrão dos backups: Documentos\SiraTech Backups (cria se não existir). */
    public static File pastaPadrao() {
        File docs = new File(System.getProperty("user.home"), "Documents");
        if (!docs.isDirectory()) docs = new File(System.getProperty("user.home"));
        File pasta = new File(docs, "SiraTech Backups");
        pasta.mkdirs();
        return pasta;
    }

    /** Faz o backup na pasta padrão. */
    public Resultado gerar() throws Exception { return gerar(pastaPadrao()); }

    /** Faz o backup na pasta indicada. Lança erro (com a mensagem) se não conseguir. */
    public Resultado gerar(File pasta) throws Exception {
        pasta.mkdirs();
        String quando = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        File destino = new File(pasta, "siratech-backup-" + quando + ".zip");
        File temp = new File(pasta, destino.getName() + ".parcial");
        Map<String, Integer> linhas = new LinkedHashMap<>();
        Exception[] erro = new Exception[1];

        try (Session session = HibernateUtil.getSessionFactory().openSession();
             ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(temp), StandardCharsets.UTF_8)) {
            session.doWork(conn -> {
                try {
                    // Garantia: o backup nunca muda nada no banco. Tudo é lido numa
                    // transação "somente leitura" (e todas as tabelas no mesmo instante).
                    boolean auto = conn.getAutoCommit();
                    if (auto) conn.setAutoCommit(false);
                    try (Statement st = conn.createStatement()) {
                        st.execute("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ, READ ONLY");
                        for (String tabela : tabelas(conn)) linhas.put(tabela, copiarTabela(conn, tabela, zip));
                    } finally {
                        conn.rollback();   // só leu: encerra sem gravar nada
                        if (auto) conn.setAutoCommit(true);
                    }
                } catch (Exception e) { erro[0] = e; }
            });
            if (erro[0] != null) throw erro[0];
            if (linhas.isEmpty()) throw new IllegalStateException("Nenhuma tabela encontrada no banco.");
            zip.putNextEntry(new ZipEntry("LEIA-ME.txt"));
            zip.write(leiaMe(quando, linhas).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (Exception e) {
            temp.delete();
            throw e;
        }
        if (!temp.renameTo(destino)) {
            temp.delete();
            throw new IOException("Não consegui salvar o arquivo em " + pasta.getAbsolutePath());
        }
        return new Resultado(destino, linhas);
    }

    /** Tabelas do sistema (esquema public do banco), em ordem alfabética. */
    static List<String> tabelas(Connection conn) throws SQLException {
        List<String> nomes = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_type = 'BASE TABLE' ORDER BY table_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) nomes.add(rs.getString(1));
        }
        return nomes;
    }

    private static int copiarTabela(Connection conn, String tabela, ZipOutputStream zip) throws Exception {
        if (!tabela.matches("[A-Za-z0-9_]+")) return 0;   // nome estranho: não arrisca
        zip.putNextEntry(new ZipEntry(tabela + ".csv"));
        Writer w = new BufferedWriter(new OutputStreamWriter(new NaoFecha(zip), StandardCharsets.UTF_8));
        w.write('\uFEFF');   // faz o Excel abrir os acentos certinho
        int n = 0;
        try (Statement st = conn.createStatement()) {
            st.setFetchSize(500);
            try (ResultSet rs = st.executeQuery("SELECT * FROM \"" + tabela + "\"")) {
                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();
                for (int i = 1; i <= cols; i++) { if (i > 1) w.write(';'); w.write(campo(md.getColumnName(i))); }
                w.write("\r\n");
                while (rs.next()) {
                    for (int i = 1; i <= cols; i++) { if (i > 1) w.write(';'); w.write(campo(rs.getString(i))); }
                    w.write("\r\n");
                    n++;
                }
            }
        }
        w.flush();
        zip.closeEntry();
        return n;
    }

    /** Um valor da planilha, com aspas quando precisa. */
    public static String campo(String v) {
        if (v == null) return "";
        if (v.indexOf(';') < 0 && v.indexOf('"') < 0 && v.indexOf('\n') < 0 && v.indexOf('\r') < 0) return v;
        return '"' + v.replace("\"", "\"\"") + '"';
    }

    private static String leiaMe(String quando, Map<String, Integer> linhas) {
        StringBuilder sb = new StringBuilder();
        sb.append("BACKUP DO SIRATECH\r\n");
        sb.append("Feito em: ").append(quando.replace('_', ' ')).append("\r\n\r\n");
        sb.append("Cada arquivo .csv é uma tabela do banco e abre no Excel.\r\n");
        sb.append("Guarde este .zip num lugar seguro (pen drive ou nuvem).\r\n\r\n");
        sb.append("Tabelas e quantidade de linhas:\r\n");
        linhas.forEach((t, n) -> sb.append("  ").append(t).append(": ").append(n).append("\r\n"));
        return sb.toString();
    }

    /** Deixa escrever dentro do zip sem fechar o zip quando a planilha termina. */
    private static final class NaoFecha extends FilterOutputStream {
        NaoFecha(OutputStream o) { super(o); }
        @Override public void write(byte[] b, int off, int len) throws IOException { out.write(b, off, len); }
        @Override public void close() throws IOException { flush(); }
    }
}
