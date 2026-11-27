package pe.edu.pucp.oceanlink.servlets;

import pe.edu.pucp.oceanlink.daos.CapacidadDAO;
import pe.edu.pucp.oceanlink.daos.CatalogoDAO;
import pe.edu.pucp.oceanlink.validaciones.Entrada;
import pe.edu.pucp.oceanlink.presentacion.Etiquetas;
import pe.edu.pucp.oceanlink.beans.Solicitud;
import pe.edu.pucp.oceanlink.daos.SolicitudDAO;
import pe.edu.pucp.oceanlink.presentacion.SolicitudPresentacion;
import pe.edu.pucp.oceanlink.beans.Usuario;
import pe.edu.pucp.oceanlink.daos.UsuarioDAO;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;
@WebServlet("/SolicitudServlet")
public class SolicitudServlet extends HttpServlet {
    private final SolicitudDAO dao=new SolicitudDAO();
    private void preparar(HttpServletRequest r){r.setAttribute("titulo","Solicitudes de capacidad");r.setAttribute("modulo","Solicitud");r.setAttribute("menu","cp");r.setAttribute("rol","Planificador de capacidad");r.setAttribute("etiquetas",Etiquetas.todas());r.setAttribute("estados",List.of("REGISTRADA","EN_EVALUACION","APROBADA","PROVISIONADA","ACTIVA","RECHAZADA","PENDIENTE_CAPACIDAD","CANCELADA","ANULADA"));}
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
                if(dao.contar("","ANULADA")==0)r.setAttribute("estados",List.of("REGISTRADA","EN_EVALUACION","APROBADA","PROVISIONADA","ACTIVA","RECHAZADA","PENDIENTE_CAPACIDAD","CANCELADA"));
                String q=Entrada.texto(r,"q",160,false),estado=pe.edu.pucp.oceanlink.presentacion.FiltroEstadosSolicitud.normalizar(Entrada.texto(r,"estado",240,false));r.setAttribute("estadosSeleccionados","TODAS".equals(estado)?List.of():Arrays.asList(estado.split(",")));int tamano=Entrada.tamano(r),total=dao.contar(q,estado),paginas=Math.max(1,(int)Math.ceil((double)total/tamano)),pagina=Math.min(Entrada.pagina(r),paginas);
                r.setAttribute("lista",dao.listar(q,estado,pagina,tamano,r.getParameter("orden"),r.getParameter("direccion")));r.setAttribute("pagina",pagina);r.setAttribute("paginas",paginas);r.setAttribute("tamano",tamano);r.setAttribute("total",total);r.setAttribute("desde",total==0?0:(pagina-1)*tamano+1);r.setAttribute("hasta",Math.min(pagina*tamano,total));r.setAttribute("q",q);r.setAttribute("estadoFiltro",estado);
                r.getRequestDispatcher("/WEB-INF/views/solicitudLista.jsp").forward(r,s);break;
            case "formCrear":case "editar":case "detalle":
                Solicitud e;if("formCrear".equals(accion)){e=new Solicitud();e.setEstado("REGISTRADA");}else{e=dao.buscar(Entrada.id(r,"id"));if(e==null){s.sendError(404);return;}}
                if("editar".equals(accion)&&!Set.of("REGISTRADA","EN_EVALUACION","PENDIENTE_CAPACIDAD").contains(e.getEstado())){s.sendRedirect(r.getContextPath()+"/SolicitudServlet?action=detalle&id="+e.getId());return;}r.setAttribute("soloLectura","detalle".equals(accion)||Set.of("ANULADA","CANCELADA").contains(e.getEstado()));formulario(r,s,e);break;
            default:s.sendError(400);
        }
    }catch(IllegalArgumentException ex){s.sendError(400,ex.getMessage());}catch(SQLException ex){log("Error consultando Solicitud",ex);r.setAttribute("error","No se pudo consultar la información. Revisa la conexión a la base de datos.");r.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(r,s);}}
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
        if(!Set.of("crear","actualizar","avanzar","borrar").contains(Objects.toString(accion,""))){s.sendError(400);return;}
        long id=0;
        try{
            if(!"crear".equals(accion))id=Entrada.id(r,"id");
            if("borrar".equals(accion))pe.edu.pucp.oceanlink.daos.AnulacionDAO.aplicar("solicitud",id,usuarioAutenticado.getId(),Entrada.texto(r,"motivo",2000,true));
            else if("avanzar".equals(accion)){
                Solicitud e=dao.buscar(id);if(e==null){s.sendError(404);return;}
                if(Objects.equals(e.getEstado(),r.getParameter("estado")))throw new IllegalArgumentException("Selecciona una nueva etapa.");
                e.setEstado(Entrada.opcion(r,"estado","EN_EVALUACION","APROBADA","PROVISIONADA","ACTIVA","RECHAZADA","PENDIENTE_CAPACIDAD"));
                String observacion=Entrada.texto(r,"observacion",2000,Set.of("RECHAZADA","PENDIENTE_CAPACIDAD").contains(e.getEstado()));
                if(!observacion.isBlank())e.setObservacion(observacion);
                dao.guardar(e,Arrays.stream(Objects.toString(e.getRuta(),"").split(",")).filter(parte->!parte.isBlank()).map(Long::valueOf).toList(),Entrada.texto(r,"revision",64,true));
            }
            else{Solicitud e=new Solicitud();e.setId(id);if(id>0){Solicitud anterior=dao.buscar(id);if(anterior==null){s.sendError(404);return;}if(!Set.of("REGISTRADA","EN_EVALUACION","PENDIENTE_CAPACIDAD").contains(anterior.getEstado()))throw new IllegalArgumentException("Los datos solo se pueden editar antes de aprobar la solicitud.");
                if(!anterior.getEstado().equals(r.getParameter("estado")))throw new IllegalArgumentException("Utiliza las acciones del detalle para cambiar de etapa.");e.setCodigo(anterior.getCodigo());}
                e.setClienteId(Entrada.id(r,"clienteId"));e.setOrigenId(Entrada.id(r,"origenId"));e.setDestinoId(Entrada.id(r,"destinoId"));e.setCapacidad(Entrada.decimal(r,"capacidad",10,4,"La capacidad solicitada"));e.setEstado(Entrada.opcion(r,"estado","REGISTRADA","EN_EVALUACION","APROBADA","PROVISIONADA","ACTIVA","RECHAZADA","PENDIENTE_CAPACIDAD","CANCELADA","ANULADA"));e.setObservacion(Entrada.texto(r,"observacion",2000,Set.of("RECHAZADA","PENDIENTE_CAPACIDAD").contains(e.getEstado())));e.setCreadoPor(id == 0 ? usuarioAutenticado.getId() : dao.buscar(id).getCreadoPor());
                dao.guardar(e,Entrada.ruta(r),id>0?Entrada.texto(r,"revision",64,true):null);
            }
            s.sendRedirect(r.getContextPath()+"/SolicitudServlet?"+(id>0?"action=detalle&id="+id+"&":"")+"ok=1&operacion="+accion);
        }catch(SQLException|IllegalArgumentException ex){
            String mensaje=ex instanceof IllegalArgumentException?ex.getMessage():((SQLException)ex).getErrorCode()==1062?"Ya existe un registro con ese correo, documento o código.":((SQLException)ex).getErrorCode()==1451?"No se puede eliminar: existen registros relacionados.":((SQLException)ex).getErrorCode()==1452?"Selecciona valores existentes en los campos relacionados.":"No se pudo guardar la operación. Revisa los datos e inténtalo nuevamente.";
            if(ex instanceof SQLException)log("Error guardando Solicitud",ex);
            r.setAttribute("error",mensaje);
            try{if("borrar".equals(accion)){Solicitud e=dao.buscar(id);if(e==null){s.sendError(404);return;}r.setAttribute("soloLectura",true);formulario(r,s,e);}
                else{Solicitud e=id==0?new Solicitud():dao.buscar(id);if(id==0)e.setEstado("REGISTRADA");if(e==null){s.sendError(404);return;}if("avanzar".equals(accion)){r.setAttribute("soloLectura",true);r.setAttribute("actionDetalle",true);}formulario(r,s,e);}
            }catch(SQLException fatal){throw new ServletException(fatal);}
        }
    }
    private void formulario(HttpServletRequest r,HttpServletResponse s,Solicitud e)throws SQLException,ServletException,IOException{String faseActual=e.getEstado(); if(faseActual==null)faseActual="REGISTRADA";r.setAttribute("permitidos",e.getId()==0?List.of("REGISTRADA") : switch(faseActual){case "REGISTRADA" -> List.of("REGISTRADA","EN_EVALUACION");case "EN_EVALUACION" -> List.of("EN_EVALUACION","APROBADA","RECHAZADA","PENDIENTE_CAPACIDAD");case "APROBADA" -> List.of("APROBADA","PROVISIONADA");case "PENDIENTE_CAPACIDAD" -> List.of("PENDIENTE_CAPACIDAD","EN_EVALUACION");case "PROVISIONADA" -> List.of("PROVISIONADA","ACTIVA");case "ACTIVA" -> List.of("ACTIVA");case "RECHAZADA" -> List.of("RECHAZADA");default -> List.of(faseActual);});if(Set.of("ACTIVA","RECHAZADA","CANCELADA","ANULADA").contains(faseActual))r.setAttribute("soloLectura",true);if(e.getId()==0)e.setCreadoPor(((Usuario)r.getSession(false).getAttribute("usuarioSesion")).getId());Usuario autor=new UsuarioDAO().buscar(e.getCreadoPor());r.setAttribute("autorRegistro",autor==null?"":autor.getNombreOrdenado());r.setAttribute("registro",e);new CatalogoDAO().cargar(r);long origen=e.getOrigenId(),destino=e.getDestinoId();
        try{if(r.getParameter("origenId")!=null){origen=Entrada.id(r,"origenId");destino=Entrada.id(r,"destinoId");}}catch(IllegalArgumentException ignored){}
        var rutas=CapacidadDAO.rutas(origen,destino);if(e.getRuta()!=null&&!rutas.containsKey(e.getRuta()))rutas.put(e.getRuta(),"Ruta registrada");r.setAttribute("rutas",rutas);
if(e.getId()>0)r.setAttribute("servicioVinculado",pe.edu.pucp.oceanlink.daos.DetalleDAO.filas("SELECT codigo_servicio,estado FROM servicio WHERE id_solicitud=?",e.getId()));SolicitudPresentacion.cargar(r,e);r.getRequestDispatcher(Boolean.TRUE.equals(r.getAttribute("soloLectura"))?"/WEB-INF/views/solicitudDetalle.jsp":"/WEB-INF/views/solicitudFormulario.jsp").forward(r,s);}
}
