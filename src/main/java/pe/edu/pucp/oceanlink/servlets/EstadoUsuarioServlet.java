package pe.edu.pucp.oceanlink.servlets;
import pe.edu.pucp.oceanlink.beans.Usuario;
import pe.edu.pucp.oceanlink.daos.*;
import pe.edu.pucp.oceanlink.servicios.*;
import pe.edu.pucp.oceanlink.validaciones.Entrada;
import jakarta.servlet.annotation.WebServlet;import jakarta.servlet.http.*;import java.io.IOException;
@WebServlet("/EstadoUsuarioServlet")
public class EstadoUsuarioServlet extends HttpServlet{
 protected void doPost(HttpServletRequest r,HttpServletResponse s)throws IOException{
  r.setCharacterEncoding("UTF-8");s.setContentType("text/plain;charset=UTF-8");
  HttpSession session=r.getSession(false);if(session==null||!(session.getAttribute("usuarioSesion") instanceof Usuario admin)||!"ADMIN".equals(admin.getRolCodigo())){s.sendError(403);return;}
  if(!SeguridadAcceso.validarCsrf(r)){s.sendError(403,"Recarga la página e intenta nuevamente.");return;}
  boolean ajax="XMLHttpRequest".equals(r.getHeader("X-Requested-With"));
  try{
   long id=Entrada.id(r,"id");int estado=Entrada.estado(r);String mensaje;
   if(estado==0){AnulacionDAO.aplicar("usuario",id,admin.getId(),Entrada.texto(r,"motivo",2000,true));mensaje="Cuenta desactivada. Sus antecedentes se conservan.";}
   else{
    AccesoDAO dao=new AccesoDAO();var entrega=dao.activar(id,admin.getId(),false);mensaje="Cuenta reactivada. Se conserva su contraseña.";
    if(entrega!=null){try{CorreoService.enviarCredenciales(entrega.correo(),entrega.nombre(),entrega.codigo(),entrega.corporativo(),entrega.secreto());dao.confirmarEntrega(entrega.id(),entrega.secreto());mensaje="Cuenta activada y credenciales enviadas al correo personal. Debe cambiar la contraseña al primer ingreso.";}
      catch(Exception mail){log("No se entregaron las credenciales iniciales al usuario "+id,mail);s.setStatus(502);s.getWriter().print("La cuenta se activó, pero no se pudieron enviar las credenciales. Abre su detalle y utiliza Reenviar credenciales. No vuelvas a registrar al usuario.");return;}}
   }
   if(ajax)s.getWriter().print(mensaje);else{session.setAttribute("flashExito",mensaje);s.sendRedirect(r.getContextPath()+"/UsuarioServlet?ok=1");}
  }catch(Exception e){log("No se pudo cambiar el estado de la cuenta",e);s.setStatus(400);s.getWriter().print(e instanceof IllegalArgumentException?e.getMessage():"No se pudo actualizar la cuenta. Revisa los datos.");}
 }
}
