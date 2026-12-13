package com.frontline.frontline_tech.service;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.util.Arrays;
import java.util.Base64;

/** Cifra dos avisos no padrão Web Push (RFC 8291 + RFC 8188), só com o que o Java já traz. */
public final class PushCripto {

    private PushCripto() {}

    public static String base64(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    public static byte[] deBase64(String s) { return Base64.getUrlDecoder().decode(s); }

    public static KeyPair novoPar() throws GeneralSecurityException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return g.generateKeyPair();
    }

    public static KeyPair parDeChaves(String publica, String privada) throws GeneralSecurityException {
        return new KeyPair(chavePublica(deBase64(publica)),
                KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, deBase64(privada)), curva())));
    }

    /** A chave pública como o navegador usa: 0x04 + x + y. */
    public static byte[] publicaCrua(PublicKey chave) {
        ECPoint p = ((ECPublicKey) chave).getW();
        return ByteBuffer.allocate(65).put((byte) 4).put(em32(p.getAffineX())).put(em32(p.getAffineY())).array();
    }

    public static byte[] privadaCrua(PrivateKey chave) { return em32(((ECPrivateKey) chave).getS()); }

    public static byte[] cifrar(byte[] texto, String p256dh, String auth) throws GeneralSecurityException {
        byte[] sal = new byte[16];
        new SecureRandom().nextBytes(sal);
        return cifrar(texto, p256dh, auth, novoPar(), sal);
    }

    public static byte[] cifrar(byte[] texto, String p256dh, String auth, KeyPair daMensagem, byte[] sal) throws GeneralSecurityException {
        byte[] doAparelho = deBase64(p256dh), minha = publicaCrua(daMensagem.getPublic());
        KeyAgreement acordo = KeyAgreement.getInstance("ECDH");
        acordo.init(daMensagem.getPrivate());
        acordo.doPhase(chavePublica(doAparelho), true);

        byte[] info = juntar("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), doAparelho, minha);
        byte[] segredo = hkdf(deBase64(auth), acordo.generateSecret(), info, 32);
        byte[] chave = hkdf(sal, segredo, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = hkdf(sal, segredo, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(chave, "AES"), new GCMParameterSpec(128, nonce));
        byte[] cifrado = aes.doFinal(juntar(texto, new byte[]{2})); // 2 = último pedaço
        return juntar(sal, ByteBuffer.allocate(5).putInt(4096).put((byte) minha.length).array(), minha, cifrado);
    }

    /** O endereço vem do navegador: sem esta lista, daria para fazer o servidor chamar qualquer lugar. */
    public static boolean enderecoConfiavel(String endereco) {
        try {
            URI u = URI.create(String.valueOf(endereco));
            String h = u.getHost();
            return "https".equals(u.getScheme()) && h != null && u.getPort() == -1 && u.getUserInfo() == null
                    && (h.equals("fcm.googleapis.com") || h.endsWith(".push.services.mozilla.com")
                    || h.endsWith(".push.apple.com") || h.endsWith(".notify.windows.com"));
        } catch (IllegalArgumentException e) { return false; }
    }

    private static PublicKey chavePublica(byte[] crua) throws GeneralSecurityException {
        if (crua.length != 65 || crua[0] != 4) throw new InvalidKeyException("Chave pública inválida");
        ECPoint p = new ECPoint(new BigInteger(1, Arrays.copyOfRange(crua, 1, 33)), new BigInteger(1, Arrays.copyOfRange(crua, 33, 65)));
        return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(p, curva()));
    }

    private static ECParameterSpec curva() throws GeneralSecurityException {
        AlgorithmParameters a = AlgorithmParameters.getInstance("EC");
        a.init(new ECGenParameterSpec("secp256r1"));
        return a.getParameterSpec(ECParameterSpec.class);
    }

    // Um bloco só de HMAC basta: nunca pedimos mais de 32 bytes
    private static byte[] hkdf(byte[] sal, byte[] material, byte[] info, int tamanho) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(hmac(sal, material), juntar(info, new byte[]{1})), tamanho);
    }

    private static byte[] hmac(byte[] chave, byte[] dados) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(chave, "HmacSHA256"));
        return m.doFinal(dados);
    }

    private static byte[] em32(BigInteger n) {
        byte[] b = n.toByteArray(), r = new byte[32];
        int usa = Math.min(b.length, 32);
        System.arraycopy(b, b.length - usa, r, 32 - usa, usa);
        return r;
    }

    private static byte[] juntar(byte[]... partes) {
        ByteBuffer b = ByteBuffer.allocate(Arrays.stream(partes).mapToInt(p -> p.length).sum());
        for (byte[] p : partes) b.put(p);
        return b.array();
    }
}
