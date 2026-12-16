package backend;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Guarda senhas de forma segura (PBKDF2-SHA256 com sal aleatório).
 * Formato salvo no banco: pbkdf2$iteracoes$sal$hash
 * Senhas antigas (texto puro) ainda funcionam e são convertidas no próximo login.
 */
public final class Senhas {

    private static final String PREFIXO = "pbkdf2$";
    private static final int ITERACOES = 210_000;
    private static final int TAM_SAL = 16;
    private static final int TAM_HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Senhas() {}

    /** Gera o texto codificado para guardar no banco. */
    public static String codificar(String senha) {
        byte[] sal = new byte[TAM_SAL];
        RANDOM.nextBytes(sal);
        byte[] hash = derivar(senha, sal, ITERACOES);
        Base64.Encoder b64 = Base64.getEncoder();
        return PREFIXO + ITERACOES + "$" + b64.encodeToString(sal) + "$" + b64.encodeToString(hash);
    }

    /** Diz se a senha digitada confere com a guardada (codificada ou antiga em texto puro). */
    public static boolean conferir(String digitada, String guardada) {
        if (digitada == null || guardada == null) return false;
        if (!estaCodificada(guardada)) {
            return MessageDigest.isEqual(digitada.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                                         guardada.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        try {
            String[] p = guardada.split("\\$");
            int iter = Integer.parseInt(p[1]);
            byte[] sal = Base64.getDecoder().decode(p[2]);
            byte[] esperado = Base64.getDecoder().decode(p[3]);
            return MessageDigest.isEqual(esperado, derivar(digitada, sal, iter));
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean estaCodificada(String guardada) {
        return guardada != null && guardada.startsWith(PREFIXO);
    }

    private static byte[] derivar(String senha, byte[] sal, int iter) {
        try {
            PBEKeySpec spec = new PBEKeySpec(senha.toCharArray(), sal, iter, TAM_HASH_BITS);
            try {
                return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            } finally {
                spec.clearPassword();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao codificar senha", e);
        }
    }
}
