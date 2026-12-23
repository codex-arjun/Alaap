package com.alaap.security;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

@Component
public class ConnectionCodeGenerator {

    // Ambiguous characters (0, O, 1, I, L) intentionally excluded for human readability
    private static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private final SecureRandom random = new SecureRandom();

    public String generateConnectionCode() {
        return "ALP-" + randomSegment(4) + "-" + randomSegment(4);
    }

    public String generateQrToken() {
        return "alaap_qr_" + CryptoUtils.randomTokenBase64Url(32);
    }

    public List<String> generateRecoveryCodes(int count) {
        List<String> codes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            codes.add(randomSegment(4) + "-" + randomSegment(4) + "-" + randomSegment(4));
        }
        return codes;
    }

    private String randomSegment(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
