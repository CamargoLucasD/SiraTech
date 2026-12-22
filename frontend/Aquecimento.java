package frontend;

import backend.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Pré-carrega em segundo plano (e em paralelo) os dados que cada tela vai usar.
 * Depois disso a tela se monta lendo da memória curta ({@link Cache}), sem esperar o banco.
 */
final class Aquecimento {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "siratech-aquece");
        t.setDaemon(true);
        return t;
    });

    private Aquecimento() {}

    /** Bloqueia (fora da tela!) até os dados da tela estarem na memória. */
    static void para(int tela, Backend b) {
        Fazenda fa = b.getFazendaAtiva();
        List<Runnable> t = new ArrayList<>();
        t.add(() -> b.fazendaService.listarTodas());
        t.add(() -> b.alertaService.totalAtivos());
        if (fa != null) t.add(() -> b.animalService.listarPorFazenda(fa.getId()));
        else            t.add(() -> b.animalService.listarTodos());

        switch (tela) {
            case MainFrame.TELA_DASHBOARD -> {
                t.add(() -> b.alertaService.listarAtivos());
                if (fa != null) t.add(() -> b.alertaService.listarTodosPorFazenda(fa.getId()));
                else            t.add(() -> b.alertaService.listarTodos());
            }
            case MainFrame.TELA_ANIMAIS -> {
                t.add(() -> b.colarService.listarDisponiveis());
                t.add(() -> b.loteService.listarAtivos());
                if (fa != null) t.add(() -> b.loteService.listarAtivosPorFazenda(fa.getId()));
                else            t.add(() -> b.loteService.listarAtivos());
            }
            case MainFrame.TELA_ALERTAS -> {
                t.add(() -> b.colarService.colaresBateriaBaixa(Preferencias.limiteBateria()));
                t.add(() -> b.rastreamentoService.totalRegistros());
                if (fa != null) {
                    t.add(() -> b.alertaService.listarAtivosPorFazenda(fa.getId()));
                    t.add(() -> b.alertaService.listarTodosPorFazenda(fa.getId()));
                } else {
                    t.add(() -> b.alertaService.listarAtivos());
                    t.add(() -> b.alertaService.listarTodos());
                }
            }
            case MainFrame.TELA_RELATORIOS -> {
                t.add(() -> b.alertaService.listarAtivos());
                t.add(() -> b.alertaService.listarTodos());
                t.add(() -> b.colarService.listarTodos());
                t.add(() -> b.colarService.colaresBateriaBaixa(Preferencias.limiteBateria()));
                t.add(() -> b.animalService.listarTodos());
                t.add(() -> b.loteService.listarAtivos());
            }
            case MainFrame.TELA_SAUDE -> {
                if (fa != null) {
                    t.add(() -> b.vacinaService.listarPorFazenda(fa.getId()));
                    t.add(() -> b.historicoVetService.listarPorFazenda(fa.getId()));
                }
            }
            case MainFrame.TELA_FINANCEIRO -> {
                if (fa != null) {
                    t.add(() -> b.transacaoService.listarPorFazenda(fa.getId()));
                    t.add(() -> b.transacaoService.totalVendasPorFazenda(fa.getId()));
                    t.add(() -> b.transacaoService.totalComprasPorFazenda(fa.getId()));
                }
                t.add(() -> b.animalService.listarTodos());
            }
            case MainFrame.TELA_CONFIG -> {
                t.add(() -> b.alertaService.listarTodos());
                t.add(() -> b.colarService.listarTodos());
                t.add(() -> b.animalService.totalAnimais());
            }
            case MainFrame.TELA_COLEIRAS -> {
                t.add(() -> b.colarService.listarTodos());
                t.add(() -> b.colarService.colaresBateriaBaixa(Preferencias.limiteBateria()));
                t.add(() -> b.animalService.listarTodos());
            }
            default -> {}
        }
        List<Future<?>> fs = new ArrayList<>();
        for (Runnable r : t) fs.add(POOL.submit(r));
        for (Future<?> f : fs) {
            try { f.get(20, TimeUnit.SECONDS); } catch (Exception ignorado) { /* a tela busca de novo se precisar */ }
        }
    }
}
