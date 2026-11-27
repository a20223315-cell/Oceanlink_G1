package pe.edu.pucp.oceanlink.presentacion;
import jakarta.servlet.http.HttpServletRequest;
import pe.edu.pucp.oceanlink.daos.DetalleDAO;
import java.sql.SQLException;

public final class ResumenAdministrativo {
 private ResumenAdministrativo(){}
 public static void cargar(HttpServletRequest r)throws SQLException{
  r.setAttribute("titulo","Resumen administrativo");
  r.setAttribute("usuariosResumen",DetalleDAO.filas("SELECT COUNT(*),COALESCE(SUM(estado=1),0),COALESCE(SUM(estado=0 AND fecha_primera_activacion IS NOT NULL),0),COALESCE(SUM(estado=0 AND fecha_primera_activacion IS NULL),0) FROM usuario").get(0));
  r.setAttribute("estacionesResumen",DetalleDAO.filas("SELECT COUNT(*),COALESCE(SUM(estado=1),0),COALESCE(SUM(estado=0),0) FROM estacion").get(0));
  r.setAttribute("segmentosResumen",DetalleDAO.filas("SELECT COUNT(*),COALESCE(SUM(estado=1),0),COALESCE(SUM(estado=0),0) FROM segmento").get(0));
  r.setAttribute("usuariosPorRol",DetalleDAO.filas("SELECT ro.nombre,COALESCE(SUM(u.estado=1),0),COALESCE(SUM(u.estado=0 AND u.fecha_primera_activacion IS NOT NULL),0),COALESCE(SUM(u.estado=0 AND u.fecha_primera_activacion IS NULL),0),COUNT(u.id_usuario) FROM rol ro LEFT JOIN usuario u ON u.id_rol=ro.id_rol GROUP BY ro.id_rol,ro.nombre ORDER BY ro.id_rol"));
  r.setAttribute("estacionesPorPais",DetalleDAO.filas("SELECT p.nombre,COALESCE(SUM(e.estado=1),0),COALESCE(SUM(e.estado=0),0),COUNT(e.id_estacion) FROM pais p JOIN estacion e ON e.id_pais=p.id_pais GROUP BY p.id_pais,p.nombre ORDER BY p.nombre"));
 }
}
