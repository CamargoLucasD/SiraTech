package frontend;

import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

/**
 * Trabalho em segundo plano: buscas no banco rodam fora da tela,
 * para a janela nunca congelar enquanto espera a internet.
 */
public final class Fundo {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "siratech-fundo");
        t.setDaemon(true);
        return t;
    });

    private Fundo() {}

    /** Roda algo em segundo plano (sem mexer na tela). */
    public static void executar(Runnable trabalho) {
        POOL.execute(() -> {
            try { trabalho.run(); } catch (Throwable e) { e.printStackTrace(); }
        });
    }

    /** Busca em segundo plano e depois mostra o resultado na tela. */
    public static <T> void carregar(Supplier<T> buscar, Consumer<T> mostrar) {
        POOL.execute(() -> {
            try {
                T valor = buscar.get();
                SwingUtilities.invokeLater(() -> mostrar.accept(valor));
            } catch (Throwable e) { e.printStackTrace(); }
        });
    }
}
