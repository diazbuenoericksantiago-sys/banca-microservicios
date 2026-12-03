import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

/**
 * Genera un par RSA desechable solo para el entrenamiento CDS de la imagen. Nunca se copia a la imagen final ni
 * se usa para firmar tokens reales.
 */
public class GenerarLlavesCds {

    public static void main(String[] args) throws Exception {
        Path destino = Files.createDirectories(Path.of(args[0]));
        KeyPairGenerator generador = KeyPairGenerator.getInstance("RSA");
        generador.initialize(2048);
        KeyPair llaves = generador.generateKeyPair();
        escribir(destino.resolve("publica.pem"), "PUBLIC KEY", llaves.getPublic().getEncoded());
        escribir(destino.resolve("privada.pem"), "PRIVATE KEY", llaves.getPrivate().getEncoded());
    }

    private static void escribir(Path archivo, String tipo, byte[] der) throws Exception {
        String cuerpo = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der);
        Files.writeString(archivo, "-----BEGIN " + tipo + "-----\n" + cuerpo + "\n-----END " + tipo + "-----\n");
    }
}
