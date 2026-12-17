package backend;

import org.hibernate.Session;
import org.hibernate.query.Query;
import java.util.*;

public class HistoricoVetService {

    public HistoricoVet salvar(HistoricoVet h) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            if (h.getId() == 0) session.persist(h);
            else session.merge(h);
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) { e.printStackTrace(); }
        return h;
    }

    // CORREÇÃO: JOIN FETCH carrega animal e fazenda na mesma query
    public List<HistoricoVet> listarPorFazenda(int fazendaId) {
        return Cache.get("HistoricoVetService.listarPorFazenda" + ":" + fazendaId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT DISTINCT h FROM HistoricoVet h " +
                        "LEFT JOIN FETCH h.animal " +
                        "WHERE h.fazenda.id = :fid " +
                        "ORDER BY h.dataAtendimento DESC",
                        HistoricoVet.class)
                        .setParameter("fid", fazendaId)
                        .list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    // CORREÇÃO: JOIN FETCH carrega fazenda e animal
    public List<HistoricoVet> listarPorAnimal(int animalId) {
        return Cache.get("HistoricoVetService.listarPorAnimal" + ":" + animalId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT h FROM HistoricoVet h " +
                        "LEFT JOIN FETCH h.fazenda " +
                        "WHERE h.animal.id = :aid " +
                        "ORDER BY h.dataAtendimento DESC",
                        HistoricoVet.class)
                        .setParameter("aid", animalId)
                        .list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public boolean excluir(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            HistoricoVet h = session.get(HistoricoVet.class, id);
            if (h != null) { session.remove(h); session.getTransaction().commit(); Cache.limpar(); return true; }
            return false;
        } catch (Exception e) { e.printStackTrace(); return false; }
    }
}
