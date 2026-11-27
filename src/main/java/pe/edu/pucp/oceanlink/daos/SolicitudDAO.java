package pe.edu.pucp.oceanlink.daos;

import pe.edu.pucp.oceanlink.validaciones.Busqueda;
import pe.edu.pucp.oceanlink.daos.Codigos;
import pe.edu.pucp.oceanlink.daos.DaoBase;
import pe.edu.pucp.oceanlink.beans.Solicitud;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public class SolicitudDAO extends DaoBase {
    private static final String CONSULTA="SELECT t.*,cl.razon_social cliente_nombre,o.nombre origen_nombre,d.nombre destino_nombre,es.nombre estado_nombre,(SELECT GROUP_CONCAT(ss.id_segmento ORDER BY ss.orden SEPARATOR ',') FROM solicitud_segmento ss WHERE ss.id_solicitud=t.id_solicitud) ruta FROM solicitud_capacidad t JOIN cliente cl ON cl.id_cliente=t.id_cliente JOIN estacion o ON o.id_estacion=t.id_estacion_origen JOIN estacion d ON d.id_estacion=t.id_estacion_destino JOIN estado_solicitud_capacidad es ON es.id_estado_solicitud=t.id_estado_solicitud";
    private static final String FILTRO=" WHERE (es.nombre NOT IN ('CANCELADA','ANULADA') OR ?<>'') AND (t.codigo_solicitud REGEXP ? OR cl.razon_social REGEXP ?) AND (?='' OR FIND_IN_SET(es.nombre,?)>0)";
    public static String estadosFiltro(String filtro){return switch(Objects.toString(filtro,"")){
        case "POR_ATENDER"->"REGISTRADA,EN_EVALUACION,PENDIENTE_CAPACIDAD";
        case "EN_PREPARACION"->"APROBADA,PROVISIONADA";
        case "ACTIVAS"->"ACTIVA";
        case "ARCHIVADAS"->"RECHAZADA,CANCELADA,ANULADA";
        case "TODAS"->"";
        default->Objects.toString(filtro,"");
    };}
    public Map<String,Long> resumenGrupos()throws SQLException{
        Map<String,Long> grupos=new LinkedHashMap<>();for(String grupo:List.of("POR_ATENDER","EN_PREPARACION","ACTIVAS","ARCHIVADAS","TODAS"))grupos.put(grupo,0L);
        try(Connection c=obtenerConexion();PreparedStatement p=c.prepareStatement("SELECT es.nombre,COUNT(*) FROM solicitud_capacidad s JOIN estado_solicitud_capacidad es ON es.id_estado_solicitud=s.id_estado_solicitud GROUP BY es.nombre");ResultSet r=p.executeQuery()){
            while(r.next()){String estado=r.getString(1);long cantidad=r.getLong(2);grupos.put("TODAS",grupos.get("TODAS")+cantidad);for(String grupo:List.of("POR_ATENDER","EN_PREPARACION","ACTIVAS","ARCHIVADAS"))if(Arrays.asList(estadosFiltro(grupo).split(",")).contains(estado))grupos.put(grupo,grupos.get(grupo)+cantidad);}
        }return grupos;
    }
    private Solicitud leer(ResultSet rs)throws SQLException{
        Solicitud e=new Solicitud();
        e.setId(rs.getLong("id_solicitud"));
        e.setCodigo(rs.getString("codigo_solicitud"));
        e.setClienteId(rs.getLong("id_cliente"));
        e.setOrigenId(rs.getLong("id_estacion_origen"));
        e.setDestinoId(rs.getLong("id_estacion_destino"));
        e.setCapacidad(rs.getBigDecimal("capacidad_solicitada_tbps"));
        e.setEstado(rs.getString("estado_nombre"));
        e.setObservacion(rs.getString("observacion"));
        e.setCreadoPor(rs.getLong("creado_por"));
        e.setClienteNombre(rs.getString("cliente_nombre"));
        e.setOrigenNombre(rs.getString("origen_nombre"));
        e.setDestinoNombre(rs.getString("destino_nombre"));
        e.setRuta(rs.getString("ruta"));
        return e;
    }

    private String ordenar(String orden,String direccion){String columna=switch(Objects.toString(orden,"codigo")){case "codigo"->"CAST(SUBSTRING_INDEX(t.codigo_solicitud,'-',-1) AS UNSIGNED)";case "cliente"->"cl.razon_social";case "estado"->"es.nombre";default->"CAST(SUBSTRING_INDEX(t.codigo_solicitud,'-',-1) AS UNSIGNED)";};return columna+("desc".equals(direccion)?" DESC":" ASC")+", t.id_solicitud ASC";}
    private void filtros(PreparedStatement ps,String q,String estado)throws SQLException{String seleccion=estadosFiltro(estado);ps.setString(1,estado);ps.setString(2,Busqueda.codigo(q));ps.setString(3,Busqueda.texto(q));ps.setString(4,seleccion);ps.setString(5,seleccion);}
    public int contar(String q,String estado)throws SQLException{try(Connection c=obtenerConexion();PreparedStatement ps=c.prepareStatement("SELECT COUNT(*) FROM solicitud_capacidad t JOIN cliente cl ON cl.id_cliente=t.id_cliente JOIN estacion o ON o.id_estacion=t.id_estacion_origen JOIN estacion d ON d.id_estacion=t.id_estacion_destino JOIN estado_solicitud_capacidad es ON es.id_estado_solicitud=t.id_estado_solicitud"+FILTRO)){filtros(ps,q,estado);try(ResultSet rs=ps.executeQuery()){rs.next();return rs.getInt(1);}}}
    public List<Solicitud> listar(String q,String estado,int pagina,int tamano)throws SQLException{return listar(q,estado,pagina,tamano,"codigo","asc");}
    public List<Solicitud> listar(String q,String estado,int pagina,int tamano,String orden,String direccion)throws SQLException{List<Solicitud> out=new ArrayList<>();try(Connection c=obtenerConexion();PreparedStatement ps=c.prepareStatement(CONSULTA+FILTRO+" ORDER BY "+ordenar(orden,direccion)+" LIMIT ? OFFSET ?")){filtros(ps,q,estado);ps.setInt(6,tamano);ps.setLong(7,(long)(pagina-1)*tamano);try(ResultSet rs=ps.executeQuery()){while(rs.next())out.add(leer(rs));}}return out;}
    public Solicitud buscar(long id)throws SQLException{try(Connection c=obtenerConexion()){return buscar(c,id);}}
    private Solicitud buscar(Connection c,long id)throws SQLException{try(PreparedStatement ps=c.prepareStatement(CONSULTA+" WHERE t.id_solicitud=?")){ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?leer(rs):null;}}}
    private void bloquear(Connection c,long id)throws SQLException{try(PreparedStatement ps=c.prepareStatement("SELECT id_solicitud FROM solicitud_capacidad WHERE id_solicitud=? FOR UPDATE")){ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new IllegalArgumentException("El registro ya no existe.");}}}

    public void guardar(Solicitud e,List<Long> ruta)throws SQLException{guardar(e,ruta,null);} public void guardar(Solicitud e,List<Long> ruta,String revision)throws SQLException{
        try(Connection c=obtenerConexion()){c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);c.setAutoCommit(false);try{
            Solicitud anterior=null;if(e.getId()>0){bloquear(c,e.getId());anterior=buscar(c,e.getId());}
            if(anterior!=null&&revision!=null&&!revision.equals(anterior.getRevision()))throw new IllegalArgumentException("La solicitud cambio desde que abriste el formulario. Recarga y revisa los datos antes de guardar."); String actual=anterior==null?"REGISTRADA":anterior.getEstado();
            if(Set.of("ACTIVA","RECHAZADA","CANCELADA","ANULADA").contains(actual))throw new IllegalArgumentException("La solicitud retirada es de solo consulta.");
            Map<String,String> siguientes=Map.of("REGISTRADA","EN_EVALUACION","EN_EVALUACION","APROBADA,RECHAZADA,PENDIENTE_CAPACIDAD","PENDIENTE_CAPACIDAD","EN_EVALUACION","APROBADA","PROVISIONADA","PROVISIONADA","ACTIVA");
            if(!actual.equals(e.getEstado())&&!Arrays.asList(siguientes.getOrDefault(actual,"").split(",")).contains(e.getEstado()))throw new IllegalArgumentException("La solicitud no admite ese cambio de estado.");
            if(anterior==null&&!"REGISTRADA".equals(e.getEstado()))throw new IllegalArgumentException("Las solicitudes se crean como Registrada.");
            if(Set.of("APROBADA","PROVISIONADA","ACTIVA","RECHAZADA").contains(actual)){
                List<Long> original=CapacidadDAO.ruta(c,"solicitud_segmento","id_solicitud",e.getId());
                if(e.getClienteId()!=anterior.getClienteId()||e.getOrigenId()!=anterior.getOrigenId()||e.getDestinoId()!=anterior.getDestinoId()||e.getCapacidad().compareTo(anterior.getCapacidad())!=0||!ruta.equals(original))throw new IllegalArgumentException("La solicitud ya tiene una reserva o está finalizada; sus datos de capacidad y ruta no pueden cambiar.");
            }
            if("ACTIVA".equals(actual)&&!e.getObservacion().equals(Objects.toString(anterior.getObservacion(),"")))throw new IllegalArgumentException("La solicitud activa es de solo consulta.");
            CapacidadDAO.bloquearEstaciones(c,e.getOrigenId(),e.getDestinoId());
            List<Long> bloqueos=new ArrayList<>(ruta);if(anterior!=null)bloqueos.addAll(CapacidadDAO.ruta(c,"solicitud_segmento","id_solicitud",e.getId()));CapacidadDAO.bloquearSegmentos(c,bloqueos);
            CapacidadDAO.validarRuta(c,e.getOrigenId(),e.getDestinoId(),ruta,e.getCapacidad(),e.getId(),0,Set.of("APROBADA","PROVISIONADA").contains(e.getEstado()));
            if(anterior==null||!Set.of("APROBADA","PROVISIONADA","ACTIVA","RECHAZADA").contains(actual)){
                try(PreparedStatement ps=c.prepareStatement("SELECT estado FROM cliente WHERE id_cliente=? FOR UPDATE")){ps.setLong(1,e.getClienteId());try(ResultSet rs=ps.executeQuery()){if(!rs.next()||rs.getInt(1)!=1)throw new IllegalArgumentException("Selecciona un cliente activo.");}}
            }
            if("PROVISIONADA".equals(e.getEstado())&&!"PROVISIONADA".equals(actual)){
                try(var p=c.prepareStatement("SELECT COUNT(*),COALESCE(SUM(fecha_reserva IS NULL),0) FROM solicitud_segmento WHERE id_solicitud=?")){p.setLong(1,e.getId());try(var r=p.executeQuery()){r.next();if(r.getInt(1)!=ruta.size()||r.getInt(2)!=0)throw new IllegalArgumentException("Reserva la capacidad al aprobar antes de provisionar.");}}
            }
            boolean nuevo=e.getId()==0;
            if(nuevo){try(PreparedStatement ps=c.prepareStatement("INSERT INTO solicitud_capacidad(codigo_solicitud,id_cliente,id_estacion_origen,id_estacion_destino,id_estado_solicitud,capacidad_solicitada_tbps,observacion,creado_por) VALUES(?,?,?,?,(SELECT id_estado_solicitud FROM estado_solicitud_capacidad WHERE nombre='REGISTRADA'),?,?,?)",Statement.RETURN_GENERATED_KEYS)){ps.setString(1,Codigos.temporal());ps.setLong(2,e.getClienteId());ps.setLong(3,e.getOrigenId());ps.setLong(4,e.getDestinoId());ps.setBigDecimal(5,e.getCapacidad());ps.setString(6,e.getObservacion());ps.setLong(7,e.getCreadoPor());ps.executeUpdate();e.setId(Codigos.insertado(ps));}Codigos.asignar(c,"solicitud_capacidad","id_solicitud","codigo_solicitud",e.getId(),"REQ");}
            else if(!"ACTIVA".equals(e.getEstado())||"ACTIVA".equals(actual)){
                try(PreparedStatement ps=c.prepareStatement("UPDATE solicitud_capacidad SET id_cliente=?,id_estacion_origen=?,id_estacion_destino=?,capacidad_solicitada_tbps=?,observacion=?,id_estado_solicitud=(SELECT id_estado_solicitud FROM estado_solicitud_capacidad WHERE nombre=?),fecha_provision=IF(?='PROVISIONADA',COALESCE(fecha_provision,CURRENT_TIMESTAMP),fecha_provision) WHERE id_solicitud=?")){ps.setLong(1,e.getClienteId());ps.setLong(2,e.getOrigenId());ps.setLong(3,e.getDestinoId());ps.setBigDecimal(4,e.getCapacidad());ps.setString(5,e.getObservacion());ps.setString(6,e.getEstado());ps.setString(7,e.getEstado());ps.setLong(8,e.getId());ps.executeUpdate();}
            }
            if(!Set.of("APROBADA","PROVISIONADA","ACTIVA","RECHAZADA").contains(actual))CapacidadDAO.guardarRuta(c,"solicitud_segmento","id_solicitud",e.getId(),ruta,"APROBADA".equals(e.getEstado()));
            if("ACTIVA".equals(e.getEstado())&&!"ACTIVA".equals(actual))CapacidadDAO.activar(c,e.getId());
            if(Set.of("APROBADA","PROVISIONADA").contains(e.getEstado()))CapacidadDAO.registrarHistorial(c,ruta);c.commit();
        }catch(SQLException|RuntimeException ex){c.rollback();throw ex;}}
    }

}
