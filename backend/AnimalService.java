package backend;

import org.hibernate.Session;
import org.hibernate.query.Query;
import java.util.*;

public class AnimalService {

    public Animal cadastrar(Animal animal) {
        if (animal.getNumeroBrinco() != null && !animal.getNumeroBrinco().isBlank()) {
            Optional<Animal> existente = buscarPorBrinco(animal.getNumeroBrinco());
            if (existente.isPresent()) {
                throw new IllegalArgumentException(
                    "Já existe um animal cadastrado com o brinco: " + animal.getNumeroBrinco());
            }
        }
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.persist(animal);
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Erro ao cadastrar animal: " + e.getMessage(), e);
        }
        return animal;
    }

    public Optional<Animal> buscarPorId(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Animal> result = session.createQuery(
                    "SELECT a FROM Animal a LEFT JOIN FETCH a.colar WHERE a.id = :id",
                    Animal.class)
                    .setParameter("id", id)
                    .list();
            return result.isEmpty() ? Optional.empty() : Optional.of(result.get(0));
        } catch (Exception e) { e.printStackTrace(); return Optional.empty(); }
    }

    public Optional<Animal> buscarPorBrinco(String brinco) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<Animal> q = session.createQuery(
                    "FROM Animal a WHERE LOWER(a.numeroBrinco) = LOWER(:brinco)", Animal.class);
            q.setParameter("brinco", brinco);
            return Optional.ofNullable(q.uniqueResult());
        } catch (Exception e) { e.printStackTrace(); return Optional.empty(); }
    }

    public List<Animal> listarTodos() {
        return Cache.get("AnimalService.listarTodos", () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT DISTINCT a FROM Animal a LEFT JOIN FETCH a.colar",
                        Animal.class).list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public List<Animal> listarPorFazenda(int fazendaId) {
        return Cache.get("AnimalService.listarPorFazenda" + ":" + fazendaId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT DISTINCT a FROM Animal a " +
                        "LEFT JOIN FETCH a.colar " +
                        "WHERE a.fazendaId = :fid",
                        Animal.class)
                        .setParameter("fid", fazendaId)
                        .list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public List<Animal> listarAtivosPorFazenda(int fazendaId) {
        return Cache.get("AnimalService.listarAtivosPorFazenda" + ":" + fazendaId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT DISTINCT a FROM Animal a " +
                        "LEFT JOIN FETCH a.colar " +
                        "WHERE a.fazendaId = :fid AND a.status = 'Ativo'",
                        Animal.class)
                        .setParameter("fid", fazendaId)
                        .list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public List<Animal> listarAtivos() {
        return Cache.get("AnimalService.listarAtivos", () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT DISTINCT a FROM Animal a " +
                        "LEFT JOIN FETCH a.colar " +
                        "WHERE a.status = 'Ativo'",
                        Animal.class).list();
            } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
            });
    }

    public List<Animal> buscarPorTermo(String termo, int fazendaId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            String t = "%" + termo.toLowerCase() + "%";
            return session.createQuery(
                    "SELECT DISTINCT a FROM Animal a " +
                    "LEFT JOIN FETCH a.colar " +
                    "WHERE a.fazendaId = :fid " +
                    "AND (LOWER(a.nome) LIKE :t OR LOWER(a.numeroBrinco) LIKE :t " +
                    "OR LOWER(a.lote) LIKE :t OR LOWER(a.raca) LIKE :t)",
                    Animal.class)
                    .setParameter("fid", fazendaId)
                    .setParameter("t", t)
                    .list();
        } catch (Exception e) { e.printStackTrace(); return new ArrayList<>(); }
    }

    public boolean atualizar(Animal animal) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.merge(animal);
            session.getTransaction().commit(); Cache.limpar();
            return true;
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    public boolean remover(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Animal animal = session.get(Animal.class, id);
            if (animal != null) {
                session.remove(animal);
                session.getTransaction().commit(); Cache.limpar();
                return true;
            }
            return false;
        } catch (Exception e) { e.printStackTrace(); return false; }
    }

    public int totalAnimais() {
        return Cache.get("AnimalService.totalAnimais", () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery("SELECT COUNT(a) FROM Animal a", Long.class)
                        .uniqueResult().intValue();
            } catch (Exception e) { e.printStackTrace(); return 0; }
            });
    }

    public int totalAnimaisPorFazenda(int fazendaId) {
        return Cache.get("AnimalService.totalAnimaisPorFazenda" + ":" + fazendaId, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "SELECT COUNT(a) FROM Animal a WHERE a.fazendaId = :fid", Long.class)
                        .setParameter("fid", fazendaId).uniqueResult().intValue();
            } catch (Exception e) { e.printStackTrace(); return 0; }
            });
    }
}
