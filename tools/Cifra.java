import javax.crypto.*;
import javax.crypto.spec.*;
import java.nio.file.*;
import java.security.SecureRandom;

/** Uso: java tools/Cifra.java <foto> app/src/main/assets/regalo.bin <parola> */
public class Cifra {
    public static void main(String[] args) throws Exception {
        byte[] salt = new byte[16], iv = new byte[12];
        SecureRandom r = new SecureRandom();
        r.nextBytes(salt);
        r.nextBytes(iv);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(new PBEKeySpec(args[2].toCharArray(), salt, 200_000, 256)).getEncoded();
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        byte[] data = c.doFinal(Files.readAllBytes(Path.of(args[0])));
        try (var out = Files.newOutputStream(Path.of(args[1]))) {
            out.write(salt);
            out.write(iv);
            out.write(data);
        }
    }
}
