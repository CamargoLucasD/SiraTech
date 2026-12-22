package backend;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * "CONFERIR DADOS" (Config → Banco de dados): procura problemas nos cadastros.
 * Só LÊ o banco — não muda nada.
 */
public class ConferenciaService {

    /** Um tipo de problema e a lista do que foi achado. */
    public record Secao(String titulo, String explica, List<String> itens) {}

    private static final DateTimeFormatter BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Backend b;

    public ConferenciaService(Backend b) { this.b = b; }

    public List<Secao> conferir(int limiteBateria) {
        List<Animal> animais = b.animalService.listarTodos();
        List<Fazenda> fazendas = b.fazendaService.listarTodas();
        Map<Integer, String> nomeFazenda = new HashMap<>();
        for (Fazenda f : fazendas) nomeFazenda.put(f.getId(), f.getNome());
        List<Animal> ativos = new ArrayList<>();
        for (Animal a : animais) if (ativo(a)) ativos.add(a);

        List<Secao> secoes = new ArrayList<>();

        // 1. Animais sem fazenda (ou com uma fazenda que não existe mais)
        List<String> semFazenda = new ArrayList<>();
        for (Animal a : ativos)
            if (a.getFazendaId() == null || !nomeFazenda.containsKey(a.getFazendaId()))
                semFazenda.add(rotulo(a) + (a.getFazendaId() == null ? "" : "  (fazenda nº " + a.getFazendaId() + " não existe)"));
        secoes.add(new Secao("Animais sem fazenda", "Abra o animal em ANIMAIS → EDITAR e escolha a fazenda.", semFazenda));

        // 2. Número de brinco repetido
        Map<String, List<Animal>> porBrinco = new TreeMap<>();
        for (Animal a : ativos) {
            String n = a.getNumeroBrinco() == null ? "" : a.getNumeroBrinco().trim();
            if (!n.isEmpty()) porBrinco.computeIfAbsent(n.toUpperCase(Locale.ROOT), k -> new ArrayList<>()).add(a);
        }
        List<String> repetidos = new ArrayList<>();
        porBrinco.forEach((n, lista) -> {
            if (lista.size() < 2) return;
            StringBuilder sb = new StringBuilder("Brinco " + lista.get(0).getNumeroBrinco().trim() + ": ");
            for (int i = 0; i < lista.size(); i++) sb.append(i > 0 ? ", " : "").append(lista.get(i).getNome()).append(" (").append(fazenda(lista.get(i), nomeFazenda)).append(")");
            repetidos.add(sb.toString());
        });
        secoes.add(new Secao("Número de brinco repetido", "Dois animais com o mesmo número. Corrija em ANIMAIS → EDITAR.", repetidos));

        // 3. Vacinas vencidas (só a dose mais recente de cada vacina de cada animal ativo)
        Set<Integer> idsAtivos = new HashSet<>();
        for (Animal a : ativos) idsAtivos.add(a.getId());
        Map<String, Vacina> ultima = new HashMap<>();
        for (Fazenda f : fazendas)
            for (Vacina v : b.vacinaService.listarPorFazenda(f.getId())) {
                if (v.getAnimal() == null || !idsAtivos.contains(v.getAnimal().getId())) continue;
                String chave = v.getAnimal().getId() + "|" + (v.getTipoVacina() == null ? "" : v.getTipoVacina().trim().toLowerCase(Locale.ROOT));
                Vacina atual = ultima.get(chave);
                if (atual == null || depois(v, atual)) ultima.put(chave, v);
            }
        LocalDate hoje = LocalDate.now();
        List<Vacina> vencidas = new ArrayList<>();
        for (Vacina v : ultima.values()) if (v.getProximaDose() != null && v.getProximaDose().isBefore(hoje)) vencidas.add(v);
        vencidas.sort(Comparator.comparing(Vacina::getProximaDose));
        List<String> vencidasTxt = new ArrayList<>();
        for (Vacina v : vencidas)
            vencidasTxt.add(v.getAnimal().getNome() + " — " + v.getTipoVacina() + ": venceu em " + v.getProximaDose().format(BR)
                    + " (" + java.time.temporal.ChronoUnit.DAYS.between(v.getProximaDose(), hoje) + " dias)");
        secoes.add(new Secao("Vacinas vencidas", "Lance a nova dose em SAÚDE → VACINAÇÃO.", vencidasTxt));

        // 4. Brincos com bateria baixa
        List<String> bateria = new ArrayList<>();
        Map<String, String> donoDoBrinco = new HashMap<>();
        for (Animal a : ativos) if (a.getColar() != null) donoDoBrinco.put(a.getColar().getId(), a.getNome());
        List<Colar> fracos = new ArrayList<>(b.colarService.colaresBateriaBaixa(limiteBateria));
        fracos.sort(Comparator.comparingInt(Colar::getBateria));
        for (Colar c : fracos)
            bateria.add(c.getId() + " — " + c.getBateria() + "%" + (donoDoBrinco.containsKey(c.getId()) ? "  (no animal " + donoDoBrinco.get(c.getId()) + ")" : "  (sem animal)"));
        secoes.add(new Secao("Brincos com bateria baixa (até " + limiteBateria + "%)", "Troque ou recarregue. Veja em BRINCOS → MANUTENÇÃO.", bateria));

        // 5. Animais ativos sem brinco eletrônico
        List<String> semBrinco = new ArrayList<>();
        for (Animal a : ativos) if (a.getColar() == null) semBrinco.add(rotulo(a) + " — " + fazenda(a, nomeFazenda));
        secoes.add(new Secao("Animais sem brinco eletrônico", "Sem brinco o animal não aparece no mapa. Use BRINCOS → VINCULAR A ANIMAL.", semBrinco));

        return secoes;
    }

    /** Vendidos e abatidos não entram na conferência. */
    static boolean ativo(Animal a) {
        String s = a.getStatus();
        return s == null || !(s.equalsIgnoreCase("Vendido") || s.equalsIgnoreCase("Abatido"));
    }

    private static boolean depois(Vacina a, Vacina b) {
        LocalDate da = a.getDataAplicacao(), db = b.getDataAplicacao();
        if (da == null) return false;
        if (db == null) return true;
        return da.isAfter(db) || (da.isEqual(db) && a.getId() > b.getId());
    }

    private static String rotulo(Animal a) {
        return a.getNome() + (a.getNumeroBrinco() != null && !a.getNumeroBrinco().isBlank() ? " (brinco " + a.getNumeroBrinco().trim() + ")" : "");
    }

    private static String fazenda(Animal a, Map<Integer, String> nomes) {
        String n = a.getFazendaId() == null ? null : nomes.get(a.getFazendaId());
        return n == null ? "sem fazenda" : n;
    }
}
