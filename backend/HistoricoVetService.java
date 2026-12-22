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

    // ── Pesagens (ficam no histórico com o procedimento "Pesagem", igual à balança do jogo) ──

    public static final String PESAGEM = "Pesagem";
    private static final java.util.regex.Pattern KG = java.util.regex.Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*kg");

    /** Pesagens da fazenda, da mais nova para a mais antiga. */
    public List<HistoricoVet> listarPesagens(int fazendaId) {
        List<HistoricoVet> r = new ArrayList<>();
        for (HistoricoVet h : listarPorFazenda(fazendaId)) if (PESAGEM.equalsIgnoreCase(h.getProcedimento())) r.add(h);
        r.sort((a, b) -> {
            int c = b.getDataAtendimento() == null || a.getDataAtendimento() == null ? 0 : b.getDataAtendimento().compareTo(a.getDataAtendimento());
            return c != 0 ? c : Integer.compare(b.getId(), a.getId());
        });
        return r;
    }

    /** Peso anotado numa pesagem ("412,5 kg (antes 400,0 kg)" → 412.5). null se não achar. */
    public static Double pesoDe(String obs) { return kg(obs, 0); }
    /** Peso de antes anotado na pesagem. null se não achar. */
    public static Double pesoAntesDe(String obs) { return kg(obs, 1); }

    private static Double kg(String obs, int qual) {
        if (obs == null) return null;
        java.util.regex.Matcher m = KG.matcher(obs);
        for (int i = 0; m.find(); i++) if (i == qual) return Double.parseDouble(m.group(1).replace(',', '.'));
        return null;
    }

    /**
     * Registra uma pesagem: muda o peso na ficha do animal e anota no histórico.
     * Retorna null se deu certo, ou a mensagem do erro.
     */
    public String registrarPeso(int animalId, java.time.LocalDate data, double peso, String quem) {
        if (peso <= 0 || peso > 2000) return "O peso precisa ficar entre 1 e 2000 kg.";
        if (data == null) return "Informe a data da pesagem.";
        if (data.isAfter(java.time.LocalDate.now())) return "A data não pode ser no futuro.";
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            session.beginTransaction();
            Animal a = session.get(Animal.class, animalId);
            if (a == null) { session.getTransaction().rollback(); return "Animal não encontrado."; }
            double antes = a.getPeso();
            a.setPeso(peso);
            Fazenda f = a.getFazendaId() != null ? session.get(Fazenda.class, a.getFazendaId()) : null;
            session.persist(new HistoricoVet(a, f, data, PESAGEM, quem,
                    String.format("%.1f kg (antes %.1f kg)", peso, antes)));
            session.getTransaction().commit(); Cache.limpar();
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return "Não foi possível salvar. Confira a internet.";
        }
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
