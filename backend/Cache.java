package backend;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Memória curta de consultas ao banco.
 *
 * Uma mesma lista pedida várias vezes em poucos segundos (ex.: todos os alertas, uma vez por animal)
 * vai ao banco só uma vez. Qualquer gravação no banco limpa tudo, então nada fica desatualizado;
 * mudanças feitas por fora (ex.: o simulador) aparecem em no máximo {@link #VALIDADE_MS}.
 */
public final class Cache {

    public static final long VALIDADE_MS = 4000;

    private record Item(Object valor, long criadoEm) {}

    private static final Map<String, Item> itens = new ConcurrentHashMap<>();

    private Cache() {}

    @SuppressWarnings("unchecked")
    public static <T> T get(String chave, Supplier<T> carregar) {
        long agora = System.currentTimeMillis();
        Item it = itens.get(chave);
        if (it == null || agora - it.criadoEm() > VALIDADE_MS) {
            T valor = carregar.get();
            it = new Item(valor, agora);
            itens.put(chave, it);
        }
        Object v = it.valor();
        // Devolve uma cópia da lista para que uma tela que ordene/altere a lista não afete as outras.
        if (v instanceof List<?> l) return (T) new ArrayList<>(l);
        return (T) v;
    }

    /** Para consultas que precisam estar sempre frescas (ex.: posições do mapa ao vivo). */
    public static <T> T semCache(String chave, Supplier<T> carregar) {
        return carregar.get();
    }

    /** Esquece tudo (chamado depois de qualquer gravação no banco). */
    public static void limpar() {
        itens.clear();
    }
}
