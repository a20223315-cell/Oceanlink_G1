package pe.edu.pucp.oceanlink.daos;

import pe.edu.pucp.oceanlink.servicios.*;
import java.sql.*;
import java.time.*;
import java.util.*;

public final class AccesoDAO extends DaoBase {
    private static LocalDateTime ahora(){return LocalDateTime.now(ZoneId.of("America/Lima")).withNano(0);}
    public record Entrega(long id,String correo,String nombre,String codigo,String corporativo,String secreto) { }
    private static void evento(Connection c,long id,Long actor,String tipo)throws SQLException{
        try(PreparedStatement p=c.prepareStatement("INSERT INTO acceso_evento(id_usuario,actor_id,evento) VALUES(?,?,?)")){p.setLong(1,id);if(actor==null)p.setNull(2,Types.BIGINT);else p.setLong(2,actor);p.setString(3,tipo);p.executeUpdate();}
    }
    private static void invalidarTokens(Connection c,long id)throws SQLException{try(PreparedStatement p=c.prepareStatement("UPDATE recuperacion_acceso SET utilizado_en=? WHERE id_usuario=? AND utilizado_en IS NULL")){p.setTimestamp(1,Timestamp.valueOf(ahora()));p.setLong(2,id);p.executeUpdate();}}
    private static ResultSet usuario(Connection c,long id,PreparedStatement p)throws SQLException{p.setLong(1,id);return p.executeQuery();}
    public Entrega activar(long id,long actor,boolean reenviar)throws SQLException {
        try(Connection c=obtenerConexion()){c.setAutoCommit(false);try{
            String correo,nombre,codigo,corporativo,secreto=null;
            try(PreparedStatement p=c.prepareStatement("SELECT * FROM usuario WHERE id_usuario=? FOR UPDATE");ResultSet r=usuario(c,id,p)){
                if(!r.next())throw new IllegalArgumentException("El usuario no existe.");
                boolean primera=r.getTimestamp("fecha_primera_activacion")==null;
                boolean pendiente=r.getInt("requiere_cambio")==1&&r.getInt("credenciales_enviadas")==0;
                if(reenviar&&!pendiente)throw new IllegalArgumentException("El reenvío solo está disponible si falló la entrega inicial.");
                correo=r.getString("correo_personal");nombre=r.getString("nombre_completo");codigo=r.getString("codigo_usuario");corporativo=r.getString("correo");
                if(primera||pendiente){
                    secreto=SeguridadAcceso.aleatorio().substring(0,20)+"aA7!";
                    try(PreparedStatement u=c.prepareStatement("UPDATE usuario SET estado=1,fecha_primera_activacion=COALESCE(fecha_primera_activacion,?),hash_contrasena=?,requiere_cambio=1,credenciales_enviadas=0,version_sesion=version_sesion+1 WHERE id_usuario=?")){u.setTimestamp(1,Timestamp.valueOf(ahora()));u.setString(2,PasswordHash.crear(secreto));u.setLong(3,id);u.executeUpdate();}
                    invalidarTokens(c,id);
                }else try(PreparedStatement u=c.prepareStatement("UPDATE usuario SET estado=1 WHERE id_usuario=?")){u.setLong(1,id);u.executeUpdate();}
            }
            evento(c,id,actor,secreto==null?"CUENTA_REACTIVADA":"PRIMER_ACCESO_GENERADO");c.commit();
            return secreto==null?null:new Entrega(id,correo,nombre,codigo,corporativo,secreto);
        }catch(SQLException|RuntimeException e){c.rollback();throw e;}}
    }
    public void confirmarEntrega(long id,String clave)throws SQLException {
         
        try(Connection c=obtenerConexion()){c.setAutoCommit(false);try{try(PreparedStatement p=c.prepareStatement("SELECT hash_contrasena FROM usuario WHERE id_usuario=? FOR UPDATE")){p.setLong(1,id);try(ResultSet r=p.executeQuery()){if(!r.next()||!PasswordHash.coincide(clave,r.getString(1))){c.rollback();return;}}}try(PreparedStatement u=c.prepareStatement("UPDATE usuario SET credenciales_enviadas=1 WHERE id_usuario=?")){u.setLong(1,id);u.executeUpdate();}c.commit();}catch(SQLException|RuntimeException ex){c.rollback();throw ex;}}
    }
    public Entrega recuperar(String identificador,Long actor,boolean asistida,String motivo)throws SQLException {
        try(Connection c=obtenerConexion()){c.setAutoCommit(false);try{
            long id;String correo,nombre,codigo,corporativo;
            try(PreparedStatement p=c.prepareStatement("SELECT * FROM usuario WHERE (LOWER(correo)=LOWER(?) OR LOWER(codigo_usuario)=LOWER(?)) FOR UPDATE")){
                p.setString(1,identificador);p.setString(2,identificador);try(ResultSet r=p.executeQuery()){
                    if(!r.next()||r.getTimestamp("fecha_primera_activacion")==null||(!asistida&&r.getInt("estado")!=1)){c.rollback();return null;}
                    id=r.getLong("id_usuario");correo=r.getString("correo_personal");nombre=r.getString("nombre_completo");codigo=r.getString("codigo_usuario");corporativo=r.getString("correo");
                }
            }
            if(correo==null||correo.isBlank()){c.rollback();return null;}
            try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM recuperacion_acceso WHERE id_usuario=? AND creado_en>? LIMIT 1")){p.setLong(1,id);p.setTimestamp(2,Timestamp.valueOf(ahora().minusMinutes(1)));try(ResultSet r=p.executeQuery()){if(r.next()){c.rollback();return null;}}}
            if(asistida){
                ProteccionAdministrador.validar(c,id,0,0);
                if(actor==null||motivo==null||motivo.isBlank()||motivo.length()>2000)throw new IllegalArgumentException("Registra cómo verificaste la identidad y los datos de recuperación previamente conocidos.");
                try(PreparedStatement p=c.prepareStatement("UPDATE usuario SET estado=0,version_sesion=version_sesion+1 WHERE id_usuario=?")){p.setLong(1,id);p.executeUpdate();}
                try(PreparedStatement p=c.prepareStatement("INSERT INTO baja_registro(entidad,registro_id,accion,motivo,realizado_por) VALUES('usuario',?,'RECUPERACION_ASISTIDA',?,?)")){p.setLong(1,id);p.setString(2,motivo);p.setLong(3,actor);p.executeUpdate();}
            }
            invalidarTokens(c,id);String token=SeguridadAcceso.aleatorio();LocalDateTime fecha=ahora();
            try(PreparedStatement p=c.prepareStatement("INSERT INTO recuperacion_acceso(id_usuario,token_hash,creado_en,vence_en,asistida) VALUES(?,?,?,?,?)")){p.setLong(1,id);p.setString(2,PasswordHash.sha256(token));p.setTimestamp(3,Timestamp.valueOf(fecha));p.setTimestamp(4,Timestamp.valueOf(fecha.plusMinutes(15)));p.setBoolean(5,asistida);p.executeUpdate();}
            evento(c,id,actor,asistida?"RECUPERACION_ASISTIDA_SOLICITADA":"RECUPERACION_SOLICITADA");c.commit();return new Entrega(id,correo,nombre,codigo,corporativo,token);
        }catch(SQLException|RuntimeException e){c.rollback();throw e;}}
    }
    public boolean tokenValido(String token)throws SQLException{return usuarioDelToken(token)!=null;}
    public Long usuarioDelToken(String token)throws SQLException{
        if(token==null||!token.matches("[A-Za-z0-9_-]{43}"))return null;
        try(Connection c=obtenerConexion();PreparedStatement p=c.prepareStatement("SELECT t.id_usuario FROM recuperacion_acceso t JOIN usuario u ON u.id_usuario=t.id_usuario WHERE t.token_hash=? AND t.utilizado_en IS NULL AND t.vence_en>? AND (u.estado=1 OR t.asistida=1)")){p.setString(1,PasswordHash.sha256(token));p.setTimestamp(2,Timestamp.valueOf(ahora()));try(ResultSet r=p.executeQuery()){return r.next()?r.getLong(1):null;}}
    }
    public Entrega restablecer(String token,String clave)throws SQLException{return restablecer(token,clave,null);}
    public Entrega restablecer(String token,String clave,Long cuentaConectada)throws SQLException{
        if(token==null||!token.matches("[A-Za-z0-9_-]{43}"))throw new IllegalArgumentException("El enlace no es válido o ha vencido. Solicita uno nuevo.");
        try(Connection c=obtenerConexion()){c.setAutoCommit(false);try{
            long id;
            try(PreparedStatement p=c.prepareStatement("SELECT id_usuario FROM recuperacion_acceso WHERE token_hash=?")){p.setString(1,PasswordHash.sha256(token));try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("El enlace no es válido o ha vencido.");id=r.getLong(1);}}

            Entrega entrega;
            try(PreparedStatement p=c.prepareStatement("SELECT * FROM usuario WHERE id_usuario=? FOR UPDATE");ResultSet r=usuario(c,id,p)){
                if(!r.next())throw new IllegalArgumentException("La cuenta no está disponible.");
                entrega=new Entrega(id,r.getString("correo_personal"),r.getString("nombre_completo"),r.getString("codigo_usuario"),r.getString("correo"),"");
                try(PreparedStatement t=c.prepareStatement("SELECT asistida FROM recuperacion_acceso WHERE token_hash=? AND utilizado_en IS NULL AND vence_en>? FOR UPDATE")){t.setString(1,PasswordHash.sha256(token));t.setTimestamp(2,Timestamp.valueOf(ahora()));try(ResultSet tr=t.executeQuery()){if(!tr.next()||(r.getInt("estado")!=1&&!tr.getBoolean(1)))throw new IllegalArgumentException("El enlace no es válido o ha vencido.");}}
            }
            pe.edu.pucp.oceanlink.servicios.SesionAjenaException.validar(cuentaConectada,id);guardarClave(c,id,clave);evento(c,id,null,"CONTRASENA_RESTABLECIDA");c.commit();return entrega;
        }catch(SQLException|RuntimeException e){c.rollback();throw e;}}
    }
    public Entrega cambiar(long id,long version,String actual,String nueva)throws SQLException {
        try(Connection c=obtenerConexion()){c.setAutoCommit(false);try{
            Entrega entrega;
            try(PreparedStatement p=c.prepareStatement("SELECT * FROM usuario WHERE id_usuario=? FOR UPDATE");ResultSet r=usuario(c,id,p)){
                if(!r.next()||r.getInt("estado")!=1||r.getLong("version_sesion")!=version)throw new IllegalArgumentException("Inicia sesión nuevamente para cambiar la contraseña.");
                if(!PasswordHash.coincide(actual,r.getString("hash_contrasena")))throw new IllegalArgumentException("La contraseña actual no es correcta.");
                if(PasswordHash.coincide(nueva,r.getString("hash_contrasena")))throw new IllegalArgumentException("Elige una contraseña diferente a la actual.");
                entrega=new Entrega(id,r.getString("correo_personal"),r.getString("nombre_completo"),r.getString("codigo_usuario"),r.getString("correo"),"");
            }
            guardarClave(c,id,nueva);evento(c,id,id,"CONTRASENA_CAMBIADA");c.commit();return entrega;
        }catch(SQLException|RuntimeException e){c.rollback();throw e;}}
    }
    private static void guardarClave(Connection c,long id,String clave)throws SQLException{
        try(PreparedStatement p=c.prepareStatement("UPDATE usuario SET hash_contrasena=?,requiere_cambio=0,credenciales_enviadas=1,version_sesion=version_sesion+1 WHERE id_usuario=?")){p.setString(1,PasswordHash.crear(clave));p.setLong(2,id);p.executeUpdate();}invalidarTokens(c,id);
    }
}
