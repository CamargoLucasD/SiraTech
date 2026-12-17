package jogo;
// Copiado do SIRATECH-SIMULADOR (mesmo campo no jogo e no sistema).

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.time.LocalDate;

/**
 * Estacao — a estação do ano pelo mês de verdade (hemisfério sul, como no Brasil).
 *
 *   Verão     (dez–fev): verde forte; flamboyants vermelhos florindo.
 *   Outono    (mar–mai): folhas douradas e cor de ferrugem; grama amarelando.
 *   Inverno   (jun–ago): seca: campo cor de palha; ipês rosa, roxos e amarelos florindo.
 *   Primavera (set–nov): verde novo e claro; jacarandás roxos e ipês brancos; muita flor.
 *
 * Muda a cor da grama nas imagens prontas (tingir) e escolhe as cores das copas.
 * Para testar outra estação: -Dsiratech.estacao=OUTONO (ou INVERNO, PRIMAVERA, VERAO).
 * Copiado igual no SIRATECH (sistema), pacote jogo.
 */
public enum Estacao {
    VERAO("Verão"), OUTONO("Outono"), INVERNO("Inverno"), PRIMAVERA("Primavera");

    public final String nome;

    Estacao(String nome) { this.nome = nome; }

    private static Estacao forcada;

    /** Estação de hoje (ou a forçada para teste). */
    public static Estacao atual() {
        if (forcada != null) return forcada;
        String p = System.getProperty("siratech.estacao");
        if (p != null) {
            try { return valueOf(p.trim().toUpperCase()); } catch (Exception ignorado) { }
        }
        return doMes(LocalDate.now().getMonthValue());
    }

    /** Só para testes e fotos. */
    public static void forcar(Estacao e) { forcada = e; }

    public static Estacao doMes(int mes) {
        return switch (mes) {
            case 12, 1, 2 -> VERAO;
            case 3, 4, 5 -> OUTONO;
            case 6, 7, 8 -> INVERNO;
            default -> PRIMAVERA;
        };
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Grama: muda só os pixels esverdeados (terra, água, telhados e cercas ficam iguais)
    // ══════════════════════════════════════════════════════════════════════════

    /** Cor da grama nesta estação (o verde original vira esta). */
    public int tingir(int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        int verde = g - Math.max(r, b);
        if (verde <= 2) return rgb;
        double w = Math.min(1, verde / 34.0);
        double nr, ng, nb;
        switch (this) {
            case OUTONO -> { nr = g * 0.98 + 22; ng = g * 0.80 + 10; nb = b * 0.50; w *= 0.60; }
            case INVERNO -> { nr = g * 0.90 + 28; ng = g * 0.84 + 16; nb = b * 0.62 + 14; w *= 0.62; }
            case PRIMAVERA -> { nr = r * 1.02 + 10; ng = g * 1.07 + 8; nb = b * 0.95 + 4; w *= 0.55; }
            default -> { nr = r * 0.86; ng = g * 1.03; nb = b * 0.86; w *= 0.45; }   // verão: verde mais fundo
        }
        int rr = clamp(r + (nr - r) * w), gg = clamp(g + (ng - g) * w), bb = clamp(b + (nb - b) * w);
        return (rgb & 0xff000000) | (rr << 16) | (gg << 8) | bb;
    }

    private static int clamp(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }

    /** Pinta a imagem inteira com as cores da estação (na própria imagem). */
    public void tingir(BufferedImage img) {
        if (img == null) return;
        int t = img.getType();
        if ((t == BufferedImage.TYPE_INT_RGB || t == BufferedImage.TYPE_INT_ARGB)
                && img.getRaster().getDataBuffer() instanceof DataBufferInt db) {
            int[] px = db.getData();
            for (int i = 0; i < px.length; i++) px[i] = tingir(px[i]);
            return;
        }
        int w = img.getWidth(), h = img.getHeight();
        int[] linha = new int[w];
        for (int y = 0; y < h; y++) {
            img.getRGB(0, y, w, 1, linha, 0, w);
            for (int x = 0; x < w; x++) linha[x] = tingir(linha[x]);
            img.setRGB(0, y, w, 1, linha, 0, w);
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Copas das árvores
    // ══════════════════════════════════════════════════════════════════════════

    private static Color[] p(int... v) {
        return new Color[]{new Color(v[0], v[1], v[2]), new Color(v[3], v[4], v[5]), new Color(v[6], v[7], v[8])};
    }

    /** Cores da copa (clara, média, escura) para uma árvore; tipo = 0..99 sorteado. */
    public Color[] paletaCopa(int tipo) {
        switch (this) {
            case OUTONO -> {
                if (tipo < 22) return p(255, 214, 96, 226, 150, 40, 150, 84, 20);       // dourada
                if (tipo < 40) return p(238, 150, 80, 196, 92, 40, 110, 46, 22);        // ferrugem
                if (tipo < 52) return p(214, 196, 96, 156, 140, 52, 92, 84, 30);        // amarelando
                if (tipo < 76) return p(160, 186, 90, 98, 128, 50, 50, 80, 32);         // verde gasto
                return p(124, 176, 80, 60, 118, 48, 26, 70, 32);
            }
            case INVERNO -> {
                if (tipo < 8)  return p(248, 172, 214, 210, 98, 160, 120, 48, 100);     // ipê rosa
                if (tipo < 13) return p(206, 160, 236, 150, 96, 196, 86, 48, 120);      // ipê roxo
                if (tipo < 19) return p(255, 236, 110, 232, 186, 40, 160, 110, 20);     // ipê amarelo
                if (tipo < 45) return p(170, 176, 110, 118, 124, 66, 66, 74, 38);       // seca, verde-acinzentada
                return p(140, 164, 92, 84, 112, 56, 40, 68, 34);
            }
            case PRIMAVERA -> {
                if (tipo < 9)  return p(196, 168, 246, 140, 108, 214, 80, 56, 140);     // jacarandá
                if (tipo < 14) return p(252, 250, 246, 222, 218, 214, 150, 148, 150);   // ipê branco
                if (tipo < 18) return p(250, 186, 220, 214, 110, 170, 120, 50, 110);    // ipê rosa
                if (tipo < 50) return p(170, 222, 110, 92, 162, 64, 40, 104, 42);       // verde novo
                return p(140, 204, 92, 66, 138, 54, 28, 84, 36);
            }
            default -> {
                if (tipo < 7)  return p(255, 150, 96, 226, 70, 40, 130, 30, 20);        // flamboyant
                if (tipo < 11) return p(255, 236, 110, 232, 186, 40, 160, 110, 20);     // ipê amarelo tardio
                if (tipo < 40) return p(150, 206, 96, 70, 140, 56, 30, 84, 40);
                return p(124, 188, 84, 52, 120, 50, 22, 70, 34);
            }
        }
    }

    /** Quantas flores soltas no campo (primavera tem mais, inverno quase nada). */
    public double flores() {
        return switch (this) { case PRIMAVERA -> 1.8; case VERAO -> 1.0; case OUTONO -> 0.5; case INVERNO -> 0.25; };
    }

    /** Como estão as plantações nesta época (0 = terra arada/colhida, 1 = no ponto). */
    public double lavoura() {
        return switch (this) { case VERAO -> 0.85; case OUTONO -> 1.0; case INVERNO -> 0.0; case PRIMAVERA -> 0.35; };
    }
}
