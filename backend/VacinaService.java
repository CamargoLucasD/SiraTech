package backend;

import org.hibernate.Session;
import org.hibernate.query.Query;
import java.util.*;

public class VacinaService {

    public Vacina salvar(Vacina vacina) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            if (vacina.getId() == 0) session.persist(vacina);
            else session.merge(vacina);
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) { e.printStackTrace(); }
        return vacina;
    }

    public Optional<Vacina> buscarPorId(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            // CORREÇÃO: JOIN FETCH garante que animal e fazenda estejam carregados
            List<Vacina> result = session.createQuery(
                    "SELECT v FROM Vacina v " +
                    "LEFT JOIN FETCH v.animal " +
                    "LEFT JOIN FETCH v.fazenda " +
                    "WHERE v.id = :id", Vacina.class)
                    .setParameter("id", id)
                    .list();
            return result.isEmpty() ? Optional.empty() : Optional.of(result.get(0));
        } catch (Exception e) {
            e.printStackTrace();
            return Optional.empty();
        }
    }

    public Vacina atualizar(Vacina vacina) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.merge(vacina);
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return vacina;
    }

    // CORREÇÃO: JOIN FETCH carrega animal junto, evitando lazy load após fechar sessão
    public List<Vacina> listarPorFazenda(int fazendaId) {
        return Cache.get("VacinaService.listarPorFazenda" + ":" + fazendaId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT DISTINCT v FROM Vacina v " +
                        "LEFT JOIN FETCH v.animal " +
                        "WHERE v.fazenda.id = :fid " +
                        "ORDER BY v.proximaDose ASC",
                        Vacina.class)
                        .setParameter("fid", fazendaId)
                        .list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public List<Vacina> listarPorAnimal(int animalId) {
        return Cache.get("VacinaService.listarPorAnimal" + ":" + animalId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT v FROM Vacina v " +
                        "LEFT JOIN FETCH v.animal " +
                        "WHERE v.animal.id = :aid " +
                        "ORDER BY v.dataAplicacao DESC",
                        Vacina.class)
                        .setParameter("aid", animalId)
                        .list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public List<Vacina> listarVencendoEm30Dias(int fazendaId) {
        return Cache.get("VacinaService.listarVencendoEm30Dias" + ":" + fazendaId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                java.time.LocalDate hoje   = java.time.LocalDate.now();
                java.time.LocalDate limite = hoje.plusDays(30);
                return session.createQuery(
                        "SELECT DISTINCT v FROM Vacina v " +
                        "LEFT JOIN FETCH v.animal " +
                        "WHERE v.fazenda.id = :fid " +
                        "AND v.proximaDose <= :limite AND v.proximaDose >= :hoje " +
                        "ORDER BY v.proximaDose ASC",
                        Vacina.class)
                        .setParameter("fid", fazendaId)
                        .setParameter("limite", limite)
                        .setParameter("hoje", hoje)
                        .list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public boolean excluir(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Vacina v = session.get(Vacina.class, id);
            if (v != null) { session.remove(v); session.getTransaction().commit(); Cache.limpar(); return true; }
            return false;
        } catch (Exception e) { e.printStackTrace(); return false; }
    }
}
