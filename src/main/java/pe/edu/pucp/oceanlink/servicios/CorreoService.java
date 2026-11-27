package pe.edu.pucp.oceanlink.servicios;



import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;



public final class CorreoService {
    private CorreoService() { }

    public static String contactoSoporte(){String contacto=SeguridadAcceso.soporte();return contacto.isBlank()?"Contacta al administrador mediante el canal de soporte de tu organización.":"Si no reconoces esta operación, escribe a "+contacto+".";}
    private static String urlLogin(){return System.getenv().getOrDefault("APP_LOGIN_URL","http://localhost:8080/oceanlink/LoginServlet");}
    public static void enviarCredenciales(String destinatario,String nombreCompleto,String codigoUsuario,String correoCorporativo,String contrasenaTemporal)throws MessagingException{
        enviar(destinatario,"OceanLink - Cuenta activada y primer acceso","Hola "+nombreCompleto+",\n\nTu cuenta está activada.\nCódigo: "+codigoUsuario+"\nCorreo corporativo: "+correoCorporativo+"\nContraseña temporal: "+contrasenaTemporal+"\n\nIngresa desde: "+urlLogin()+"\nDebes reemplazar la contraseña temporal al primer ingreso.\n\n"+contactoSoporte());
    }
    public static void enviarRecuperacion(String destinatario,String nombre,String token)throws MessagingException{
        String url=urlLogin().replaceFirst("/LoginServlet$", "/AccesoServlet")+"?action=restablecer&token="+token;
        enviar(destinatario,"OceanLink - Recuperación de acceso","Hola "+nombre+",\n\nPara establecer una nueva contraseña, abre este enlace de un solo uso (vence en 15 minutos):\n"+url+"\n\nSi no solicitaste la recuperación, ignora el enlace y avisa a soporte. Este mensaje no activa cuentas inhabilitadas.\n\n"+contactoSoporte());
    }
    public static void enviar(String destinatario,String asunto,String cuerpo)throws MessagingException {
        validarConfiguracion();
        String host = requerido("SMTP_HOST");
        String puerto = System.getenv().getOrDefault("SMTP_PORT", "587");
        String usuario = requerido("SMTP_USER");
        String clave = requerido("SMTP_PASSWORD");
        String remitente = System.getenv().getOrDefault("SMTP_FROM", usuario);


        Properties propiedades = new Properties();
        propiedades.put("mail.smtp.auth", "true");
        propiedades.put("mail.smtp.starttls.enable", "true");
        propiedades.put("mail.smtp.starttls.required", "true");
        propiedades.put("mail.smtp.host", host);
        propiedades.put("mail.smtp.port", puerto);
        propiedades.put("mail.smtp.connectiontimeout", "10000");
        propiedades.put("mail.smtp.timeout", "10000");
        propiedades.put("mail.smtp.writetimeout", "10000");

        Session sesion = Session.getInstance(propiedades, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(usuario, clave);
            }
        });

        MimeMessage mensaje = new MimeMessage(sesion);
        InternetAddress desde=new InternetAddress(remitente,true);
        try{desde.setPersonal(System.getenv().getOrDefault("SMTP_FROM_NAME","Soporte OceanLink"),StandardCharsets.UTF_8.name());}
        catch(java.io.UnsupportedEncodingException e){throw new MessagingException("No se pudo preparar el nombre del remitente",e);}
        mensaje.setFrom(desde);
        mensaje.setRecipients(Message.RecipientType.TO, InternetAddress.parse(destinatario, false));
        mensaje.setSubject(asunto, StandardCharsets.UTF_8.name());
        if(!SeguridadAcceso.soporte().isBlank())mensaje.setReplyTo(InternetAddress.parse(SeguridadAcceso.soporte(),false));

        mensaje.setText(cuerpo, StandardCharsets.UTF_8.name());
        Transport.send(mensaje);
    }

    public static void validarConfiguracion(){
        requerido("SMTP_HOST");requerido("SMTP_USER");requerido("SMTP_PASSWORD");
    }
    private static String requerido(String variable) {
        String valor = System.getenv(variable);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Falta configurar la variable de entorno " + variable + ".");
        }
        return valor.trim();
    }
}
