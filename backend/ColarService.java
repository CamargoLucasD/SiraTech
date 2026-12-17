package backend;

import org.hibernate.Session;
import org.hibernate.query.Query;
import java.util.*;

public class ColarService {

    // ─── LEITURA ──────────────────────────────────────────────────────────────

    public List<Colar> listarDisponiveis() {
        return Cache.get("ColarService.listarDisponiveis", () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery(
                        "FROM Colar c WHERE c.disponivel = true", Colar.class).list();
            } catch (Exception e) {
                e.printStackTrace();
                return new ArrayList<>();
            }
            });
    }

    public List<Colar> listarTodos() {
        return Cache.get("ColarService.listarTodos", () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                return session.createQuery("FROM Colar c ORDER BY c.id", Colar.class).list();
            } catch (Exception e) {
                e.printStackTrace();
                return new ArrayList<>();
            }
            });
    }

    public Optional<Colar> buscarPorId(String id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return Optional.ofNullable(session.get(Colar.class, id));
        } catch (Exception e) {
            e.printStackTrace();
            return Optional.empty();
        }
    }

    public boolean existePorId(String id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Long count = session.createQuery(
                    "SELECT COUNT(c) FROM Colar c WHERE c.id = :id", Long.class)
                    .setParameter("id", id)
                    .uniqueResult();
            return count != null && count > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // ─── ESCRITA ──────────────────────────────────────────────────────────────

    public void salvar(Colar colar) {
        if (existePorId(colar.getId())) {
            throw new IllegalArgumentException("Já existe uma coleira com o ID: " + colar.getId());
        }
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.persist(colar);
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Erro ao salvar coleira: " + e.getMessage(), e);
        }
    }

    public void atualizar(Colar colar) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            session.merge(colar);
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Erro ao atualizar coleira: " + e.getMessage(), e);
        }
    }

    public void excluir(String id, AnimalService animalService) {
        boolean vinculada = animalService.listarTodos().stream()
                .anyMatch(a -> a.getColar() != null && a.getColar().getId().equals(id));
        if (vinculada) {
            throw new IllegalStateException(
                "A coleira " + id + " está vinculada a um animal. Libere-a antes de excluir.");
        }
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Colar c = session.get(Colar.class, id);
            if (c != null) {
                session.remove(c);
            }
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Erro ao excluir coleira: " + e.getMessage(), e);
        }
    }

    // ─── OPERAÇÕES DE VÍNCULO ────────────────────────────────────────────────

    public boolean vincularAoAnimal(String colarId, Animal animal) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Colar colar = session.get(Colar.class, colarId);
            if (colar != null && colar.isDisponivel()) {
                colar.setDisponivel(false);
                animal.setColar(colar);
                session.merge(colar);
                session.merge(animal);
                session.getTransaction().commit(); Cache.limpar();
                return true;
            }
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public void liberarColar(String colarId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Colar colar = session.get(Colar.class, colarId);
            if (colar != null) {
                colar.setDisponivel(true);
                session.merge(colar);
            }
            session.getTransaction().commit(); Cache.limpar();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ─── CONSULTAS ───────────────────────────────────────────────────────────

    public List<Colar> colaresBateriaBaixa(int limiar) {
        return Cache.get("ColarService.colaresBateriaBaixa" + ":" + limiar, () -> {
            try (Session session = HibernateUtil.getSessionFactory().openSession()) {
                Query<Colar> query = session.createQuery(
                        "FROM Colar c WHERE c.bateria <= :limiar", Colar.class);
                query.setParameter("limiar", limiar);
                return query.list();
            } catch (Exception e) {
                e.printStackTrace();
                return new ArrayList<>();
            }
            });
    }
}
