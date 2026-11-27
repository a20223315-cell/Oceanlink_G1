package pe.edu.pucp.oceanlink.daos;

import pe.edu.pucp.oceanlink.validaciones.Busqueda;
import pe.edu.pucp.oceanlink.daos.Codigos;
import pe.edu.pucp.oceanlink.daos.DaoBase;
import pe.edu.pucp.oceanlink.beans.Mantenimiento;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public class MantenimientoDAO extends DaoBase {
    private static final String CONSULTA="SELECT t.*,ti.nombre tipo_nombre,COALESCE(CONCAT(e.codigo_estacion,' · ',e.nombre),s.codigo_segmento) elemento_nombre FROM mantenimiento t JOIN tipo_mantenimiento ti ON ti.id_tipo_mantenimiento=t.id_tipo_mantenimiento LEFT JOIN estacion e ON e.id_estacion=t.id_estacion LEFT JOIN segmento s ON s.id_segmento=t.id_segmento";
    private static final String FILTRO=" WHERE (t.fase IN ('PROGRAMADO','EN_PROGRESO') AND ? IS NOT NULL) AND (t.codigo_mantenimiento REGEXP ? OR t.descripcion REGEXP ?) AND (?='' OR FIND_IN_SET(t.fase,?)>0)";
    private Mantenimiento leer(ResultSet rs)throws SQLException{
        Mantenimiento e=new Mantenimiento();
        e.setId(rs.getLong("id_mantenimiento"));e.setRevision(rs.getLong("revision"));
        e.setCodigo(rs.getString("codigo_mantenimiento"));
        e.setTipoId(rs.getLong("id_tipo_mantenimiento"));
        e.setEstacionId(rs.getLong("id_estacion"));
        e.setSegmentoId(rs.getLong("id_segmento"));
        e.setFase(rs.getString("fase"));
        e.setInicio((rs.getTimestamp("inicio_programado")==null?null:rs.getTimestamp("inicio_programado").toLocalDateTime()));
        e.setFin((rs.getTimestamp("fin_programado")==null?null:rs.getTimestamp("fin_programado").toLocalDateTime()));
        e.setInicioReal((rs.getTimestamp("inicio_real")==null?null:rs.getTimestamp("inicio_real").toLocalDateTime()));
        e.setCierre((rs.getTimestamp("fecha_cierre")==null?null:rs.getTimestamp("fecha_cierre").toLocalDateTime()));
        e.setDescripcion(rs.getString("descripcion"));
        e.setResultado(rs.getString("resultado"));
        e.setCondicionFinal(rs.getString("condicion_final"));
        e.setCreadoPor(rs.getLong("creado_por"));
        e.setTipoNombre(rs.getString("tipo_nombre"));
        e.setElementoNombre(rs.getString("elemento_nombre"));
        return e;
    }

    private String ordenar(String orden,String direccion){String columna=switch(Objects.toString(orden,"codigo")){case "codigo"->"CAST(SUBSTRING_INDEX(t.codigo_mantenimiento,'-',-1) AS UNSIGNED)";case "descripcion"->"t.descripcion";case "estado"->"t.fase";default->"CAST(SUBSTRING_INDEX(t.codigo_mantenimiento,'-',-1) AS UNSIGNED)";};return columna+("desc".equals(direccion)?" DESC":" ASC")+", t.id_mantenimiento ASC";}
    private void filtros(PreparedStatement ps,String q,String estado)throws SQLException{ps.setString(1,estado);ps.setString(2,Busqueda.codigo(q));ps.setString(3,Busqueda.texto(q));ps.setString(4,estado);ps.setString(5,estado);}
    public int contar(String q,String estado)throws SQLException{try(Connection c=obtenerConexion();PreparedStatement ps=c.prepareStatement("SELECT COUNT(*) FROM mantenimiento t JOIN tipo_mantenimiento ti ON ti.id_tipo_mantenimiento=t.id_tipo_mantenimiento LEFT JOIN estacion e ON e.id_estacion=t.id_estacion LEFT JOIN segmento s ON s.id_segmento=t.id_segmento"+FILTRO)){filtros(ps,q,estado);try(ResultSet rs=ps.executeQuery()){rs.next();return rs.getInt(1);}}}
    public List<Mantenimiento> listar(String q,String estado,int pagina,int tamano)throws SQLException{return listar(q,estado,pagina,tamano,"codigo","asc");}
    public List<Mantenimiento> listar(String q,String estado,int pagina,int tamano,String orden,String direccion)throws SQLException{List<Mantenimiento> out=new ArrayList<>();try(Connection c=obtenerConexion();PreparedStatement ps=c.prepareStatement(CONSULTA+FILTRO+" ORDER BY "+ordenar(orden,direccion)+" LIMIT ? OFFSET ?")){filtros(ps,q,estado);ps.setInt(6,tamano);ps.setLong(7,(long)(pagina-1)*tamano);try(ResultSet rs=ps.executeQuery()){while(rs.next())out.add(leer(rs));}}return out;}
    public Mantenimiento buscar(long id)throws SQLException{try(Connection c=obtenerConexion()){return buscar(c,id);}}
    private Mantenimiento buscar(Connection c,long id)throws SQLException{try(PreparedStatement ps=c.prepareStatement(CONSULTA+" WHERE t.id_mantenimiento=?")){ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?leer(rs):null;}}}
    private void bloquear(Connection c,long id)throws SQLException{try(PreparedStatement ps=c.prepareStatement("SELECT id_mantenimiento FROM mantenimiento WHERE id_mantenimiento=? FOR UPDATE")){ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new IllegalArgumentException("El registro ya no existe.");}}}

    private static LocalDateTime ahora(){return LocalDateTime.now(java.time.ZoneId.of("America/Lima")).withNano(0);}
    @FunctionalInterface
    private interface Operacion { void ejecutar(Connection c) throws SQLException; }
    private void transaccion(Operacion operacion)throws SQLException{
        try(Connection c=obtenerConexion()){
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try{operacion.ejecutar(c);c.commit();}
            catch(SQLException|RuntimeException ex){c.rollback();throw ex;}
        }
    }
    private Mantenimiento exigirFase(Connection c,long id,String fase,String mensaje)throws SQLException{
        bloquear(c,id);Mantenimiento e=buscar(c,id);
        if(!fase.equals(e.getFase()))throw new IllegalArgumentException(mensaje);
        return e;
    }
    private String texto(String valor,String nombre){
        String limpio=Objects.toString(valor,"").trim();
        if(limpio.isBlank()||limpio.length()>2000)throw new IllegalArgumentException(nombre+" es obligatorio y admite hasta 2000 caracteres.");
        return limpio;
    }
    private void validarProgramacion(Mantenimiento e){
        if((e.getEstacionId()==0)==(e.getSegmentoId()==0))throw new IllegalArgumentException("Selecciona una estación o un segmento, solo uno.");
        if(e.getInicio()==null||e.getFin()==null||!e.getFin().isAfter(e.getInicio()))throw new IllegalArgumentException("El fin programado debe ser posterior al inicio.");
        e.setDescripcion(texto(e.getDescripcion(),"La descripción"));
    }
    private void validarInfraestructura(Connection c,Mantenimiento e)throws SQLException{
        String tabla=e.getEstacionId()>0?"estacion":"segmento";long id=e.getEstacionId()>0?e.getEstacionId():e.getSegmentoId();
        try(var p=c.prepareStatement("SELECT estado FROM "+tabla+" WHERE id_"+tabla+"=? FOR UPDATE")){p.setLong(1,id);try(var r=p.executeQuery()){if(!r.next()||r.getInt(1)!=1)throw new IllegalArgumentException("Selecciona infraestructura activa para programar el mantenimiento.");}}
    }
    private void programacion(PreparedStatement ps,Mantenimiento e)throws SQLException{
        ps.setLong(1,e.getTipoId());
        if(e.getEstacionId()==0)ps.setNull(2,Types.BIGINT);else ps.setLong(2,e.getEstacionId());
        if(e.getSegmentoId()==0)ps.setNull(3,Types.BIGINT);else ps.setLong(3,e.getSegmentoId());
        ps.setTimestamp(4,Timestamp.valueOf(e.getInicio()));ps.setTimestamp(5,Timestamp.valueOf(e.getFin()));ps.setString(6,e.getDescripcion());
    }
    public void programar(Mantenimiento e,long autor)throws SQLException{
        validarProgramacion(e);
        transaccion(c->{
            validarInfraestructura(c,e);
            String sql="INSERT INTO mantenimiento(id_tipo_mantenimiento,id_estacion,id_segmento,inicio_programado,fin_programado,descripcion,fase,creado_por,codigo_mantenimiento) VALUES(?,?,?,?,?,?,'PROGRAMADO',?,?)";
            try(PreparedStatement ps=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
                programacion(ps,e);ps.setLong(7,autor);ps.setString(8,Codigos.temporal());ps.executeUpdate();e.setId(Codigos.insertado(ps));
            }
            Codigos.asignar(c,"mantenimiento","id_mantenimiento","codigo_mantenimiento",e.getId(),"MNT");
            ImpactoHistorico.capturar(c,"mantenimiento",e.getId());
            actividad(c,e.getId(),"Programación",e.getDescripcion(),autor,ahora());
        });
    }
    public void reprogramar(Mantenimiento e,long autor)throws SQLException{
        validarProgramacion(e);
        transaccion(c->{
            Mantenimiento anterior=exigirFase(c,e.getId(),"PROGRAMADO","La programación solo se puede editar antes de iniciar el mantenimiento.");
            if(e.getRevision()<0||e.getRevision()!=anterior.getRevision())throw new IllegalArgumentException("Otro usuario modificó el mantenimiento. Recarga el detalle antes de continuar.");
            validarInfraestructura(c,e);
            try(PreparedStatement ps=c.prepareStatement("UPDATE mantenimiento SET id_tipo_mantenimiento=?,id_estacion=?,id_segmento=?,inicio_programado=?,fin_programado=?,descripcion=?,revision=revision+1 WHERE id_mantenimiento=?")){
                programacion(ps,e);ps.setLong(7,e.getId());ps.executeUpdate();
            }
            ImpactoHistorico.capturar(c,"mantenimiento",e.getId());
            actividad(c,e.getId(),"Programación actualizada",e.getDescripcion(),autor,ahora());
        });
    }
    public void iniciar(long id,long autor)throws SQLException{
        transaccion(c->{
            Mantenimiento infraestructura=exigirFase(c,id,"PROGRAMADO","Solo se puede iniciar un mantenimiento programado. Actualiza el detalle.");
            InfraestructuraMantenimiento.iniciar(c,infraestructura);
            LocalDateTime fecha=ahora();
            try(PreparedStatement ps=c.prepareStatement("UPDATE mantenimiento SET fase='EN_PROGRESO',inicio_real=? WHERE id_mantenimiento=?")){
                ps.setTimestamp(1,Timestamp.valueOf(fecha));ps.setLong(2,id);ps.executeUpdate();
            }
            actividad(c,id,"Inicio de mantenimiento","Se inició la ejecución del mantenimiento.",autor,fecha);
        });
    }
    public void registrarActividad(long id,String descripcion,long autor)throws SQLException{
        String detalle=texto(descripcion,"La actividad realizada");
        transaccion(c->{
            exigirFase(c,id,"EN_PROGRESO","Las actividades se registran únicamente durante la ejecución.");
            actividad(c,id,"Actividad registrada",detalle,autor,ahora());
        });
    }
    private int actividadesTecnicas(Connection c,long id)throws SQLException{
        try(PreparedStatement ps=c.prepareStatement("SELECT COUNT(*) FROM actividad_mantenimiento WHERE id_mantenimiento=? AND tipo_actividad NOT IN ('Programación','Programación actualizada','Inicio de mantenimiento','Finalizado','Cancelado') AND CHAR_LENGTH(TRIM(descripcion))>0")){
            ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){rs.next();return rs.getInt(1);}
        }
    }
    public int actividadesTecnicas(long id)throws SQLException{
        try(Connection c=obtenerConexion()){return actividadesTecnicas(c,id);}
    }
    public void finalizar(long id,String resultado,String condicionFinal,long autor)throws SQLException{
        String detalle=texto(resultado,"El resultado");
        transaccion(c->{
            Mantenimiento e=exigirFase(c,id,"EN_PROGRESO","Solo se puede finalizar un mantenimiento en ejecución. Actualiza el detalle.");
            if(actividadesTecnicas(c,id)==0)throw new IllegalArgumentException("Registra al menos una actividad técnica antes de finalizar.");
            InfraestructuraMantenimiento.finalizar(c,e,condicionFinal);
            LocalDateTime fecha=ahora();
            if(e.getInicioReal()==null||fecha.isBefore(e.getInicioReal()))throw new IllegalArgumentException("La fecha de cierre debe ser posterior o igual al inicio real.");
            try(PreparedStatement ps=c.prepareStatement("UPDATE mantenimiento SET fase='FINALIZADO',fecha_cierre=?,resultado=?,condicion_final=? WHERE id_mantenimiento=?")){
                ps.setTimestamp(1,Timestamp.valueOf(fecha));ps.setString(2,detalle);ps.setString(3,condicionFinal);ps.setLong(4,id);ps.executeUpdate();
            }
            actividad(c,id,"Finalizado",detalle+". Condición final: "+condicionFinal,autor,fecha);
        });
    }
    private void actividad(Connection c,long id,String tipo,String descripcion,long autor,LocalDateTime fecha)throws SQLException{
        try(PreparedStatement ps=c.prepareStatement("INSERT INTO actividad_mantenimiento(id_mantenimiento,tipo_actividad,descripcion,registrado_por,fecha) VALUES(?,?,?,?,?)")){
            ps.setLong(1,id);ps.setString(2,tipo);ps.setString(3,descripcion);ps.setLong(4,autor);ps.setTimestamp(5,Timestamp.valueOf(fecha));ps.executeUpdate();
        }
    }
    public List<String[]> actividades(long id)throws SQLException{return DetalleDAO.filas("SELECT tipo_actividad,DATE_FORMAT(fecha,'%d/%m/%Y %H:%i'),descripcion,u.nombre_completo FROM actividad_mantenimiento a JOIN usuario u ON u.id_usuario=a.registrado_por WHERE id_mantenimiento=? ORDER BY fecha,id_actividad",id);}
    public List<String[]> afectados(long estacion,long segmento)throws SQLException{return DetalleDAO.filas("SELECT DISTINCT s.codigo_servicio,cl.razon_social,s.capacidad_contratada_tbps,s.estado FROM servicio s JOIN servicio_segmento ss ON ss.id_servicio=s.id_servicio JOIN segmento seg ON seg.id_segmento=ss.id_segmento JOIN solicitud_capacidad r ON r.id_solicitud=s.id_solicitud JOIN cliente cl ON cl.id_cliente=r.id_cliente WHERE s.estado='ACTIVO' AND (seg.id_segmento=? OR seg.id_estacion_origen=? OR seg.id_estacion_destino=?) ORDER BY s.codigo_servicio",segmento,estacion,estacion);}

}
