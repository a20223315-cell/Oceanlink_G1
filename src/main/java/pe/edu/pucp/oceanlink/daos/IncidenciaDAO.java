package pe.edu.pucp.oceanlink.daos;

import pe.edu.pucp.oceanlink.validaciones.Busqueda;
import pe.edu.pucp.oceanlink.daos.Codigos;
import pe.edu.pucp.oceanlink.daos.DaoBase;
import pe.edu.pucp.oceanlink.beans.Incidencia;

import java.sql.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public class IncidenciaDAO extends DaoBase {
    private static final String CONSULTA="SELECT t.*,(SELECT GROUP_CONCAT(seg.codigo_segmento SEPARATOR ' · ') FROM incidencia_segmento x JOIN segmento seg ON seg.id_segmento=x.id_segmento WHERE x.id_incidencia=t.id_incidencia) segmentos,(SELECT GROUP_CONCAT(ss.id_segmento ORDER BY ss.id_segmento SEPARATOR ',') FROM incidencia_segmento ss WHERE ss.id_incidencia=t.id_incidencia) ruta FROM incidencia t";
    private static final String FILTRO=" WHERE (t.fase NOT IN ('CERRADA','ANULADA') AND ? IS NOT NULL) AND (t.codigo_incidencia REGEXP ? OR t.descripcion REGEXP ?) AND (?='' OR FIND_IN_SET(t.fase,?)>0)";
    public Map<String,Long> conteoEtapas()throws SQLException{Map<String,Long> out=new LinkedHashMap<>();out.put("",0L);try(Connection c=obtenerConexion();var p=c.prepareStatement("SELECT fase,COUNT(*) FROM incidencia WHERE fase NOT IN ('CERRADA','ANULADA') GROUP BY fase");var r=p.executeQuery()){while(r.next()){out.put(r.getString(1),r.getLong(2));out.put("",out.get("")+r.getLong(2));}}return out;}
    private Incidencia leer(ResultSet rs)throws SQLException{
        Incidencia e=new Incidencia();e.setSegmentos(rs.getString("segmentos"));
        e.setId(rs.getLong("id_incidencia"));e.setRevision(rs.getLong("revision"));
        e.setCodigo(rs.getString("codigo_incidencia"));e.setInicioReparacionPrevisto(rs.getTimestamp("inicio_reparacion_previsto")==null?null:rs.getTimestamp("inicio_reparacion_previsto").toLocalDateTime());e.setInicioReparacionReal(rs.getTimestamp("inicio_reparacion_real")==null?null:rs.getTimestamp("inicio_reparacion_real").toLocalDateTime());
        e.setSeveridad(rs.getString("severidad"));
        e.setFase(rs.getString("fase"));
        e.setDeteccion((rs.getTimestamp("fecha_deteccion")==null?null:rs.getTimestamp("fecha_deteccion").toLocalDateTime()));
        e.setRestauracion((rs.getTimestamp("fecha_restauracion")==null?null:rs.getTimestamp("fecha_restauracion").toLocalDateTime()));
        e.setCierre((rs.getTimestamp("fecha_cierre")==null?null:rs.getTimestamp("fecha_cierre").toLocalDateTime()));
        e.setDescripcion(rs.getString("descripcion"));
        e.setResultado(rs.getString("resultado"));
        e.setCreadoPor(rs.getLong("creado_por"));
        e.setRuta(rs.getString("ruta"));
        return e;
    }

    private String ordenar(String orden,String direccion){String columna=switch(Objects.toString(orden,"codigo")){case "codigo"->"CAST(SUBSTRING_INDEX(t.codigo_incidencia,'-',-1) AS UNSIGNED)";case "descripcion"->"t.descripcion";case "severidad"->"t.severidad";case "estado"->"t.fase";default->"CAST(SUBSTRING_INDEX(t.codigo_incidencia,'-',-1) AS UNSIGNED)";};return columna+("desc".equals(direccion)?" DESC":" ASC")+", t.id_incidencia ASC";}
    private void filtros(PreparedStatement ps,String q,String estado)throws SQLException{ps.setString(1,estado);ps.setString(2,Busqueda.codigo(q));ps.setString(3,Busqueda.texto(q));ps.setString(4,estado);ps.setString(5,estado);}
    public int contar(String q,String estado)throws SQLException{try(Connection c=obtenerConexion();PreparedStatement ps=c.prepareStatement("SELECT COUNT(*) FROM incidencia t"+FILTRO)){filtros(ps,q,estado);try(ResultSet rs=ps.executeQuery()){rs.next();return rs.getInt(1);}}}
    public List<Incidencia> listar(String q,String estado,int pagina,int tamano)throws SQLException{return listar(q,estado,pagina,tamano,"codigo","asc");}
    public List<Incidencia> listar(String q,String estado,int pagina,int tamano,String orden,String direccion)throws SQLException{List<Incidencia> out=new ArrayList<>();try(Connection c=obtenerConexion();PreparedStatement ps=c.prepareStatement(CONSULTA+FILTRO+" ORDER BY "+ordenar(orden,direccion)+" LIMIT ? OFFSET ?")){filtros(ps,q,estado);ps.setInt(6,tamano);ps.setLong(7,(long)(pagina-1)*tamano);try(ResultSet rs=ps.executeQuery()){while(rs.next())out.add(leer(rs));}}return out;}
    public Incidencia buscar(long id)throws SQLException{try(Connection c=obtenerConexion()){return buscar(c,id);}}
    private Incidencia buscar(Connection c,long id)throws SQLException{try(PreparedStatement ps=c.prepareStatement(CONSULTA+" WHERE t.id_incidencia=?")){ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?leer(rs):null;}}}
    private static String codigosSegmentos(Connection c,List<Long> ids)throws SQLException{List<String> out=new ArrayList<>();try(var p=c.prepareStatement("SELECT codigo_segmento FROM segmento WHERE id_segmento IN ("+String.join(",",Collections.nCopies(ids.size(),"?"))+") ORDER BY id_segmento")){for(int i=0;i<ids.size();i++)p.setLong(i+1,ids.get(i));try(var r=p.executeQuery()){while(r.next())out.add(r.getString(1));}}return String.join(", ",out);}
    private void bloquear(Connection c,long id)throws SQLException{try(PreparedStatement ps=c.prepareStatement("SELECT id_incidencia FROM incidencia WHERE id_incidencia=? FOR UPDATE")){ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new IllegalArgumentException("El registro ya no existe.");}}}

    static void validarTransicion(String actual,String destino,boolean nuevo){
        List<String> fases=List.of("DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA","CERRADA");
        int desde=fases.indexOf(actual),hasta=fases.indexOf(destino);
        if(desde<0||hasta<0||hasta<desde||hasta>desde+1||(nuevo&&hasta!=0)||"CERRADA".equals(actual))throw new IllegalArgumentException("La incidencia debe respetar el flujo de atencion y las cerradas son de solo consulta.");
    }
    public void guardar(Incidencia e,List<Long> segmentos,String observacion,long autor)throws SQLException{guardar(e,segmentos,observacion,autor,null);}
    public void guardar(Incidencia e,List<Long> segmentos,String observacion,long autor,String faseEsperada)throws SQLException{guardar(e,segmentos,observacion,autor,faseEsperada,Map.of());}
    public void guardar(Incidencia e,List<Long> segmentos,String observacion,long autor,String faseEsperada,Map<Long,String> condiciones)throws SQLException{try(Connection c=obtenerConexion()){c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);c.setAutoCommit(false);try{
        Incidencia anterior=null;if(e.getId()>0){bloquear(c,e.getId());anterior=buscar(c,e.getId());if("ANULADA".equals(anterior.getFase()))throw new IllegalArgumentException("La incidencia anulada es de solo consulta.");}
        if(segmentos==null||segmentos.isEmpty()||new HashSet<>(segmentos).size()!=segmentos.size())throw new IllegalArgumentException("Seleccione al menos un segmento sin duplicados.");
        if(faseEsperada!=null&&(anterior==null||!faseEsperada.equals(anterior.getFase())))throw new IllegalArgumentException("La incidencia cambio de estado. Recargue el detalle.");
        if(anterior!=null&&(e.getRevision()<0||e.getRevision()!=anterior.getRevision()))throw new IllegalArgumentException("Otro usuario modifico la incidencia. Recargue el detalle antes de continuar.");
        boolean cambioSegmentos=anterior!=null&&!new TreeSet<>(segmentos).equals(new TreeSet<>(Arrays.stream(anterior.getRuta().split(",")).map(Long::valueOf).toList()));
        String tipoEvento=anterior==null?"REGISTRO":"OBSERVACION";
        LocalDateTime instante=LocalDateTime.now(java.time.ZoneId.of("America/Lima"));
        if(anterior!=null){
          boolean transicion=!anterior.getFase().equals(e.getFase());
          boolean plan=!Objects.equals(anterior.getInicioReparacionPrevisto(),e.getInicioReparacionPrevisto());
          if(plan&&!("REPARACION_PROGRAMADA".equals(e.getFase())&&Set.of("EN_ANALISIS","REPARACION_PROGRAMADA").contains(anterior.getFase())))throw new IllegalArgumentException("Solo puedes programar durante el analisis o reprogramar antes de iniciar la reparacion.");
          if((plan||transicion&&"REPARACION_PROGRAMADA".equals(e.getFase()))){
            pe.edu.pucp.oceanlink.servicios.PoliticaIncidencia.validarProgramacion(e.getInicioReparacionPrevisto(),instante,observacion);
            tipoEvento=transicion?"PROGRAMACION":"REPROGRAMACION";
            observacion="Inicio previsto: "+e.getInicioPrevistoTexto()+(transicion?"":". Anterior: "+anterior.getInicioPrevistoTexto())+". "+observacion;
          }
          if(transicion&&"EN_REPARACION".equals(e.getFase())){
            pe.edu.pucp.oceanlink.servicios.PoliticaIncidencia.validarInicio(anterior.getInicioReparacionPrevisto(),instante,e.getMotivoInicio());
            e.setInicioReparacionReal(instante);if(e.getMotivoInicio()!=null&&!e.getMotivoInicio().isBlank())observacion="Inicio anticipado: "+e.getMotivoInicio()+". "+observacion;
          }else e.setInicioReparacionReal(anterior.getInicioReparacionReal());
          if(transicion&&!("PROGRAMACION".equals(tipoEvento)))tipoEvento="TRANSICION";
          if(!Objects.equals(anterior.getSeveridad(),e.getSeveridad()))tipoEvento="SEVERIDAD";
          else if(cambioSegmentos||!Objects.equals(anterior.getDescripcion(),e.getDescripcion()))tipoEvento="EDICION";
          if(transicion&&"RESTAURADA".equals(e.getFase()))e.setRestauracion(instante);
        }
        if(anterior!=null)pe.edu.pucp.oceanlink.servicios.PoliticaIncidencia.validarEdicion(anterior.getFase(),!Objects.equals(anterior.getDescripcion(),e.getDescripcion()),cambioSegmentos,!Objects.equals(anterior.getSeveridad(),e.getSeveridad()),observacion); if(anterior!=null&&"CERRADA".equals(e.getFase())&&!"CERRADA".equals(anterior.getFase()))e.setCierre(LocalDateTime.now(java.time.ZoneId.of("America/Lima"))); if(anterior!=null&&anterior.getRestauracion()!=null&&!Objects.equals(anterior.getRestauracion(),e.getRestauracion()))throw new IllegalArgumentException("La restauracion registrada se conserva."); if(anterior!=null){List<String> cambios=new ArrayList<>();List<String> antes=new ArrayList<>(),despues=new ArrayList<>();String segmentosNuevos=cambioSegmentos?codigosSegmentos(c,segmentos):anterior.getSegmentos();
          if(!Objects.equals(anterior.getSeveridad(),e.getSeveridad())){antes.add("Severidad: "+anterior.getSeveridad());despues.add("Severidad: "+e.getSeveridad());}
          if(cambioSegmentos){antes.add("Segmentos: "+anterior.getSegmentos());despues.add("Segmentos: "+segmentosNuevos);}
          if(!Objects.equals(anterior.getDescripcion(),e.getDescripcion())){antes.add("Descripcion: "+anterior.getDescripcion());despues.add("Descripcion: "+e.getDescripcion());}
          if(!Objects.equals(anterior.getDescripcion(),e.getDescripcion()))cambios.add("Descripcion anterior: "+anterior.getDescripcion()+". Nueva: "+e.getDescripcion());
          if(!Objects.equals(anterior.getSeveridad(),e.getSeveridad()))cambios.add("Severidad: "+anterior.getSeveridad()+" -> "+e.getSeveridad());
          if(cambioSegmentos)cambios.add("Segmentos: "+anterior.getSegmentos()+" -> "+segmentosNuevos);
          if(!cambios.isEmpty())try(var p=c.prepareStatement("INSERT INTO incidencia_edicion(id_incidencia,autor,anterior,nuevo) VALUES(?,?,?,?)")){p.setLong(1,e.getId());p.setLong(2,autor);p.setString(3,String.join("\n",antes));p.setString(4,String.join("\n",despues));p.executeUpdate();}
          if(!cambios.isEmpty())observacion=(observacion.isBlank()?"":observacion+". ")+String.join(". ",cambios);
        }
        List<String> fases=List.of("DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA","CERRADA");
        String actual=anterior==null?"DETECTADA":anterior.getFase();int desde=fases.indexOf(actual),hasta=fases.indexOf(e.getFase());
        validarTransicion(actual,e.getFase(),anterior==null);
        if(anterior!=null&&!actual.equals(e.getFase())&&observacion.isBlank())throw new IllegalArgumentException("Registra una observación para el cambio de estado.");
        if(hasta>=4&&(e.getRestauracion()==null||e.getRestauracion().isBefore(e.getDeteccion())))throw new IllegalArgumentException("Registra una restauración posterior o igual a la detección.");
        if(e.getRestauracion()!=null&&e.getRestauracion().isBefore(e.getDeteccion()))throw new IllegalArgumentException("La restauración no puede ser anterior a la detección.");
        if(hasta==5&&(e.getCierre()==null||e.getCierre().isBefore(e.getRestauracion())||e.getResultado().isBlank()))throw new IllegalArgumentException("Para cerrar se requiere resultado y fecha posterior o igual a la restauración.");
        if(hasta<4&&(e.getRestauracion()!=null||e.getCierre()!=null))throw new IllegalArgumentException("Registra la restauración al alcanzar esa fase.");
        if(hasta<5&&e.getCierre()!=null)throw new IllegalArgumentException("La fecha de cierre corresponde a la fase Cerrada.");
        if(anterior!=null&&(!Objects.equals(e.getDeteccion(),anterior.getDeteccion())))throw new IllegalArgumentException("La fecha de detección se conserva para el historial.");
        LocalDateTime ahora=LocalDateTime.now(java.time.ZoneId.of("America/Lima"));
        if(e.getDeteccion()==null||e.getDeteccion().isAfter(ahora)||e.getRestauracion()!=null&&e.getRestauracion().isAfter(ahora)||e.getCierre()!=null&&e.getCierre().isAfter(ahora))throw new IllegalArgumentException("La detección, restauración y cierre no pueden tener fechas futuras.");
        if(!condiciones.isEmpty()){
            if(anterior==null||!Set.of("EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA").contains(e.getFase())||!new HashSet<>(segmentos).equals(condiciones.keySet()))throw new IllegalArgumentException("La evaluación operativa no corresponde a esta incidencia.");
            String cambios=actualizarCondiciones(c,e.getId(),condiciones);
            if(!cambios.isBlank())observacion=cambios+". "+observacion;
        }
        boolean nuevo=e.getId()==0;
        String sql=nuevo?"INSERT INTO incidencia(severidad,fase,fecha_deteccion,fecha_restauracion,fecha_cierre,descripcion,resultado,creado_por,codigo_incidencia) VALUES(?,?,?,?,?,?,?,?,?)":"UPDATE incidencia SET severidad=?,fase=?,fecha_deteccion=?,fecha_restauracion=?,fecha_cierre=?,descripcion=?,resultado=?,revision=revision+1 WHERE id_incidencia=?";
        try(PreparedStatement ps=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){ps.setString(1,e.getSeveridad());ps.setString(2,e.getFase());ps.setTimestamp(3,Timestamp.valueOf(e.getDeteccion()));ps.setTimestamp(4,e.getRestauracion()==null?null:Timestamp.valueOf(e.getRestauracion()));ps.setTimestamp(5,e.getCierre()==null?null:Timestamp.valueOf(e.getCierre()));ps.setString(6,e.getDescripcion());ps.setString(7,e.getResultado());ps.setLong(8,nuevo?autor:e.getId());if(nuevo)ps.setString(9,Codigos.temporal());ps.executeUpdate();if(nuevo)e.setId(Codigos.insertado(ps));}
        try(var plan=c.prepareStatement("UPDATE incidencia SET inicio_reparacion_previsto=?,inicio_reparacion_real=? WHERE id_incidencia=?")){plan.setTimestamp(1,e.getInicioReparacionPrevisto()==null?null:Timestamp.valueOf(e.getInicioReparacionPrevisto()));plan.setTimestamp(2,e.getInicioReparacionReal()==null?null:Timestamp.valueOf(e.getInicioReparacionReal()));plan.setLong(3,e.getId());plan.executeUpdate();}
        if(nuevo)Codigos.asignar(c,"incidencia","id_incidencia","codigo_incidencia",e.getId(),"INC");
        try(PreparedStatement ps=c.prepareStatement("DELETE FROM incidencia_segmento WHERE id_incidencia=?")){ps.setLong(1,e.getId());ps.executeUpdate();}
        try(PreparedStatement ps=c.prepareStatement("INSERT INTO incidencia_segmento(id_incidencia,id_segmento) VALUES(?,?)")){for(long s:segmentos){ps.setLong(1,e.getId());ps.setLong(2,s);ps.addBatch();}ps.executeBatch();}
        if(nuevo||!observacion.isBlank()){try(PreparedStatement ps=c.prepareStatement("INSERT INTO observacion_incidencia(id_incidencia,fase,observacion,registrado_por,tipo_evento) VALUES(?,?,?,?,?)")){ps.setLong(1,e.getId());ps.setString(2,e.getFase());ps.setString(3,nuevo&&observacion.isBlank()?e.getDescripcion():observacion.length()>2000?observacion.substring(0,1960)+" [texto abreviado]":observacion);ps.setLong(4,autor);ps.setString(5,tipoEvento);ps.executeUpdate();}}
        if(nuevo||cambioSegmentos)ImpactoHistorico.capturar(c,"incidencia",e.getId());
        c.commit();
    }catch(SQLException|RuntimeException ex){c.rollback();throw ex;}}}
    private String actualizarCondiciones(Connection c,long incidencia,Map<Long,String> condiciones)throws SQLException{
        List<String> cambios=new ArrayList<>();
        List<String> orden=List.of("OPERATIVO","DEGRADADO","FUERA_SERVICIO");
        for(var entrada:new TreeMap<>(condiciones).entrySet()){
            long id=entrada.getKey();String destino=entrada.getValue();
            if("CONSERVAR".equals(destino))continue;
            if(!orden.contains(destino))throw new IllegalArgumentException("Condición operativa inválida.");
            String actual,codigo;
            try(var p=c.prepareStatement("SELECT codigo_segmento,condicion_operativa,estado FROM segmento WHERE id_segmento=? FOR UPDATE")){
                p.setLong(1,id);try(var r=p.executeQuery()){
                    if(!r.next()||r.getInt(3)!=1)throw new IllegalArgumentException("El segmento debe estar activo para cambiar su condición.");
                    codigo=r.getString(1);actual=r.getString(2);
                }
            }
            if(actual.equals(destino))continue;
            InfraestructuraMantenimiento.validarCambio(c,"segmento",id,destino);
            if("EN_MANTENIMIENTO".equals(actual))throw new IllegalArgumentException(codigo+" está en mantenimiento. Conserva su condición hasta finalizar la intervención.");
            if(orden.indexOf(destino)<orden.indexOf(actual)){
                try(var p=c.prepareStatement("SELECT 1 FROM incidencia_segmento x JOIN incidencia i ON i.id_incidencia=x.id_incidencia WHERE x.id_segmento=? AND i.id_incidencia<>? AND i.fase IN ('DETECTADA','EN_ANALISIS','REPARACION_PROGRAMADA','EN_REPARACION') LIMIT 1")){
                    p.setLong(1,id);p.setLong(2,incidencia);try(var r=p.executeQuery()){if(r.next())throw new IllegalArgumentException(codigo+" tiene otra incidencia pendiente. Conserva su condición hasta evaluar las demás afectaciones.");}
                }
            }
            try(var p=c.prepareStatement("UPDATE segmento SET condicion_operativa=? WHERE id_segmento=?")){p.setString(1,destino);p.setLong(2,id);p.executeUpdate();}
            cambios.add(codigo+": "+actual+" -> "+destino);
        }
        return String.join(". ",cambios);
    }
    public List<String[]> afectadosSegmentos(List<Long> segmentos)throws SQLException{
        if(segmentos.isEmpty())return List.of();
        String marcas=String.join(",",Collections.nCopies(segmentos.size(),"?"));
        return DetalleDAO.filas("SELECT DISTINCT s.codigo_servicio,cl.razon_social,s.capacidad_contratada_tbps,s.estado FROM servicio_segmento ss JOIN servicio s ON s.id_servicio=ss.id_servicio JOIN solicitud_capacidad r ON r.id_solicitud=s.id_solicitud JOIN cliente cl ON cl.id_cliente=r.id_cliente WHERE ss.id_segmento IN ("+marcas+") AND s.estado='ACTIVO' ORDER BY s.codigo_servicio",segmentos.stream().mapToLong(Long::longValue).toArray());
    }
    public List<String[]> segmentosDetalle(long id)throws SQLException{return DetalleDAO.filas("SELECT s.codigo_segmento,o.nombre,d.nombre,s.id_segmento,s.condicion_operativa FROM incidencia_segmento i JOIN segmento s ON s.id_segmento=i.id_segmento JOIN estacion o ON o.id_estacion=s.id_estacion_origen JOIN estacion d ON d.id_estacion=s.id_estacion_destino WHERE i.id_incidencia=? ORDER BY s.id_segmento",id);}
    public List<String[]> observaciones(long id)throws SQLException{return DetalleDAO.filas("SELECT CASE tipo_evento WHEN 'REGISTRO' THEN 'Incidencia registrada' WHEN 'OBSERVACION' THEN 'Observacion anadida' WHEN 'SEVERIDAD' THEN 'Severidad actualizada' WHEN 'EDICION' THEN 'Reporte corregido' WHEN 'PROGRAMACION' THEN 'Reparacion programada' WHEN 'REPROGRAMACION' THEN 'Reparacion reprogramada' WHEN 'TRANSICION' THEN CASE fase WHEN 'EN_ANALISIS' THEN 'Analisis iniciado' WHEN 'EN_REPARACION' THEN 'Reparacion iniciada' WHEN 'RESTAURADA' THEN 'Servicio restaurado' WHEN 'CERRADA' THEN 'Incidencia cerrada' ELSE fase END ELSE CASE fase WHEN 'ANULADA' THEN 'Incidencia anulada' ELSE CONCAT('Registro historico - ',CASE fase WHEN 'DETECTADA' THEN 'Detectada' WHEN 'EN_ANALISIS' THEN 'En analisis' WHEN 'REPARACION_PROGRAMADA' THEN 'Reparacion programada' WHEN 'EN_REPARACION' THEN 'En reparacion' WHEN 'RESTAURADA' THEN 'Servicio restaurado' ELSE 'Cerrada' END) END END,DATE_FORMAT(fecha,'%d/%m/%Y %H:%i'),observacion,u.nombre_completo,fase FROM observacion_incidencia o JOIN usuario u ON u.id_usuario=o.registrado_por WHERE id_incidencia=? ORDER BY fecha,id_observacion",id);}
    public List<String[]> afectados(long id)throws SQLException{return DetalleDAO.filas("SELECT DISTINCT s.codigo_servicio,cl.razon_social,s.capacidad_contratada_tbps,s.estado FROM incidencia_segmento i JOIN servicio_segmento ss ON ss.id_segmento=i.id_segmento JOIN servicio s ON s.id_servicio=ss.id_servicio JOIN solicitud_capacidad r ON r.id_solicitud=s.id_solicitud JOIN cliente cl ON cl.id_cliente=r.id_cliente WHERE i.id_incidencia=? AND s.estado='ACTIVO' ORDER BY s.codigo_servicio",id);}

}
