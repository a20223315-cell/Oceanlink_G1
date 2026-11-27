package pe.edu.pucp.oceanlink.servlets;

import pe.edu.pucp.oceanlink.beans.Usuario;
import pe.edu.pucp.oceanlink.daos.*;
import pe.edu.pucp.oceanlink.servicios.*;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

@WebServlet("/AccesoServlet")
public class AccesoServlet extends HttpServlet {
    private final AccesoDAO dao=new AccesoDAO();
    interface Enlaces {
        Long usuarioDelToken(String token)throws java.sql.SQLException;
        AccesoDAO.Entrega restablecer(String token,String clave,Long cuenta)throws java.sql.SQLException;
    }
    private final Enlaces enlaces;
    public AccesoServlet(){this(null);}
    AccesoServlet(Enlaces enlaces){
        this.enlaces=enlaces!=null?enlaces:new Enlaces(){
            public Long usuarioDelToken(String token)throws java.sql.SQLException{return dao.usuarioDelToken(token);}
            public AccesoDAO.Entrega restablecer(String token,String clave,Long cuenta)throws java.sql.SQLException{return dao.restablecer(token,clave,cuenta);}
        };
    }
    private final ThreadPoolExecutor correos=new ThreadPoolExecutor(1,2,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32),r->{Thread t=new Thread(r,"oceanlink-correo-acceso");t.setDaemon(true);return t;},new ThreadPoolExecutor.AbortPolicy());
    private final Map<String,long[]> intentos=new ConcurrentHashMap<>();
    private static final String GENERICO="Si la cuenta corresponde a un usuario habilitado, recibirás instrucciones en su correo personal registrado. Revisa también la carpeta de spam.";
    private boolean permitir(String ip,String accion,int max){
        synchronized(intentos){long now=System.currentTimeMillis();if(intentos.size()>4096)intentos.entrySet().removeIf(e->now-e.getValue()[0]>900000);if(intentos.size()>4096)return false;
            long[] bucket=intentos.computeIfAbsent(accion+":"+ip,k->new long[]{now,0});if(now-bucket[0]>900000){bucket[0]=now;bucket[1]=0;}return ++bucket[1]<=max;}
    }
    private Usuario usuario(HttpServletRequest r){HttpSession s=r.getSession(false);return s!=null&&s.getAttribute("usuarioSesion") instanceof Usuario u?u:null;}
    private void preparar(HttpServletRequest r){r.setAttribute("csrf",SeguridadAcceso.csrf(r.getSession(true)));r.setAttribute("correoSoporte",SeguridadAcceso.soporte());}
    private static boolean ajax(HttpServletRequest r){return "POST".equals(r.getMethod())&&Objects.toString(r.getHeader("Accept"),"").contains("application/json");}
    private static String json(String texto){return Objects.toString(texto,"").replace("\\","\\\\").replace("\"","\\\"").replace("\r","\\r").replace("\n","\\n").replace("\t","\\t");}
    private static void responder(HttpServletResponse s,int status,boolean ok,String message,String redirect)throws IOException{
        s.setStatus(status);s.setContentType("application/json;charset=UTF-8");
        s.getWriter().print("{\"ok\":"+ok+",\"message\":\""+json(message)+"\""+(redirect==null?"":",\"redirect\":\""+json(redirect)+"\"")+"}");
    }
    private void conflicto(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        if(ajax(r)){responder(s,409,false,new SesionAjenaException().getMessage(),null);return;}
        preparar(r);r.setAttribute("modoAcceso","conflicto");r.getRequestDispatcher("/WEB-INF/views/acceso.jsp").forward(r,s);
    }
    private void comprobarSesionDelEnlace(HttpServletRequest r)throws java.sql.SQLException{
        Usuario actual=usuario(r);if(actual==null)return;Long destino=enlaces.usuarioDelToken(r.getParameter("token"));if(destino!=null)SesionAjenaException.validar(actual.getId(),destino);
    }
    private void mostrar(HttpServletRequest r,HttpServletResponse s,String modo)throws ServletException,IOException{
        if(ajax(r)){boolean ok=r.getAttribute("errorAcceso")==null;responder(s,ok?200:400,ok,Objects.toString(r.getAttribute(ok?"mensajeAcceso":"errorAcceso"),""),null);return;}
        preparar(r);if("cambiar".equals(modo)&&usuario(r)!=null)r.setAttribute("primerAcceso",usuario(r).isRequiereCambio());r.setAttribute("modoAcceso",modo);r.getRequestDispatcher("/WEB-INF/views/acceso.jsp").forward(r,s);
    }
    @Override protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        s.setHeader("Referrer-Policy","no-referrer");String action=Objects.toString(r.getParameter("action"),"recuperar");
        try{
            if(action.equals("cambiar")){
                if(usuario(r)==null){s.sendRedirect(r.getContextPath()+"/LoginServlet");return;}
                r.setAttribute("primerAcceso",usuario(r).isRequiereCambio());mostrar(r,s,"cambiar");
            }else if(action.equals("restablecer")){
                comprobarSesionDelEnlace(r);
                if(!permitir(r.getRemoteAddr(),"validar-enlace",60)){s.sendError(429,"Demasiados intentos. Inténtalo nuevamente más tarde.");return;}
                if(enlaces.usuarioDelToken(r.getParameter("token"))==null){r.setAttribute("errorAcceso","El enlace ya fue utilizado, venció o no es válido. Solicita uno nuevo.");mostrar(r,s,"recuperar");return;}
                mostrar(r,s,"restablecer");
            }else mostrar(r,s,"recuperar");
        }catch(SesionAjenaException e){conflicto(r,s);}catch(java.sql.SQLException e){log("No se pudo validar el enlace de acceso",e);s.sendError(503,"El servicio de acceso no está disponible. Inténtalo nuevamente.");}
    }
    private void notificar(AccesoDAO.Entrega d,String asunto,String cuerpo){
        try{correos.execute(()->{try{CorreoService.enviar(d.correo(),asunto,"Hola "+d.nombre()+",\n\n"+cuerpo+"\n\n"+CorreoService.contactoSoporte());}catch(Exception e){log("No se pudo enviar una notificación de acceso al usuario "+d.id(),e);}});}catch(RejectedExecutionException e){log("La cola de notificaciones está ocupada",e);}
    }
    @Override protected void doPost(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        r.setCharacterEncoding("UTF-8");s.setHeader("Referrer-Policy","no-referrer");
        String action=Objects.toString(r.getParameter("action"),"recuperar");
        if(!SeguridadAcceso.validarCsrf(r)){if(ajax(r))responder(s,403,false,"La solicitud venció. Recarga la página.",null);else s.sendError(403,"La solicitud venció. Recarga la página.");return;}
        try{
            if(action.equals("recuperar")){
                String identifier=Objects.toString(r.getParameter("identificador"),"").trim();
                if(identifier.length()>0&&identifier.length()<=254&&permitir(r.getRemoteAddr(),"recuperar",5)){
                    try{correos.execute(()->{try{var d=dao.recuperar(identifier,null,false,null);if(d!=null)CorreoService.enviarRecuperacion(d.correo(),d.nombre(),d.secreto());}catch(Exception e){log("No se pudo procesar la solicitud de recuperación",e);}});}catch(RejectedExecutionException ignored){ }
                }
                r.setAttribute("mensajeAcceso",GENERICO);mostrar(r,s,"recuperar");return;
            }
            if(Set.of("reenviar","asistida").contains(action)){
                Usuario admin=usuario(r);if(admin==null||!"ADMIN".equals(admin.getRolCodigo())||admin.isRequiereCambio()){s.sendError(403);return;}
                long id=Long.parseLong(Objects.toString(r.getParameter("id"),"0"));
                if(id<=0||!permitir(r.getRemoteAddr(),"asistida",10))throw new IllegalArgumentException("Espera unos minutos antes de solicitar más envíos.");
                CorreoService.validarConfiguracion();
                AccesoDAO.Entrega d;
                if(action.equals("reenviar")){
                    d=dao.activar(id,admin.getId(),true);CorreoService.enviarCredenciales(d.correo(),d.nombre(),d.codigo(),d.corporativo(),d.secreto());dao.confirmarEntrega(d.id(),d.secreto());
                }else{
                    if(!"1".equals(r.getParameter("identidadVerificada")))throw new IllegalArgumentException("Verifica la identidad por un canal previamente conocido antes de continuar.");
                    Usuario target=new UsuarioDAO().buscar(id);if(target==null)throw new IllegalArgumentException("El usuario no existe.");
                    if(target.getId()==admin.getId())throw new IllegalArgumentException("Solicita a otro administrador la recuperación asistida de tu cuenta.");
                    d=dao.recuperar(target.getCodigo(),admin.getId(),true,r.getParameter("motivo"));
                    if(d==null)throw new IllegalArgumentException("No se pudo emitir el enlace. Verifica el correo registrado y espera un minuto entre solicitudes.");
                    CorreoService.enviarRecuperacion(d.correo(),d.nombre(),d.secreto());
                }
                r.getSession().setAttribute("flashExito",action.equals("asistida")?"Recuperación enviada. La cuenta permanece inactiva hasta la revisión y reactivación administrativa.":"Credenciales de primer acceso enviadas correctamente.");
                s.sendRedirect(r.getContextPath()+"/UsuarioServlet?action=detalle&ok=1&id="+id);return;
            }
            if(!Set.of("cambiar","restablecer").contains(action)){s.sendError(400);return;}
            if(!permitir(r.getRemoteAddr(),action,10))throw new IllegalArgumentException("Demasiados intentos. Espera 15 minutos.");
            if(action.equals("restablecer"))comprobarSesionDelEnlace(r);
            String clave=r.getParameter("nueva");SeguridadAcceso.validarClave(clave,r.getParameter("confirmacion"));AccesoDAO.Entrega d;
            if(action.equals("cambiar")){
                Usuario u=usuario(r);if(u==null){s.sendRedirect(r.getContextPath()+"/LoginServlet");return;}
                d=dao.cambiar(u.getId(),u.getVersionSesion(),r.getParameter("actual"),clave);
            }else {Usuario actual=usuario(r);d=enlaces.restablecer(r.getParameter("token"),clave,actual==null?null:actual.getId());}
            notificar(d,"OceanLink - Contraseña actualizada","La contraseña de tu cuenta "+d.codigo()+" se cambió correctamente. Si no realizaste este cambio, comunícate inmediatamente con soporte.");
            HttpSession old=r.getSession(false);Usuario conectadaAlFinal=usuario(r);if(old!=null&&(conectadaAlFinal==null||conectadaAlFinal.getId()==d.id()))old.invalidate();
            r.getSession(true).setAttribute("mensajeLogin","Contraseña actualizada. Inicia sesión con tu nueva contraseña. Si tu cuenta está inactiva, el administrador debe reactivarla.");
            r.getSession().setAttribute("tipoMensajeLogin","exito");
            if(ajax(r))responder(s,200,true,"Contraseña actualizada.",r.getContextPath()+"/LoginServlet");else s.sendRedirect(r.getContextPath()+"/LoginServlet");
        }catch(SesionAjenaException e){conflicto(r,s);}catch(IllegalArgumentException e){
            r.setAttribute("errorAcceso",e.getMessage());if(action.equals("asistida")||action.equals("reenviar")){r.getSession().setAttribute("flashError",e.getMessage());s.sendRedirect(r.getContextPath()+"/UsuarioServlet?action=detalle&id="+Objects.toString(r.getParameter("id"),"0"));return;}mostrar(r,s,action.equals("cambiar")?"cambiar":action.equals("restablecer")?"restablecer":"recuperar");
        }catch(Exception e){
            log("No se pudo completar la operación de acceso",e);
            if(action.equals("asistida")||action.equals("reenviar")){r.getSession().setAttribute("flashError","No se pudo completar el envío. La cuenta y sus antecedentes se conservan; revisa el estado y reintenta.");s.sendRedirect(r.getContextPath()+"/UsuarioServlet?action=detalle&id="+Objects.toString(r.getParameter("id"),"0"));return;}
            r.setAttribute("errorAcceso","No se pudo completar la operación. Inténtalo nuevamente.");mostrar(r,s,action.equals("cambiar")?"cambiar":"recuperar");
        }
    }
    @Override public void destroy(){correos.shutdownNow();}
}
