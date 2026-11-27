package pe.edu.pucp.oceanlink.servlets;

import pe.edu.pucp.oceanlink.daos.CatalogoDAO;
import pe.edu.pucp.oceanlink.validaciones.Entrada;
import pe.edu.pucp.oceanlink.presentacion.Etiquetas;
import pe.edu.pucp.oceanlink.beans.Incidencia;
import pe.edu.pucp.oceanlink.daos.IncidenciaDAO;
import pe.edu.pucp.oceanlink.beans.Usuario;
import pe.edu.pucp.oceanlink.daos.UsuarioDAO;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;
@WebServlet("/IncidenciaServlet")
public class IncidenciaServlet extends HttpServlet {
    private final IncidenciaDAO dao=new IncidenciaDAO();
    private void preparar(HttpServletRequest r){r.setAttribute("titulo","Gestión de incidencias");r.setAttribute("modulo","Incidencia");r.setAttribute("menu","no");r.setAttribute("rol","Operador de red");r.setAttribute("etiquetas",Etiquetas.todas());r.setAttribute("estados",List.of("DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA","CERRADA","ANULADA"));}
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
                String q=Entrada.texto(r,"q",160,false),estado=pe.edu.pucp.oceanlink.presentacion.FiltroEstadosOperativos.incidencias(Entrada.texto(r,"estado",180,false));int tamano=Entrada.tamano(r),total=dao.contar(q,estado),paginas=Math.max(1,(int)Math.ceil((double)total/tamano)),pagina=Math.min(Entrada.pagina(r),paginas);
                r.setAttribute("lista",dao.listar(q,estado,pagina,tamano,r.getParameter("orden"),r.getParameter("direccion")));r.setAttribute("pagina",pagina);r.setAttribute("paginas",paginas);r.setAttribute("tamano",tamano);r.setAttribute("total",total);r.setAttribute("desde",total==0?0:(pagina-1)*tamano+1);r.setAttribute("hasta",Math.min(pagina*tamano,total));r.setAttribute("q",q);r.setAttribute("estadoFiltro",estado);
                r.getRequestDispatcher("/WEB-INF/views/incidenciaLista.jsp").forward(r,s);break;
            case "formCrear":case "editar":case "detalle":
                Incidencia e;if("formCrear".equals(accion)){e=new Incidencia();e.setFase("DETECTADA");e.setSeveridad("MEDIA");e.setDeteccion(java.time.LocalDateTime.now(java.time.ZoneId.of("America/Lima")).withSecond(0).withNano(0));}else{e=dao.buscar(Entrada.id(r,"id"));if(e==null){s.sendError(404);return;}}
                r.setAttribute("soloLectura","detalle".equals(accion)||Set.of("ANULADA","CANCELADA").contains(e.getFase()));formulario(r,s,e);break;
            default:s.sendError(400);
        }
    }catch(IllegalArgumentException ex){s.sendError(400,ex.getMessage());}catch(SQLException ex){log("Error consultando Incidencia",ex);r.setAttribute("error","No se pudo consultar la información. Revisa la conexión a la base de datos.");r.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(r,s);}}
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
        if(!Set.of("crear","actualizar","borrar","atender","severidad","reprogramar").contains(Objects.toString(accion,""))){s.sendError(400);return;}
        long id=0;
        try{
            if(!"crear".equals(accion))id=Entrada.id(r,"id");
            if("borrar".equals(accion))pe.edu.pucp.oceanlink.daos.AnulacionDAO.aplicar("incidencia",id,usuarioAutenticado.getId(),Entrada.texto(r,"motivo",2000,true));
            else if("reprogramar".equals(accion)){Incidencia e=dao.buscar(id);if(e==null){s.sendError(404);return;}if(!"REPARACION_PROGRAMADA".equals(e.getFase()))throw new IllegalArgumentException("Solo puedes reprogramar una reparacion pendiente de inicio.");e.setRevision(Entrada.revision(r));e.setInicioReparacionPrevisto("ahora".equals(r.getParameter("modoProgramacion"))?java.time.LocalDateTime.now(java.time.ZoneId.of("America/Lima")):Entrada.fecha(r,"inicioPrevisto",true));dao.guardar(e,Arrays.stream(e.getRuta().split(",")).map(Long::valueOf).toList(),Entrada.texto(r,"motivo",1000,true),usuarioAutenticado.getId(),e.getFase());}else if("severidad".equals(accion)){Incidencia e=dao.buscar(id);if(e==null){s.sendError(404);return;}String fase=e.getFase();e.setRevision(Entrada.revision(r));e.setSeveridad(Entrada.opcion(r,"severidad","BAJA","MEDIA","ALTA","CRITICA"));dao.guardar(e,Arrays.stream(e.getRuta().split(",")).map(Long::valueOf).toList(),Entrada.texto(r,"motivo",1500,true),usuarioAutenticado.getId(),fase);}else if("atender".equals(accion)) {
                Incidencia e=dao.buscar(id);if(e==null){s.sendError(404);return;}
                String esperada=Entrada.texto(r,"faseActual",40,true);
                if(!esperada.equals(e.getFase()))throw new IllegalArgumentException("La incidencia cambio de estado. Recargue el detalle.");
                String destino=Entrada.opcion(r,"destino","DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA","CERRADA");
                e.setFase(destino);e.setRevision(Entrada.revision(r));
                String nota=Entrada.texto(r,"observacion",1000,!"CERRADA".equals(destino));if("RESTAURADA".equals(destino)&&!esperada.equals(destino))e.setRestauracion(java.time.LocalDateTime.now(java.time.ZoneId.of("America/Lima")));
                if("REPARACION_PROGRAMADA".equals(destino)&&!esperada.equals(destino))e.setInicioReparacionPrevisto("ahora".equals(r.getParameter("modoProgramacion"))?java.time.LocalDateTime.now(java.time.ZoneId.of("America/Lima")):Entrada.fecha(r,"inicioPrevisto",true));
                if("EN_REPARACION".equals(destino)&&!esperada.equals(destino))e.setMotivoInicio(Entrada.texto(r,"motivoInicio",500,e.isInicioAnticipado()));
                if("CERRADA".equals(destino)){e.setCierre(java.time.LocalDateTime.now(java.time.ZoneId.of("America/Lima")));e.setResultado(Entrada.texto(r,"resultado",1500,true));nota="Cierre: "+e.getResultado()+(nota.isBlank()?"":". Observaciones: "+nota);}
                List<Long> segmentos=Arrays.stream(e.getRuta().split(",")).map(Long::valueOf).toList();
                Map<Long,String> condiciones=new LinkedHashMap<>();
                boolean evaluar=Set.of("EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION").contains(esperada)&&!"CERRADA".equals(destino)||"EN_ANALISIS".equals(destino);
                if(evaluar){for(long segmento:segmentos){String campo="condicion_"+segmento;condiciones.put(segmento,Entrada.opcion(r,campo,"CONSERVAR","OPERATIVO","DEGRADADO","FUERA_SERVICIO"));}}
                dao.guardar(e,segmentos,nota,usuarioAutenticado.getId(),esperada,condiciones);
            }
            else{Incidencia e=new Incidencia();e.setId(id);if(id>0){Incidencia anterior=dao.buscar(id);if(anterior==null){s.sendError(404);return;}e.setCodigo(anterior.getCodigo());e.setInicioReparacionPrevisto(anterior.getInicioReparacionPrevisto());e.setInicioReparacionReal(anterior.getInicioReparacionReal());}
                if(id>0)e.setRevision(Entrada.revision(r));e.setSeveridad(Entrada.opcion(r,"severidad","BAJA","MEDIA","ALTA","CRITICA"));e.setFase(id==0?"DETECTADA":dao.buscar(id).getFase());e.setDeteccion(id==0?Entrada.fecha(r,"deteccion",true):dao.buscar(id).getDeteccion());e.setRestauracion(id==0?null:dao.buscar(id).getRestauracion());e.setCierre(id==0?null:dao.buscar(id).getCierre());e.setDescripcion(Entrada.texto(r,"descripcion",2000,true));e.setResultado(id==0?"":dao.buscar(id).getResultado());e.setCreadoPor(id == 0 ? usuarioAutenticado.getId() : dao.buscar(id).getCreadoPor());
                dao.guardar(e,Entrada.ids(r,"segmentos"),Entrada.texto(r,"observacion",2000,false),usuarioAutenticado.getId(),id==0?null:e.getFase());
            }
            s.sendRedirect(r.getContextPath()+"/IncidenciaServlet?"+(Set.of("atender","severidad","reprogramar").contains(accion)?"action=detalle&id="+id+"&":"")+"ok=1&operacion="+accion);
        }catch(SQLException|IllegalArgumentException ex){
            String mensaje=ex instanceof IllegalArgumentException?ex.getMessage():((SQLException)ex).getErrorCode()==1062?"Ya existe un registro con ese correo, documento o código.":((SQLException)ex).getErrorCode()==1451?"No se puede eliminar: existen registros relacionados.":((SQLException)ex).getErrorCode()==1452?"Selecciona valores existentes en los campos relacionados.":"No se pudo guardar la operación. Revisa los datos e inténtalo nuevamente.";
            if(ex instanceof SQLException)log("Error guardando Incidencia",ex);
            r.setAttribute("error",mensaje);
            try{if("borrar".equals(accion)){r.setAttribute("lista",dao.listar("","",1,10));r.setAttribute("pagina",1);r.setAttribute("paginas",Math.max(1,(int)Math.ceil(dao.contar("","")/10.0)));r.setAttribute("tamano",10);r.setAttribute("total",dao.contar("",""));r.setAttribute("desde",dao.contar("","")==0?0:1);r.setAttribute("hasta",Math.min(10,dao.contar("","")));r.setAttribute("q","");r.setAttribute("estadoFiltro","");r.getRequestDispatcher("/WEB-INF/views/incidenciaLista.jsp").forward(r,s);}
                else{Incidencia e=id==0?new Incidencia():dao.buscar(id);if(e==null){s.sendError(404);return;}r.setAttribute("soloLectura",Set.of("atender","severidad","reprogramar").contains(accion));formulario(r,s,e);}
            }catch(SQLException fatal){throw new ServletException(fatal);}
        }
    }
    private void formulario(HttpServletRequest r,HttpServletResponse s,Incidencia e)throws SQLException,ServletException,IOException{String faseActual=e.getFase(); if(faseActual==null)faseActual="DETECTADA";r.setAttribute("permitidos",e.getId()==0?List.of("DETECTADA") : switch(faseActual){case "DETECTADA" -> List.of("DETECTADA","EN_ANALISIS");case "EN_ANALISIS" -> List.of("EN_ANALISIS","REPARACION_PROGRAMADA");case "REPARACION_PROGRAMADA" -> List.of("REPARACION_PROGRAMADA","EN_REPARACION");case "EN_REPARACION" -> List.of("EN_REPARACION","RESTAURADA");case "RESTAURADA" -> List.of("RESTAURADA","CERRADA");case "CERRADA" -> List.of("CERRADA");default -> List.of(faseActual);});if(e.getId()>0&&!"DETECTADA".equals(faseActual))r.setAttribute("soloLectura",true);if(e.getId()==0)e.setCreadoPor(((Usuario)r.getSession(false).getAttribute("usuarioSesion")).getId());Usuario autor=new UsuarioDAO().buscar(e.getCreadoPor());r.setAttribute("autorRegistro",autor==null?"":autor.getNombreOrdenado());r.setAttribute("registro",e);new CatalogoDAO().cargar(r);if(e.getId()>0){r.setAttribute("bitacora",dao.observaciones(e.getId()));r.setAttribute("ediciones",pe.edu.pucp.oceanlink.presentacion.CambiosIncidencia.visibles(pe.edu.pucp.oceanlink.daos.DetalleDAO.filas("SELECT DATE_FORMAT(a.fecha,'%d/%m/%Y %H:%i'),u.nombre_completo,a.anterior,a.nuevo FROM incidencia_edicion a JOIN usuario u ON u.id_usuario=a.autor WHERE a.id_incidencia=? ORDER BY a.id_edicion",e.getId()),pe.edu.pucp.oceanlink.daos.DetalleDAO.filas("SELECT id_segmento,codigo_segmento FROM segmento")));var afectados=pe.edu.pucp.oceanlink.daos.ImpactoHistorico.leer("incidencia",e.getId());r.setAttribute("impactoFecha",pe.edu.pucp.oceanlink.daos.ImpactoHistorico.fecha("incidencia",e.getId()));if(afectados==null){afectados=dao.afectados(e.getId());r.setAttribute("impactoSinHistoria",true);}r.setAttribute("afectados",afectados);r.setAttribute("clientesAfectados",afectados.stream().map(f->f[1]).distinct().count());r.setAttribute("segmentosDetalle",dao.segmentosDetalle(e.getId()));}List<String> flujo=List.of("DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA","CERRADA");
        int indice=flujo.indexOf(faseActual);r.setAttribute("flujo",flujo);r.setAttribute("indiceFase",indice);
        r.setAttribute("siguienteFase",indice>=0&&indice<5?flujo.get(indice+1):"");
        r.setAttribute("puedeAtender","NETWORK".equals(((Usuario)r.getSession(false).getAttribute("usuarioSesion")).getRolCodigo())&&indice>=0&&indice<5);
        r.getRequestDispatcher(Boolean.TRUE.equals(r.getAttribute("soloLectura"))?"/WEB-INF/views/incidenciaDetalle.jsp":"/WEB-INF/views/incidenciaFormulario.jsp").forward(r,s);}
}
