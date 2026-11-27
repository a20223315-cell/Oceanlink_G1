package pe.edu.pucp.oceanlink.daos;

import pe.edu.pucp.oceanlink.beans.Mantenimiento;
import java.sql.*;
import java.util.*;

public final class InfraestructuraMantenimiento {
    private InfraestructuraMantenimiento() { }
    private static String tabla(Mantenimiento m){return m.getEstacionId()>0?"estacion":"segmento";}
    private static long id(Mantenimiento m){return m.getEstacionId()>0?m.getEstacionId():m.getSegmentoId();}
    private static void bloquear(Connection c,String tabla,long id)throws SQLException{
        try(PreparedStatement p=c.prepareStatement("SELECT estado FROM "+tabla+" WHERE id_"+tabla+"=? FOR UPDATE")){p.setLong(1,id);try(ResultSet r=p.executeQuery()){if(!r.next()||r.getInt(1)!=1)throw new IllegalArgumentException("La infraestructura debe estar activa para intervenirla.");}}
    }
    private static void cambiar(Connection c,String tabla,long id,String condicion)throws SQLException{
        try(PreparedStatement p=c.prepareStatement("UPDATE "+tabla+" SET condicion_operativa=? WHERE id_"+tabla+"=?")){p.setString(1,condicion);p.setLong(2,id);p.executeUpdate();}
    }
    public static void iniciar(Connection c,Mantenimiento m)throws SQLException{String tabla=tabla(m);bloquear(c,tabla,id(m));cambiar(c,tabla,id(m),"EN_MANTENIMIENTO");}
    public static void finalizar(Connection c,Mantenimiento m,String condicion)throws SQLException{
        String tabla=tabla(m);
        Set<String> permitidos=m.getEstacionId()>0?Set.of("OPERATIVA","DEGRADADA","FUERA_SERVICIO"):Set.of("OPERATIVO","DEGRADADO","FUERA_SERVICIO");
        if(!permitidos.contains(condicion))throw new IllegalArgumentException("Selecciona la condición final de la infraestructura.");
        bloquear(c,tabla,id(m));
         
        try(PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM mantenimiento WHERE id_"+tabla+"=? AND fase='EN_PROGRESO' AND id_mantenimiento<>?")){
            p.setLong(1,id(m));p.setLong(2,m.getId());try(ResultSet r=p.executeQuery()){r.next();cambiar(c,tabla,id(m),r.getInt(1)>0?"EN_MANTENIMIENTO":condicion);}
        }
    }
    public static void validarCambio(Connection c,String tabla,long id,String condicion)throws SQLException{
        if(!Set.of("estacion","segmento").contains(tabla))throw new IllegalArgumentException();
        if("EN_MANTENIMIENTO".equals(condicion))return;
        try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM mantenimiento WHERE id_"+tabla+"=? AND fase='EN_PROGRESO' LIMIT 1")){p.setLong(1,id);try(ResultSet r=p.executeQuery()){if(r.next())throw new IllegalArgumentException("Hay un mantenimiento en ejecución. Su coordinador registrará la condición final al cerrarlo.");}}
    }
}
