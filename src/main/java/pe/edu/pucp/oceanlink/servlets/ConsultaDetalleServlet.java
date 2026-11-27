package pe.edu.pucp.oceanlink.servlets;

import pe.edu.pucp.oceanlink.daos.CapacidadDAO;
import pe.edu.pucp.oceanlink.daos.Conexion;
import pe.edu.pucp.oceanlink.daos.DetalleDAO;
import pe.edu.pucp.oceanlink.validaciones.Entrada;
import pe.edu.pucp.oceanlink.presentacion.Etiquetas;
import pe.edu.pucp.oceanlink.daos.MantenimientoDAO;
import pe.edu.pucp.oceanlink.beans.Segmento;
import pe.edu.pucp.oceanlink.daos.SegmentoDAO;
import pe.edu.pucp.oceanlink.beans.Usuario;
import jakarta.servlet.*;import jakarta.servlet.annotation.WebServlet;import jakarta.servlet.http.*;import java.io.IOException;import java.sql.*;import java.math.*;
import java.util.Objects;

@WebServlet("/ConsultaDetalleServlet")
public class ConsultaDetalleServlet extends HttpServlet{
 protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        HttpSession sesion = r.getSession(false);
        s.setHeader("Cache-Control", "no-store");
        s.setHeader("Pragma", "no-cache");
        s.setDateHeader("Expires", 0);
        if (sesion == null || !(sesion.getAttribute("usuarioSesion") instanceof Usuario usuarioAutenticado) || usuarioAutenticado.getId() <= 0) {
            s.sendRedirect(r.getContextPath() + "/LoginServlet");
            return;
        }

  try{long id=Entrada.id(r,"id");Segmento seg=new SegmentoDAO().buscar(id);if(seg==null){s.sendError(404);return;}String role= Objects.toString(r.getSession(false).getAttribute("rolCodigo"),"");String area="SUPERVISOR".equals(role)?"sup":"NETWORK".equals(role)?"no":"cp";r.setAttribute("menu",area);r.setAttribute("rol",area.equals("sup")?"Supervisor":area.equals("no")?"Operador de red":"Planificador de capacidad");r.setAttribute("titulo",area.equals("no")?"Estado del segmento":"Detalle de capacidad");r.setAttribute("etiquetas",Etiquetas.todas());r.setAttribute("registro",seg);r.setAttribute("estacionesDetalle",DetalleDAO.filas("SELECT codigo_estacion,nombre,condicion_operativa,IF(estado=1,'Habilitada','Deshabilitada') FROM estacion WHERE id_estacion=? OR id_estacion=?",seg.getOrigenId(),seg.getDestinoId()));r.setAttribute("incidenciasDetalle",DetalleDAO.filas("SELECT i.id_incidencia,i.codigo_incidencia,i.fase FROM incidencia i JOIN incidencia_segmento x ON x.id_incidencia=i.id_incidencia WHERE x.id_segmento=? AND i.fase NOT IN ('CERRADA','ANULADA') ORDER BY i.id_incidencia DESC",id));
   var servicios=new MantenimientoDAO().afectados(0,id);BigDecimal usada=servicios.stream().map(f->new BigDecimal(f[2])).reduce(BigDecimal.ZERO,BigDecimal::add);BigDecimal ocupada;try(Connection c=Conexion.abrir()){ocupada=CapacidadDAO.ocupada(c,id,0,0);}r.setAttribute("usada",usada.stripTrailingZeros().toPlainString());r.setAttribute("reservada",ocupada.subtract(usada).stripTrailingZeros().toPlainString());r.setAttribute("disponible",seg.getCapacidad().subtract(ocupada).stripTrailingZeros().toPlainString());r.setAttribute("porcentaje",usada.multiply(BigDecimal.valueOf(100)).divide(seg.getCapacidad(),1,RoundingMode.HALF_UP));r.setAttribute("servicios",servicios);r.setAttribute("historial",DetalleDAO.filas("SELECT DATE_FORMAT(fecha,'%d/%m/%Y %H:%i'),capacidad_total_tbps,capacidad_utilizada_tbps,capacidad_reservada_tbps FROM historial_capacidad_segmento WHERE id_segmento=? ORDER BY fecha DESC",id));r.getRequestDispatcher("/WEB-INF/views/capacidadDetalle.jsp").forward(r,s);
  }catch(SQLException|IllegalArgumentException e){log("Error en detalle de capacidad",e);s.sendError(400,"No se pudo consultar el segmento.");}
 }
}
