package pe.edu.pucp.oceanlink.daos;

import java.sql.*;
import java.util.*;

 
public final class AnulacionDAO extends DaoBase {
    private AnulacionDAO() { }
    private static boolean existe(Connection c,String sql,long... ids)throws SQLException {
        try(PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<ids.length;i++)p.setLong(i+1,ids[i]);try(ResultSet r=p.executeQuery()){return r.next();}}
    }
    public static void aplicar(String entidad,long id,long autor,String motivo)throws SQLException {
        motivo=Objects.toString(motivo,"").trim();
        if(motivo.isEmpty()||motivo.length()>2000)throw new IllegalArgumentException("Indica el motivo de la operación (hasta 2000 caracteres).");
        String tabla=switch(entidad){case "usuario","estacion","segmento","cliente","servicio","mantenimiento","incidencia"->entidad;case "solicitud"->"solicitud_capacidad";default->throw new IllegalArgumentException("Registro no válido.");};
        String pk="id_"+entidad;
        try(Connection c=obtenerConexion()){
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);c.setAutoCommit(false);
            try {
                String estado;
                try(PreparedStatement p=c.prepareStatement("SELECT * FROM "+tabla+" WHERE "+pk+"=? FOR UPDATE")){
                    p.setLong(1,id);try(ResultSet r=p.executeQuery()){
                        if(!r.next())throw new IllegalArgumentException("El registro no existe.");
                        estado=switch(entidad){case "mantenimiento","incidencia"->r.getString("fase");case "solicitud"->"";default->r.getString("estado");};
                    }
                }
                String accion="DESACTIVAR";
                switch(entidad){
                    case "usuario" -> {
                        ProteccionAdministrador.validar(c,id,0,0);
                        if(id==autor)throw new IllegalArgumentException("No puedes desactivar tu propia cuenta.");
                        if("0".equals(estado))throw new IllegalArgumentException("La cuenta ya está inactiva.");
                        actualizar(c,"UPDATE usuario SET estado=0,version_sesion=version_sesion+1 WHERE id_usuario=?",id);
                    }
                    case "estacion" -> {
                        if("0".equals(estado))throw new IllegalArgumentException("La estación ya está inactiva.");
                        if(existe(c,"SELECT 1 FROM segmento WHERE estado=1 AND (id_estacion_origen=? OR id_estacion_destino=?) LIMIT 1",id,id))throw new IllegalArgumentException("Desactiva primero los segmentos asociados a esta estación.");
                        if(existe(c,"SELECT 1 FROM mantenimiento WHERE id_estacion=? AND fase='EN_PROGRESO'",id))throw new IllegalArgumentException("La estación tiene un mantenimiento en ejecución.");
                        actualizar(c,"UPDATE estacion SET estado=0 WHERE id_estacion=?",id);
                    }
                    case "segmento" -> {
                        if("0".equals(estado))throw new IllegalArgumentException("El segmento ya está inactivo.");
                        if(CapacidadDAO.ocupada(c,id,0,0).signum()>0)throw new IllegalArgumentException("El segmento tiene servicios activos o capacidad reservada.");
                        if(existe(c,"SELECT 1 FROM mantenimiento WHERE id_segmento=? AND fase='EN_PROGRESO'",id))throw new IllegalArgumentException("El segmento tiene un mantenimiento en ejecución.");
                        actualizar(c,"UPDATE segmento SET estado=0 WHERE id_segmento=?",id);
                    }
                    case "cliente" -> {
                        if("0".equals(estado))throw new IllegalArgumentException("El cliente ya está inactivo.");
                        if(existe(c,"SELECT 1 FROM solicitud_capacidad r JOIN estado_solicitud_capacidad e ON e.id_estado_solicitud=r.id_estado_solicitud WHERE r.id_cliente=? AND e.nombre NOT IN ('RECHAZADA','ACTIVA','CANCELADA','ANULADA') UNION ALL SELECT 1 FROM servicio s JOIN solicitud_capacidad r ON r.id_solicitud=s.id_solicitud WHERE r.id_cliente=? AND s.estado='ACTIVO' LIMIT 1",id,id))throw new IllegalArgumentException("El cliente tiene solicitudes pendientes o servicios activos.");
                        actualizar(c,"UPDATE cliente SET estado=0 WHERE id_cliente=?",id);
                    }
                    case "servicio" -> {
                        accion="CANCELAR";
                        if(!"ACTIVO".equals(estado))throw new IllegalArgumentException("Solo puedes cancelar un servicio activo.");
                        var ruta=CapacidadDAO.ruta(c,"servicio_segmento","id_servicio",id);CapacidadDAO.bloquearSegmentos(c,ruta);
                        actualizar(c,"UPDATE servicio SET estado='CANCELADO',fecha_cancelacion=CURRENT_TIMESTAMP WHERE id_servicio=?",id);
                        CapacidadDAO.registrarHistorial(c,ruta);
                    }
                    case "mantenimiento" -> {
                        accion="CANCELAR";
                        if(!"PROGRAMADO".equals(estado))throw new IllegalArgumentException("Solo puedes cancelar un mantenimiento programado. Los trabajos iniciados conservan su seguimiento.");
                        actualizar(c,"UPDATE mantenimiento SET fase='CANCELADO' WHERE id_mantenimiento=?",id);
                        try(PreparedStatement p=c.prepareStatement("INSERT INTO actividad_mantenimiento(id_mantenimiento,tipo_actividad,descripcion,registrado_por) VALUES(?,'Cancelado',?,?)")){p.setLong(1,id);p.setString(2,motivo);p.setLong(3,autor);p.executeUpdate();}
                    }
                    case "incidencia" -> {
                        accion="ANULAR";
                        if(!"DETECTADA".equals(estado))throw new IllegalArgumentException("Solo puedes anular incidencias en fase Detectada. Las atendidas conservan su flujo.");
                        actualizar(c,"UPDATE incidencia SET fase='ANULADA' WHERE id_incidencia=?",id);
                        try(PreparedStatement p=c.prepareStatement("INSERT INTO observacion_incidencia(id_incidencia,fase,observacion,registrado_por) VALUES(?,'ANULADA',?,?)")){p.setLong(1,id);p.setString(2,motivo);p.setLong(3,autor);p.executeUpdate();}
                    }
                    case "solicitud" -> {
                        try(PreparedStatement p=c.prepareStatement("SELECT e.nombre FROM solicitud_capacidad r JOIN estado_solicitud_capacidad e ON e.id_estado_solicitud=r.id_estado_solicitud WHERE r.id_solicitud=?")){p.setLong(1,id);try(ResultSet r=p.executeQuery()){r.next();estado=r.getString(1);}}
                        if(Set.of("ACTIVA","RECHAZADA","CANCELADA","ANULADA").contains(estado))throw new IllegalArgumentException("Las solicitudes finalizadas son de solo consulta. Una solicitud activa se gestiona desde su servicio.");
                        var ruta=CapacidadDAO.ruta(c,"solicitud_segmento","id_solicitud",id);CapacidadDAO.bloquearSegmentos(c,ruta);
                        String destino="CANCELADA";
                        accion=destino.equals("ANULADA")?"ANULAR":"CANCELAR";
                        try(PreparedStatement p=c.prepareStatement("UPDATE solicitud_capacidad SET id_estado_solicitud=(SELECT id_estado_solicitud FROM estado_solicitud_capacidad WHERE nombre=?) WHERE id_solicitud=?")){p.setString(1,destino);p.setLong(2,id);p.executeUpdate();}
                        actualizar(c,"UPDATE servicio SET estado='CANCELADO',fecha_cancelacion=CURRENT_TIMESTAMP WHERE id_solicitud=? AND estado='PENDIENTE'",id);
                        CapacidadDAO.registrarHistorial(c,ruta);
                    }
                }
                try(PreparedStatement p=c.prepareStatement("INSERT INTO baja_registro(entidad,registro_id,accion,motivo,realizado_por) VALUES(?,?,?,?,?)")){p.setString(1,entidad);p.setLong(2,id);p.setString(3,accion);p.setString(4,motivo);p.setLong(5,autor);p.executeUpdate();}
                c.commit();
            }catch(SQLException|RuntimeException e){c.rollback();throw e;}
        }
    }
    private static void actualizar(Connection c,String sql,long id)throws SQLException{try(PreparedStatement p=c.prepareStatement(sql)){p.setLong(1,id);p.executeUpdate();}}
}
