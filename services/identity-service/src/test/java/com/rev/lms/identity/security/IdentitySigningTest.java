package com.rev.lms.identity.security;

import com.rev.lms.identity.model.*;
import com.rev.lms.identity.service.JwtService;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

class IdentitySigningTest {
    @TempDir Path directory;
    private String pem(String name,String label,byte[] bytes) throws Exception {
        Path file=directory.resolve(name);
        Files.writeString(file,"-----BEGIN "+label+"-----\n"+Base64.getMimeEncoder().encodeToString(bytes)+"\n-----END "+label+"-----\n");
        return file.toString();
    }
    @Test void signsVerifiableTokensAndExposesOnlyPublicKey() throws Exception {
        var generator=KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair=generator.generateKeyPair();
        var configuration=new IdentitySigningConfiguration();
        String privatePath=pem("private.pem","PRIVATE KEY",pair.getPrivate().getEncoded());
        String publicPath=pem("public.pem","PUBLIC KEY",pair.getPublic().getEncoded());
        var key=configuration.identitySigningKey(privatePath,publicPath);
        var user=new User();
        ReflectionTestUtils.setField(user,"userId",31);
        user.setEmail("student@example.com");
        user.setRole(Role.STUDENT);
        var token=SignedJWT.parse(new JwtService(configuration.jwtEncoder(key)).generateAccessToken(user));
        assertTrue(token.verify(new RSASSAVerifier(key.toRSAPublicKey())));
        var claims=token.getJWTClaimsSet();
        assertEquals("31",claims.getSubject());
        assertEquals(List.of("STUDENT"),claims.getStringListClaim("roles"));
        assertEquals(List.of("lms-api"),claims.getAudience());
        assertEquals("student@example.com",claims.getStringClaim("email"));
        assertEquals("http://127.0.0.1:8081",claims.getIssuer());
        assertEquals(7200,Duration.between(claims.getIssueTime().toInstant(),claims.getExpirationTime().toInstant()).toSeconds());
        var published=new PublicSigningKeysController(key).publicKeys();
        var keys=(List<?>)published.get("keys");
        var publicKey=(Map<?,?>)keys.getFirst();
        assertEquals(key.getKeyID(),publicKey.get("kid"));
        assertFalse(publicKey.containsKey("d"));
        assertFalse(publicKey.containsKey("p"));
        String other=pem("other.pem","PUBLIC KEY",generator.generateKeyPair().getPublic().getEncoded());
        assertThrows(IllegalStateException.class,()->configuration.identitySigningKey(privatePath,other));
        var encoder=new SecurityConfiguration().passwordEncoder();
        String hash=encoder.encode("Password123!");
        assertNotEquals("Password123!",hash);
        assertTrue(encoder.matches("Password123!",hash));
        assertFalse(encoder.matches("wrong",hash));
    }
}
