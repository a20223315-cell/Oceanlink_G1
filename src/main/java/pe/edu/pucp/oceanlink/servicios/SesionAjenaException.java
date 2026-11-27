package pe.edu.pucp.oceanlink.servicios;

public class SesionAjenaException extends IllegalArgumentException {
 public SesionAjenaException(){super("Hay otra cuenta conectada en este navegador. Abre el enlace en una ventana privada u otro perfil para restablecer la contrasena, sin cerrar la sesion actual.");}
 public static void validar(Long cuentaConectada,long cuentaDelEnlace){
  if(cuentaConectada!=null&&cuentaConectada.longValue()!=cuentaDelEnlace)throw new SesionAjenaException();
 }
}
