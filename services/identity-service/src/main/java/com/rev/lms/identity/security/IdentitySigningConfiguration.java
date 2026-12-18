package com.rev.lms.identity.security;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration(proxyBeanMethods = false)
public class IdentitySigningConfiguration {
    @Bean
    RSAKey identitySigningKey(@Value("${lms.authentication.private-key-path}") String privatePath,
                              @Value("${lms.authentication.public-key-path}") String publicPath) throws Exception {
        KeyFactory factory = KeyFactory.getInstance("RSA");
        RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
            new X509EncodedKeySpec(readPem(publicPath, "PUBLIC KEY")));
        RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(
            new PKCS8EncodedKeySpec(readPem(privatePath, "PRIVATE KEY")));
        if (!publicKey.getModulus().equals(privateKey.getModulus())) {
            throw new IllegalStateException("Local authentication key files do not match.");
        }
        return new RSAKey.Builder(publicKey).privateKey(privateKey)
            .keyID("local-development").algorithm(JWSAlgorithm.RS256).build();
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey identitySigningKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(identitySigningKey)));
    }

    private static byte[] readPem(String path, String label) throws Exception {
        String contents = Files.readString(Path.of(path))
            .replace("-----BEGIN " + label + "-----", "")
            .replace("-----END " + label + "-----", "")
            .replaceAll("\\s", "");
        return Base64.getDecoder().decode(contents);
    }
}
