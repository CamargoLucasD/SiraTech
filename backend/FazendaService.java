package backend;

import org.hibernate.Session;
import java.util.*;

public class FazendaService {

    public Fazenda cadastrar(Fazenda fazenda) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.persist(fazenda);
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return fazenda;
    }

    public List<Fazenda> listarTodas() {
        return Cache.get("FazendaService.listarTodas", () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery("FROM Fazenda", Fazenda.class).list();
            } catch (Exception e) {
                e.printStackTrace();
                return new ArrayList<>();
            }
            });
    }

    public Optional<Fazenda> buscarPorId(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return Optional.ofNullable(session.get(Fazenda.class, id));
        } catch (Exception e) {
            e.printStackTrace();
            return Optional.empty();
        }
    }

    public Fazenda getFazendaPrincipal() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("FROM Fazenda f ORDER BY f.id ASC", Fazenda.class)
                    .setMaxResults(1)
                    .uniqueResult();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public boolean atualizar(Fazenda fazenda) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.merge(fazenda);
            session.getTransaction().commit(); Cache.limpar();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean excluir(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Fazenda f = session.get(Fazenda.class, id);
            if (f != null) {
                session.remove(f);
                session.getTransaction().commit(); Cache.limpar();
                return true;
            }
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}
