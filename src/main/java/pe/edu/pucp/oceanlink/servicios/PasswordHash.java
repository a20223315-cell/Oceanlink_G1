package pe.edu.pucp.oceanlink.servicios;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Base64;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHash {
    private PasswordHash() { }

    public static String sha256(String password) {
        if (password == null) return "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no está disponible", ex);
        }
    }

    public static String crear(String password) {
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        return "pbkdf2$600000$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(derivar(password,salt,600000));
    }
    private static byte[] derivar(String password,byte[] salt,int iteraciones) {
        PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,iteraciones,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        catch(java.security.GeneralSecurityException e){throw new IllegalStateException("No se pudo proteger la contraseña",e);}
        finally{spec.clearPassword();}
    }
    public static boolean coincide(String password, String hashGuardado) {
        if(password==null||password.length()>128||hashGuardado==null)return false;
        if(hashGuardado.startsWith("pbkdf2$")){
            try{String[] partes=hashGuardado.split("\\$");int coste=Integer.parseInt(partes[1]);if(partes.length!=4||coste<600000||coste>1200000)return false;
                return MessageDigest.isEqual(derivar(password,Base64.getDecoder().decode(partes[2]),coste),Base64.getDecoder().decode(partes[3]));
            }catch(IllegalArgumentException|IndexOutOfBoundsException e){return false;}
        }
        return hashGuardado.matches("[a-fA-F0-9]{64}")&&MessageDigest.isEqual(sha256(password).getBytes(StandardCharsets.US_ASCII),hashGuardado.toLowerCase().getBytes(StandardCharsets.US_ASCII));
    }
}
