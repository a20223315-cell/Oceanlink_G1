package pe.edu.pucp.oceanlink.daos;

import java.sql.*;

public final class ProteccionAdministrador {
    private ProteccionAdministrador(){}
    public static void validar(Connection c,long id,long nuevoRol,int nuevoEstado)throws SQLException{
        long admin;
        try(var p=c.prepareStatement("SELECT id_rol FROM rol WHERE codigo_rol='ADMIN' FOR UPDATE");var r=p.executeQuery()){
            if(!r.next())throw new SQLException("No existe el rol administrador.");admin=r.getLong(1);
        }
        if(nuevoRol==admin&&nuevoEstado==1)return;
        try(var p=c.prepareStatement("SELECT id_rol,estado FROM usuario WHERE id_usuario=?")){
            p.setLong(1,id);try(var r=p.executeQuery()){if(!r.next()||r.getLong(1)!=admin||r.getInt(2)!=1)return;}
        }
        try(var p=c.prepareStatement("SELECT COUNT(*) FROM usuario WHERE id_rol=? AND estado=1 AND id_usuario<>?")){
            p.setLong(1,admin);p.setLong(2,id);try(var r=p.executeQuery()){
                r.next();if(r.getInt(1)==0)throw new IllegalArgumentException("Debe conservarse al menos un administrador activo. Activa otro administrador antes de continuar.");
            }
        }
    }
}
