package pe.edu.pucp.oceanlink.servlets;

import pe.edu.pucp.oceanlink.daos.CatalogoDAO;
import pe.edu.pucp.oceanlink.beans.Cliente;
import pe.edu.pucp.oceanlink.daos.ClienteDAO;
import pe.edu.pucp.oceanlink.validaciones.Entrada;
import pe.edu.pucp.oceanlink.presentacion.Etiquetas;
import pe.edu.pucp.oceanlink.beans.Usuario;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;
@WebServlet("/ClienteServlet")
public class ClienteServlet extends HttpServlet {
    private final ClienteDAO dao=new ClienteDAO();
    private void preparar(HttpServletRequest r){r.setAttribute("titulo","Clientes empresariales");r.setAttribute("modulo","Cliente");r.setAttribute("menu","cp");r.setAttribute("rol","Planificador de capacidad");r.setAttribute("etiquetas",Etiquetas.todas());r.setAttribute("estados",List.of("1","0"));}
    protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        HttpSession sesion = r.getSession(false);
        s.setHeader("Cache-Control", "no-store");
        s.setHeader("Pragma", "no-cache");
        s.setDateHeader("Expires", 0);
        if (sesion == null || !(sesion.getAttribute("usuarioSesion") instanceof Usuario usuarioAutenticado) || usuarioAutenticado.getId() <= 0) {
            s.sendRedirect(r.getContextPath() + "/LoginServlet");
            return;
        }
        preparar(r);String accion=Objects.toString(r.getParameter("action"),"lista");try{
        switch(accion){
            case "lista":
                String q=Entrada.texto(r,"q",160,false),estado=Entrada.texto(r,"estado",40,false);int tamano=Entrada.tamano(r),total=dao.contar(q,estado),paginas=Math.max(1,(int)Math.ceil((double)total/tamano)),pagina=Math.min(Entrada.pagina(r),paginas);
                r.setAttribute("lista",dao.listar(q,estado,pagina,tamano,r.getParameter("orden"),r.getParameter("direccion")));r.setAttribute("pagina",pagina);r.setAttribute("paginas",paginas);r.setAttribute("tamano",tamano);r.setAttribute("total",total);r.setAttribute("desde",total==0?0:(pagina-1)*tamano+1);r.setAttribute("hasta",Math.min(pagina*tamano,total));r.setAttribute("q",q);r.setAttribute("estadoFiltro",estado);
                r.getRequestDispatcher("/WEB-INF/views/clienteLista.jsp").forward(r,s);break;
            case "formCrear":case "editar":case "detalle":
                Cliente e;if("formCrear".equals(accion)){e=new Cliente();e.setEstado(1);}else{e=dao.buscar(Entrada.id(r,"id"));if(e==null){s.sendError(404);return;}}
                r.setAttribute("soloLectura","detalle".equals(accion));formulario(r,s,e);break;
            default:s.sendError(400);
        }
    }catch(IllegalArgumentException ex){s.sendError(400,ex.getMessage());}catch(SQLException ex){log("Error consultando Cliente",ex);r.setAttribute("error","No se pudo consultar la información. Revisa la conexión a la base de datos.");r.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(r,s);}}
    protected void doPost(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        HttpSession sesion = r.getSession(false);
        s.setHeader("Cache-Control", "no-store");
        s.setHeader("Pragma", "no-cache");
        s.setDateHeader("Expires", 0);
        if (sesion == null || !(sesion.getAttribute("usuarioSesion") instanceof Usuario usuarioAutenticado) || usuarioAutenticado.getId() <= 0) {
            s.sendRedirect(r.getContextPath() + "/LoginServlet");
            return;
        }
        r.setCharacterEncoding("UTF-8");preparar(r);String accion=r.getParameter("action");
        if(!Set.of("crear","actualizar","activar","borrar").contains(Objects.toString(accion,""))){s.sendError(400);return;}
        long id=0;
        try{
            if(!"crear".equals(accion))id=Entrada.id(r,"id");
            if("borrar".equals(accion))pe.edu.pucp.oceanlink.daos.AnulacionDAO.aplicar("cliente",id,usuarioAutenticado.getId(),Entrada.texto(r,"motivo",2000,true));
            else if("activar".equals(accion))dao.activar(id,usuarioAutenticado.getId());
            else{Cliente e=new Cliente();e.setId(id);if(id>0){Cliente anterior=dao.buscar(id);if(anterior==null){s.sendError(404);return;}e.setCodigo(anterior.getCodigo());}
                e.setNombre(Entrada.texto(r,"nombre",180,true));e.setTipoDocumento(Entrada.texto(r,"tipoDocumento",20,true));e.setDocumento(Entrada.texto(r,"documento",40,true));e.setContacto(Entrada.texto(r,"contacto",160,true));e.setCorreo(Entrada.texto(r,"correo",254,true));e.setTelefono(Entrada.texto(r,"telefono",30,true));e.setEstado(1);
                dao.guardar(e);
            }
            s.sendRedirect(r.getContextPath()+"/ClienteServlet?"+(id>0?"action=detalle&id="+id+"&":"")+"ok=1&operacion="+accion);
        }catch(SQLException|IllegalArgumentException ex){
            String mensaje=ex instanceof IllegalArgumentException?ex.getMessage():((SQLException)ex).getErrorCode()==1062?"Ya existe un registro con ese correo, documento o código.":((SQLException)ex).getErrorCode()==1451?"No se puede eliminar: existen registros relacionados.":((SQLException)ex).getErrorCode()==1452?"Selecciona valores existentes en los campos relacionados.":"No se pudo guardar la operación. Revisa los datos e inténtalo nuevamente.";
            if(ex instanceof SQLException)log("Error guardando Cliente",ex);
            r.setAttribute("error",mensaje);
            try{if(Set.of("borrar","activar").contains(accion)){Cliente e=dao.buscar(id);if(e==null){s.sendError(404);return;}r.setAttribute("soloLectura",true);formulario(r,s,e);}
                else{Cliente e=id==0?new Cliente():dao.buscar(id);if(e==null){s.sendError(404);return;}formulario(r,s,e);}
            }catch(SQLException fatal){throw new ServletException(fatal);}
        }
    }
    private void formulario(HttpServletRequest r,HttpServletResponse s,Cliente e)throws SQLException,ServletException,IOException{r.setAttribute("registro",e);if(e.getId()>0&&Boolean.TRUE.equals(r.getAttribute("soloLectura")))r.setAttribute("relaciones",pe.edu.pucp.oceanlink.daos.DetalleDAO.filas("SELECT v.id_servicio,v.codigo_servicio,a.nombre,b.nombre,v.capacidad_contratada_tbps,v.estado FROM servicio v JOIN solicitud_capacidad s ON s.id_solicitud=v.id_solicitud JOIN estacion a ON a.id_estacion=s.id_estacion_origen JOIN estacion b ON b.id_estacion=s.id_estacion_destino WHERE s.id_cliente=? ORDER BY v.id_servicio",e.getId()));new CatalogoDAO().cargar(r);r.getRequestDispatcher(Boolean.TRUE.equals(r.getAttribute("soloLectura"))?"/WEB-INF/views/clienteDetalle.jsp":"/WEB-INF/views/clienteFormulario.jsp").forward(r,s);}
}
