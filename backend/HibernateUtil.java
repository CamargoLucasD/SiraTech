package backend;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import io.github.cdimascio.dotenv.Dotenv;

public class HibernateUtil {

    private static volatile SessionFactory sessionFactory;
    private static volatile boolean falhou = false;

    /** true quando a conexão com o banco já está pronta. */
    public static boolean pronto() { return sessionFactory != null; }
    /** true se a última tentativa de conectar deu erro. */
    public static boolean falhou() { return falhou && sessionFactory == null; }

    public static synchronized SessionFactory getSessionFactory() {
        if (sessionFactory == null) {
            try {
                Configuration config = new Configuration();
                config.configure("hibernate.cfg.xml");
                Dotenv dotenv = Dotenv.load();

                String host     = dotenv.get("DB_HOST");
                String port     = dotenv.get("DB_PORT", "5432");
                String dbName   = dotenv.get("DB_NAME");
                String user     = dotenv.get("DB_USER");
                String password = dotenv.get("DB_PASSWORD");

                if (host == null || dbName == null || user == null || password == null) {
                    throw new IllegalStateException(
                        "Variáveis de ambiente obrigatórias não configuradas. " +
                        "Defina DB_HOST, DB_NAME, DB_USER e DB_PASS antes de iniciar a aplicação."
                    );
                }

                config.setProperty("hibernate.connection.url",
                        "jdbc:postgresql://" + host + ":" + port + "/" + dbName + "?sslmode=require");
                config.setProperty("hibernate.connection.username", user);
                config.setProperty("hibernate.connection.password", password);

                // Conexões gerenciadas pelo HikariCP: ficam abertas e prontas (sem reconectar a cada consulta)
                // e são testadas periodicamente para não "morrerem" paradas.
                config.setProperty("hibernate.connection.provider_class",
                        "org.hibernate.hikaricp.internal.HikariCPConnectionProvider");
                config.setProperty("hibernate.hikari.maximumPoolSize", "6");
                config.setProperty("hibernate.hikari.minimumIdle", "2");
                config.setProperty("hibernate.hikari.idleTimeout", "300000");
                config.setProperty("hibernate.hikari.keepaliveTime", "120000");
                config.setProperty("hibernate.hikari.maxLifetime", "1500000");
                config.setProperty("hibernate.hikari.connectionTimeout", "15000");

                // Entidades
                config.addAnnotatedClass(Animal.class);
                config.addAnnotatedClass(Colar.class);
                config.addAnnotatedClass(Localizacao.class);
                config.addAnnotatedClass(Lote.class);
                config.addAnnotatedClass(Fazenda.class);
                config.addAnnotatedClass(Alerta.class);
                config.addAnnotatedClass(Usuario.class);
                config.addAnnotatedClass(Vacina.class);
                config.addAnnotatedClass(HistoricoVet.class);
                config.addAnnotatedClass(Transacao.class);
                config.addAnnotatedClass(JogoSave.class);    // jogo: progresso gravado pelo simulador (só leitura)
                config.addAnnotatedClass(JogoOrdem.class);   // jogo: ordens que o sistema manda para o simulador

                sessionFactory = config.buildSessionFactory();

            } catch (IllegalStateException e) {
                falhou = true;
                throw e;
            } catch (Exception e) {
                falhou = true;
                throw new RuntimeException("Erro ao iniciar Hibernate: " + e.getMessage(), e);
            }
        }
        return sessionFactory;
    }

    public static void fechar() {
        if (sessionFactory != null) {
            sessionFactory.close();
        }
    }
}
