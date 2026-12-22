package frontend;

import java.util.prefs.Preferences;
import javax.sound.sampled.*;

/** Preferências deste computador (avisos na tela e som) + o som de aviso. */
final class Preferencias {

    private static final Preferences P = Preferences.userRoot().node("siratech");

    private Preferencias() {}

    static boolean avisosNaTela()          { return P.getBoolean("avisosNaTela", true); }
    static void avisosNaTela(boolean sim)  { P.putBoolean("avisosNaTela", sim); }
    static boolean somAvisos()             { return P.getBoolean("somAvisos", false); }
    static void somAvisos(boolean sim)     { P.putBoolean("somAvisos", sim); }

    // ── Aba SISTEMA da tela CONFIG (valem neste computador) ──────────────────
    static final int BATERIA_PADRAO = 20, TIMEOUT_PADRAO = 30;
    static final int BATERIA_MIN = 5, BATERIA_MAX = 80, TIMEOUT_MIN = 5, TIMEOUT_MAX = 480;
    /** Bateria em % a partir da qual o brinco conta como "bateria baixa". */
    static int limiteBateria() { return Math.max(BATERIA_MIN, Math.min(BATERIA_MAX, P.getInt("limiteBateria", BATERIA_PADRAO))); }
    static void limiteBateria(int pct) { P.putInt("limiteBateria", pct); }
    /** Minutos sem mexer até o sistema sair sozinho. */
    static int timeoutMin() { return Math.max(TIMEOUT_MIN, Math.min(TIMEOUT_MAX, P.getInt("timeoutMin", TIMEOUT_PADRAO))); }
    static void timeoutMin(int min) { P.putInt("timeoutMin", min); }

    /** Toca um "plim-plom" curto de alerta (gerado na hora, sem arquivo de som). */
    static void tocarAlerta() {
        Fundo.executar(() -> {
            try {
                float taxa = 44100f;
                double[][] notas = {{880, 0.11}, {660, 0.16}};
                int total = 0;
                for (double[] n : notas) total += (int) (taxa * n[1]);
                byte[] buf = new byte[total * 2];
                int i = 0;
                for (double[] n : notas) {
                    int len = (int) (taxa * n[1]);
                    for (int k = 0; k < len; k++, i++) {
                        double env = Math.min(1, k / 300.0) * Math.exp(-3.5 * k / (double) len);
                        short v = (short) (Math.sin(2 * Math.PI * n[0] * k / taxa) * env * 9000);
                        buf[i * 2] = (byte) v;
                        buf[i * 2 + 1] = (byte) (v >> 8);
                    }
                }
                AudioFormat fmt = new AudioFormat(taxa, 16, 1, true, false);
                try (SourceDataLine linha = AudioSystem.getSourceDataLine(fmt)) {
                    linha.open(fmt);
                    linha.start();
                    linha.write(buf, 0, buf.length);
                    linha.drain();
                }
            } catch (Exception ignorado) {
                // sem placa de som: segue sem som
            }
        });
    }
}
