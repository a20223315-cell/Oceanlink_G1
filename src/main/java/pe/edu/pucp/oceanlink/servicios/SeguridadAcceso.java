package pe.edu.pucp.oceanlink.servicios;

import jakarta.servlet.http.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class SeguridadAcceso {
    private static final SecureRandom RANDOM=new SecureRandom();
    private SeguridadAcceso() { }
    public static String aleatorio(){byte[] b=new byte[32];RANDOM.nextBytes(b);return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    public static String csrf(HttpSession s){synchronized(s){Object value=s.getAttribute("csrfAcceso");if(value==null){value=aleatorio();s.setAttribute("csrfAcceso",value);}return value.toString();}}
    public static boolean validarCsrf(HttpServletRequest r){HttpSession s=r.getSession(false);String token=r.getParameter("csrf");if(token==null)token=r.getHeader("X-CSRF-Token");return s!=null&&token!=null&&MessageDigest.isEqual(csrf(s).getBytes(StandardCharsets.UTF_8),token.getBytes(StandardCharsets.UTF_8));}
    public static void validarClave(String clave,String confirmacion){
        if(clave==null||clave.length()<12||clave.length()>128)throw new IllegalArgumentException("Usa una contraseña de entre 12 y 128 caracteres. Puedes utilizar una frase.");
        if(!clave.equals(confirmacion))throw new IllegalArgumentException("Las contraseñas no coinciden.");
    }
    public static String soporte(){String email=System.getenv().getOrDefault("SUPPORT_EMAIL","").trim();return email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")?email:"";}
}
