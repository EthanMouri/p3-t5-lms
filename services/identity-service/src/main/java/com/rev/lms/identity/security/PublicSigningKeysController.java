package com.rev.lms.identity.security;

import com.nimbusds.jose.jwk.RSAKey;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublicSigningKeysController {
    private final RSAKey signingKey;

    public PublicSigningKeysController(RSAKey signingKey) {
        this.signingKey = signingKey;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> publicKeys() {
        return Map.of("keys", List.of(signingKey.toPublicJWK().toJSONObject()));
    }
}
