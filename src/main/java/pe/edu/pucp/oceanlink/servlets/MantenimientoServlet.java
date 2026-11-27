package pe.edu.pucp.oceanlink.servlets;

import pe.edu.pucp.oceanlink.beans.Mantenimiento;
import pe.edu.pucp.oceanlink.beans.Usuario;
import pe.edu.pucp.oceanlink.daos.CatalogoDAO;
import pe.edu.pucp.oceanlink.daos.MantenimientoDAO;
import pe.edu.pucp.oceanlink.daos.UsuarioDAO;
import pe.edu.pucp.oceanlink.presentacion.Etiquetas;
import pe.edu.pucp.oceanlink.validaciones.Entrada;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

@WebServlet("/MantenimientoServlet")
public class MantenimientoServlet extends HttpServlet {
    private final MantenimientoDAO dao = new MantenimientoDAO();

    private Usuario autenticar(HttpServletRequest r, HttpServletResponse s) throws IOException {
        s.setHeader("Cache-Control", "no-store");
        s.setHeader("Pragma", "no-cache");
        s.setDateHeader("Expires", 0);
        HttpSession sesion = r.getSession(false);
        if (sesion == null || !(sesion.getAttribute("usuarioSesion") instanceof Usuario u) || u.getId() <= 0) {
            s.sendRedirect(r.getContextPath() + "/LoginServlet"); return null;
        }
        return u;
    }

    private void preparar(HttpServletRequest r) {
        boolean supervisor = "SUPERVISOR".equals(r.getSession().getAttribute("rolCodigo"));
        r.setAttribute("titulo", "Gestión de mantenimiento");
        r.setAttribute("modulo", "Mantenimiento");
        r.setAttribute("menu", supervisor ? "sup" : "mc");
        r.setAttribute("vista", "mantenimientos");
        r.setAttribute("puedeGestionar", !supervisor);
        Map<Object,String> etiquetas = Etiquetas.todas();
        etiquetas.put("EN_PROGRESO", "En ejecución");
        r.setAttribute("etiquetas", etiquetas);
        r.setAttribute("estados", List.of("PROGRAMADO", "EN_PROGRESO", "FINALIZADO", "CANCELADO"));
    }

    @Override
    protected void doGet(HttpServletRequest r, HttpServletResponse s) throws ServletException, IOException {
        if (autenticar(r, s) == null) return;
        preparar(r);
        String accion = Objects.toString(r.getParameter("action"), "lista");
        try {
            switch (accion) {
                case "lista" -> listar(r, s);
                case "formCrear" -> {
                    Mantenimiento e = new Mantenimiento(); e.setFase("PROGRAMADO"); formulario(r, s, e);
                }
                case "editar", "detalle" -> {
                    Mantenimiento e = dao.buscar(Entrada.id(r, "id"));
                    if (e == null) { s.sendError(404); return; }
                    if ("editar".equals(accion) && "PROGRAMADO".equals(e.getFase())) formulario(r, s, e);
                    else detalle(r, s, e);
                }
                default -> s.sendError(400);
            }
        } catch (IllegalArgumentException ex) { s.sendError(400, ex.getMessage()); }
        catch (SQLException ex) {
            log("Error consultando mantenimiento", ex);
            s.setStatus(500); r.setAttribute("error", "No se pudo consultar la información. Revisa la conexión a la base de datos.");
            r.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(r, s);
        }
    }

    @Override
    protected void doPost(HttpServletRequest r, HttpServletResponse s) throws ServletException, IOException {
        Usuario usuario = autenticar(r, s);
        if (usuario == null) return;
        r.setCharacterEncoding("UTF-8"); preparar(r);
        String accion = Objects.toString(r.getParameter("action"), "");
        if (!Set.of("crear", "actualizar", "borrar", "iniciar", "actividad", "finalizar").contains(accion)) { s.sendError(400); return; }
        long id = 0;
        try {
            if (!"crear".equals(accion)) id = Entrada.id(r, "id");
            switch (accion) {
                case "crear", "actualizar" -> {
                    Mantenimiento e = leerProgramacion(r, id);
                    if (id == 0) dao.programar(e, usuario.getId()); else dao.reprogramar(e, usuario.getId());
                    id = e.getId();
                }
                case "iniciar" -> dao.iniciar(id, usuario.getId());
                case "actividad" -> dao.registrarActividad(id, Entrada.texto(r, "actividad", 2000, true), usuario.getId());
                case "finalizar" -> dao.finalizar(id, Entrada.texto(r, "resultado", 2000, true), Entrada.texto(r,"condicionFinal",30,true), usuario.getId());
                case "borrar" -> pe.edu.pucp.oceanlink.daos.AnulacionDAO.aplicar("mantenimiento",id,usuario.getId(),Entrada.texto(r,"motivo",2000,true));
                default -> throw new IllegalArgumentException("Operación inválida.");
            }
            s.sendRedirect(r.getContextPath() + "/MantenimientoServlet?" + ("borrar".equals(accion) ? "" : "action=detalle&id=" + id + "&") + "ok=1&operacion="+accion);
        } catch (SQLException | IllegalArgumentException ex) {
            if (ex instanceof SQLException) log("Error guardando mantenimiento", ex);
            s.setStatus(ex instanceof IllegalArgumentException ? 400 : 500);
            r.setAttribute("error", mensaje(ex));
            r.setAttribute("accionPendiente", accion);
            try {
                if ("crear".equals(accion)) {
                    Mantenimiento e = new Mantenimiento(); e.setFase("PROGRAMADO"); formulario(r, s, e);
                } else {
                    Mantenimiento e = dao.buscar(id);
                    if (e == null) { s.sendError(404); return; }
                    if ("actualizar".equals(accion) && "PROGRAMADO".equals(e.getFase())) formulario(r, s, e);
                    else detalle(r, s, e);
                }
            } catch (SQLException fatal) { throw new ServletException(fatal); }
        }
    }

    private String mensaje(Exception ex) {
        if (ex instanceof IllegalArgumentException) return ex.getMessage();
        return switch (((SQLException) ex).getErrorCode()) {
            case 1452 -> "Selecciona una infraestructura y un tipo de mantenimiento existentes.";
            case 1451 -> "No se puede eliminar porque existen registros relacionados.";
            default -> "No se pudo guardar la operación. Revisa los datos e inténtalo nuevamente.";
        };
    }

    private Mantenimiento leerProgramacion(HttpServletRequest r, long id) {
        Mantenimiento e = new Mantenimiento(); e.setId(id);
        if(id>0)e.setRevision(Entrada.revision(r));
        String alcance = Entrada.opcion(r, "alcance", "ESTACION", "SEGMENTO");
        e.setTipoId(Entrada.id(r, "tipoId"));
        e.setEstacionId("ESTACION".equals(alcance) ? Entrada.id(r, "estacionId") : 0);
        e.setSegmentoId("SEGMENTO".equals(alcance) ? Entrada.id(r, "segmentoId") : 0);
        if (("ESTACION".equals(alcance) && Entrada.opcional(r, "segmentoId") != 0) ||
            ("SEGMENTO".equals(alcance) && Entrada.opcional(r, "estacionId") != 0))
            throw new IllegalArgumentException("Selecciona una estación o un segmento, solo uno.");
        e.setInicio(Entrada.fecha(r, "inicio", true));
        e.setFin(Entrada.fecha(r, "fin", true));
        e.setDescripcion(Entrada.texto(r, "descripcion", 2000, true));
        return e;
    }

    private void listar(HttpServletRequest r, HttpServletResponse s) throws SQLException, ServletException, IOException {
        String q = Entrada.texto(r, "q", 160, false), estado = pe.edu.pucp.oceanlink.presentacion.FiltroEstadosOperativos.mantenimientos(Entrada.texto(r,"estado",100,false));
        int tamano = Entrada.tamano(r), total = dao.contar(q, estado);
        int paginas = Math.max(1, (int) Math.ceil((double) total / tamano)), pagina = Math.min(Entrada.pagina(r), paginas);
        r.setAttribute("lista", dao.listar(q, estado, pagina, tamano, r.getParameter("orden"), r.getParameter("direccion")));
        r.setAttribute("pagina", pagina); r.setAttribute("paginas", paginas); r.setAttribute("tamano", tamano);
        r.setAttribute("total", total); r.setAttribute("desde", total == 0 ? 0 : (pagina - 1) * tamano + 1);
        r.setAttribute("hasta", Math.min(pagina * tamano, total)); r.setAttribute("q", q); r.setAttribute("estadoFiltro", estado);
        r.getRequestDispatcher("/WEB-INF/views/mantenimientoLista.jsp").forward(r, s);
    }

    private void autor(HttpServletRequest r, Mantenimiento e) throws SQLException {
        if (e.getId() == 0) e.setCreadoPor(((Usuario) r.getSession().getAttribute("usuarioSesion")).getId());
        Usuario usuario = new UsuarioDAO().buscar(e.getCreadoPor());
        r.setAttribute("autorRegistro", usuario == null ? "" : usuario.getNombreOrdenado());
        r.setAttribute("registro", e);
    }

    private void formulario(HttpServletRequest r, HttpServletResponse s, Mantenimiento e) throws SQLException, ServletException, IOException {
        autor(r, e);
        new CatalogoDAO().cargar(r);r.setAttribute("estaciones",new CatalogoDAO().estacionesActivas());r.setAttribute("segmentos",new CatalogoDAO().segmentosActivos());
        r.getRequestDispatcher("/WEB-INF/views/mantenimientoFormulario.jsp").forward(r, s);
    }

    private void detalle(HttpServletRequest r, HttpServletResponse s, Mantenimiento e) throws SQLException, ServletException, IOException {
        autor(r, e);
        r.setAttribute("bitacora", dao.actividades(e.getId()));
        r.setAttribute("actividadesTecnicas", dao.actividadesTecnicas(e.getId()));
        List<String[]> afectados = pe.edu.pucp.oceanlink.daos.ImpactoHistorico.leer("mantenimiento",e.getId());r.setAttribute("impactoFecha",pe.edu.pucp.oceanlink.daos.ImpactoHistorico.fecha("mantenimiento",e.getId()));if(afectados==null){afectados=dao.afectados(e.getEstacionId(),e.getSegmentoId());r.setAttribute("impactoSinHistoria",true);}
        r.setAttribute("afectados", afectados);
        r.setAttribute("clientesAfectados", afectados.stream().map(f -> f[1]).distinct().count());
        r.getRequestDispatcher("/WEB-INF/views/mantenimientoDetalle.jsp").forward(r, s);
    }
}
