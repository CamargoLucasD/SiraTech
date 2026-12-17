package backend;

import org.hibernate.Session;
import java.util.ArrayList;
import java.util.List;

/**
 * JogoService — o sistema como "escritório" do jogo:
 * lê o progresso gravado pelo simulador e manda ordens para ele (tabela jogo_ordem).
 */
public class JogoService {

    /** Progresso atual do jogo (se o simulador nunca gravou, vem vazio com existe = false). */
    public JogoEstado lerEstado() {
        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            return JogoEstado.de(s.get(JogoSave.class, 1));
        } catch (Exception e) {
            e.printStackTrace();
            return new JogoEstado();
        }
    }

    /** Últimas ordens, da mais nova para a mais antiga. */
    public List<JogoOrdem> ultimasOrdens(int limite) {
        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            return s.createQuery("FROM JogoOrdem o ORDER BY o.id DESC", JogoOrdem.class).setMaxResults(limite).list();
        } catch (Exception e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    /** Manda uma ordem; o simulador cumpre em poucos segundos se estiver aberto. */
    public JogoOrdem enviar(Integer fazendaId, String fazendaNome, String tipo, String parametro, String usuario) {
        return enviar(fazendaId, fazendaNome, tipo, parametro, usuario, JogoOrdem.AUTOMATICO);
    }

    /** modo: AUTOMATICO (o peão faz na hora) ou TAREFA (o fazendeiro do jogo anda até lá e faz). */
    public JogoOrdem enviar(Integer fazendaId, String fazendaNome, String tipo, String parametro, String usuario, String modo) {
        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            s.beginTransaction();
            JogoOrdem o = new JogoOrdem(fazendaId, fazendaNome, tipo, parametro, usuario);
            o.setModo(modo);
            s.persist(o);
            s.getTransaction().commit();
            return o;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Cancela uma ordem que ainda não foi cumprida. */
    public boolean cancelar(int id) {
        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            s.beginTransaction();
            JogoOrdem o = s.get(JogoOrdem.class, id);
            boolean ok = o != null && (JogoOrdem.PENDENTE.equals(o.getStatus()) || JogoOrdem.EM_ANDAMENTO.equals(o.getStatus()));
            if (ok) o.setStatus(JogoOrdem.CANCELADA);
            s.getTransaction().commit();
            return ok;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}
