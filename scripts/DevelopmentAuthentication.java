import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Set;

/** Generates a separate local RSA key pair and short-lived synthetic verification JWTs.
 * Never use this utility as application login or deploy the generated local keys. */
public class DevelopmentAuthentication {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) throw new IllegalArgumentException("Usage: generate <key-directory> or token <key-directory> <role>");
        Path directory = Path.of(args[1]);
        Path privatePath = directory.resolve("identity-private.pem");
        Path publicPath = directory.resolve("identity-public.pem");
        if ("generate".equals(args[0])) {
            Files.createDirectories(directory);
            if (Files.exists(privatePath) || Files.exists(publicPath)) {
                if (!Files.isRegularFile(privatePath) || !Files.isRegularFile(publicPath))
                    throw new IllegalStateException("Incomplete local signing key pair; preserve or restore the existing keys before continuing.");
                System.out.println("Existing local authentication keys preserved.");
                return;
            }
            try {
                Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------"));
                Files.createFile(privatePath, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            } catch (UnsupportedOperationException exception) {
                Files.createFile(privatePath);
            }
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keys = generator.generateKeyPair();
            Files.writeString(privatePath, pem("PRIVATE KEY", keys.getPrivate().getEncoded()));
            Files.writeString(publicPath, pem("PUBLIC KEY", keys.getPublic().getEncoded()), StandardOpenOption.CREATE_NEW);
            System.out.println("Generated local authentication key pair (not committed).");
        } else if ("token".equals(args[0]) && args.length == 3 && Set.of("STUDENT", "TEACHER", "ADMIN").contains(args[2])) {
            byte[] privateBytes = Base64.getMimeDecoder().decode(Files.readString(privatePath)
                .replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", ""));
            var privateKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(privateBytes));
            long now = Instant.now().getEpochSecond();
            String header = "{\"alg\":\"RS256\",\"typ\":\"JWT\",\"kid\":\"local-development\"}";
            String payload = "{\"iss\":\"http://127.0.0.1:8081\",\"aud\":[\"lms-api\"],"
                + "\"sub\":\"development-verification-only\",\"email\":\"verification@example.invalid\","
                + "\"roles\":[\"" + args[2] + "\"],\"iat\":" + now + ",\"exp\":" + (now + 300) + "}";
            String body = base64Url(header.getBytes(StandardCharsets.UTF_8)) + "." + base64Url(payload.getBytes(StandardCharsets.UTF_8));
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(body.getBytes(StandardCharsets.UTF_8));
            System.out.println(body + "." + base64Url(signature.sign()));
        } else {
            throw new IllegalArgumentException("Unsupported local authentication utility command.");
        }
    }

    private static String pem(String label, byte[] encoded) {
        return "-----BEGIN " + label + "-----\n" +
            Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded) +
            "\n-----END " + label + "-----\n";
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
