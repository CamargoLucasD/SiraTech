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

    private static final java.util.Set<String> COMUNS = java.util.Set.of(
            "123456", "1234567", "12345678", "123456789", "1234567890", "654321", "000000", "111111",
            "123123", "admin", "admin1", "admin123", "administrador", "senha", "senha1", "senha123",
            "password", "qwerty", "abc123", "siratech", "fazenda", "mudar123");

    /**
     * Diz se uma senha é fácil demais de adivinhar: curta (menos de 6), igual ao login,
     * tudo o mesmo caractere, sequência (123456, 654321) ou das mais usadas (admin, senha...).
     */
    public static boolean fraca(String senha, String login) {
        if (senha == null || senha.length() < 6) return true;
        String s = senha.toLowerCase();
        if (login != null && s.equals(login.toLowerCase())) return true;
        if (COMUNS.contains(s)) return true;
        if (s.chars().distinct().count() == 1) return true;
        boolean sobe = true, desce = true;
        for (int i = 1; i < s.length(); i++) {
            if (s.charAt(i) != s.charAt(i - 1) + 1) sobe = false;
            if (s.charAt(i) != s.charAt(i - 1) - 1) desce = false;
        }
        return sobe || desce;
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
