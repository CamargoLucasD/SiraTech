package backend;

import java.util.*;

/**
 * Árvore da família de um animal, montada a partir do cadastro (etapa 13).
 * Pai, mãe, os quatro avós, filhos e irmãos. Quem não está no cadastro fica null
 * (o pai de sêmen aparece só pelo nome, em {@link Animal#getPaiNome()}).
 *
 * Arquivo igual no jogo e no SiraTech.
 */
public final class Genealogia {

    public final Animal animal;
    public final Animal pai, mae;
    public final Animal avoPaterno, avoPaterna, avoMaterno, avoMaterna;
    public final List<Animal> filhos, irmaos;

    private Genealogia(Animal a, Map<Integer, Animal> porId, Collection<Animal> todos) {
        animal = a;
        pai = buscar(porId, a.getPaiId());
        mae = buscar(porId, a.getMaeId());
        avoPaterno = pai == null ? null : buscar(porId, pai.getPaiId());
        avoPaterna = pai == null ? null : buscar(porId, pai.getMaeId());
        avoMaterno = mae == null ? null : buscar(porId, mae.getPaiId());
        avoMaterna = mae == null ? null : buscar(porId, mae.getMaeId());
        List<Animal> f = new ArrayList<>(), ir = new ArrayList<>();
        for (Animal o : todos) {
            if (o == null || o.getId() == a.getId()) continue;
            if (igual(o.getPaiId(), a.getId()) || igual(o.getMaeId(), a.getId())) f.add(o);
            else if (irmaos(a, o)) ir.add(o);
        }
        Comparator<Animal> porIdade = Comparator.comparingInt(Animal::getId);
        f.sort(porIdade);
        ir.sort(porIdade);
        filhos = Collections.unmodifiableList(f);
        irmaos = Collections.unmodifiableList(ir);
    }

    /** Monta a árvore do animal usando a lista do cadastro (pode ter vendidos e abatidos). */
    public static Genealogia de(Animal a, Collection<Animal> todos) {
        Map<Integer, Animal> porId = new HashMap<>();
        for (Animal o : todos) if (o != null) porId.put(o.getId(), o);
        porId.put(a.getId(), a);
        return new Genealogia(a, porId, todos);
    }

    private static Animal buscar(Map<Integer, Animal> m, Integer id) { return id == null ? null : m.get(id); }
    private static boolean igual(Integer x, int y) { return x != null && x == y; }

    /** Têm o mesmo pai ou a mesma mãe (inclusive o mesmo touro de sêmen). */
    public static boolean irmaos(Animal x, Animal y) {
        if (x == null || y == null || x.getId() == y.getId()) return false;
        if (x.getPaiId() != null && x.getPaiId().equals(y.getPaiId())) return true;
        if (x.getMaeId() != null && x.getMaeId().equals(y.getMaeId())) return true;
        return x.getPaiNome() != null && x.getPaiId() == null && x.getPaiNome().equals(y.getPaiNome());
    }

    /** Parentes próximos: irmãos, ou um é pai/mãe do outro. Cruzar parentes dá cria mais fraca. */
    public static boolean parentes(Animal x, Animal y) {
        if (x == null || y == null || x.getId() == y.getId()) return false;
        if (igual(x.getPaiId(), y.getId()) || igual(x.getMaeId(), y.getId())) return true;
        if (igual(y.getPaiId(), x.getId()) || igual(y.getMaeId(), x.getId())) return true;
        return irmaos(x, y);
    }

    /** Os pais deste animal são parentes entre si? */
    public boolean filhoDeParentes() {
        if (pai != null && mae != null) return parentes(pai, mae);
        return mae != null && animal.getPaiNome() != null && animal.getPaiId() == null && animal.getPaiNome().equals(mae.getPaiNome());
    }

    /** Nome do pai para mostrar: do cadastro, do sêmen ou "desconhecido". */
    public String nomeDoPai() {
        if (pai != null) return nome(pai);
        if (animal.getPaiNome() != null && !animal.getPaiNome().isBlank()) return animal.getPaiNome();
        return "desconhecido";
    }
    public String nomeDaMae() { return mae != null ? nome(mae) : "desconhecida"; }

    public static String nome(Animal a) {
        if (a == null) return "—";
        return a.getNome() != null && !a.getNome().isBlank() ? a.getNome() : "#" + a.getId();
    }

    /** ★★★☆☆ (ou — sem nota). */
    public static String estrelas(Integer nota) {
        if (nota == null) return "—";
        int n = Math.max(1, Math.min(5, nota));
        return "★".repeat(n) + "☆".repeat(5 - n);
    }

    /** "leite ★★★☆☆ · peso ★★☆☆☆ · resistência ★★★★☆" */
    public static String resumoNotas(Animal a) {
        if (a == null || !a.temNotas()) return "genética ainda não avaliada";
        return "leite " + estrelas(a.getNotaLeite()) + "  ·  peso " + estrelas(a.getNotaPeso()) + "  ·  resistência " + estrelas(a.getNotaResistencia());
    }
}
