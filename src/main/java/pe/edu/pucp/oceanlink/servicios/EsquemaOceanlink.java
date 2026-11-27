package pe.edu.pucp.oceanlink.servicios;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebListener;
import pe.edu.pucp.oceanlink.daos.Conexion;
import java.sql.*;

 
@WebListener
public class EsquemaOceanlink implements ServletContextListener {
    private static void columna(Connection c, String tabla, String nombre, String ddl) throws SQLException {
        try (ResultSet r = c.getMetaData().getColumns(c.getCatalog(), null, tabla, nombre)) {
            if (r.next()) return;
        }
        try (Statement s = c.createStatement()) { s.executeUpdate("ALTER TABLE " + tabla + " ADD COLUMN " + nombre + " " + ddl); }
    }
    private static void prepararAuditoria(Connection c)throws SQLException{
        columna(c,"incidencia","inicio_reparacion_previsto","DATETIME NULL");
        columna(c,"incidencia","inicio_reparacion_real","DATETIME NULL");
        columna(c,"observacion_incidencia","tipo_evento","VARCHAR(40) NOT NULL DEFAULT 'REGISTRO_HISTORICO'");
        columna(c,"incidencia","revision","BIGINT NOT NULL DEFAULT 0");
        columna(c,"mantenimiento","revision","BIGINT NOT NULL DEFAULT 0");
        try(var check=c.createStatement();var r=check.executeQuery("SELECT 1 FROM esquema_version WHERE version='20261119-reservas'")){
            if(!r.next()){
                try(var p=c.prepareStatement("UPDATE solicitud_segmento x JOIN solicitud_capacidad r ON r.id_solicitud=x.id_solicitud JOIN estado_solicitud_capacidad e ON e.id_estado_solicitud=r.id_estado_solicitud SET x.fecha_reserva=COALESCE(r.fecha_solicitud,CURRENT_TIMESTAMP) WHERE e.nombre='APROBADA' AND x.fecha_reserva IS NULL")){p.executeUpdate();}
                try(var version=c.createStatement()){version.executeUpdate("INSERT INTO esquema_version(version) VALUES('20261119-reservas')");}
            }
        }
        pe.edu.pucp.oceanlink.daos.ImpactoHistorico.preparar(c);
        try(var s=c.createStatement()){
         s.executeUpdate("CREATE TABLE IF NOT EXISTS incidencia_edicion(id_edicion BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,id_incidencia BIGINT UNSIGNED NOT NULL,autor BIGINT UNSIGNED NOT NULL,fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,anterior MEDIUMTEXT NOT NULL,nuevo MEDIUMTEXT NOT NULL,FOREIGN KEY(id_incidencia) REFERENCES incidencia(id_incidencia)) ENGINE=InnoDB");
         try(var rs=s.executeQuery("SELECT 1 FROM esquema_version WHERE version='20261119-auditoria'")){if(rs.next())return;}
         s.executeUpdate("ALTER TABLE reporte_generado MODIFY tipo ENUM('OPERACION_GENERAL','CAPACIDAD_UTILIZACION','INCIDENCIAS','MANTENIMIENTOS','SERVICIOS_CLIENTES','INDICADORES_HISTORICOS','CAPACIDAD_CLIENTES') NOT NULL");
         s.executeUpdate("INSERT INTO esquema_version VALUES('20261119-auditoria',CURRENT_TIMESTAMP)");
        }
    }
    @Override public void contextInitialized(ServletContextEvent event) {
        try (Connection c = Conexion.abrir(); Statement s = c.createStatement()) {
            if (!("oceanlink".equals(c.getCatalog()) || ("true".equals(System.getenv("OCEANLINK_TEST_MODE")) && c.getCatalog().startsWith("oceanlink_test_")))) throw new SQLException("La aplicación debe usar la base oceanlink.");
            try(ResultSet lock=s.executeQuery("SELECT GET_LOCK('oceanlink.migracion',30)")){if(!lock.next()||lock.getInt(1)!=1)throw new SQLException("Otra migración está en curso. Intente iniciar nuevamente.");}
            try {
                s.executeUpdate("CREATE TABLE IF NOT EXISTS esquema_version (version VARCHAR(40) PRIMARY KEY, aplicada_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP)");
                try (ResultSet r = s.executeQuery("SELECT 1 FROM esquema_version WHERE version='20261118-flujos'")) { if (r.next()) { prepararAuditoria(c); return; } }
                columna(c,"usuario","requiere_cambio","TINYINT NOT NULL DEFAULT 0");
                columna(c,"usuario","version_sesion","BIGINT NOT NULL DEFAULT 0");
                columna(c,"usuario","credenciales_enviadas","TINYINT NOT NULL DEFAULT 1");
                s.executeUpdate("UPDATE usuario SET credenciales_enviadas=0 WHERE id_usuario>0 AND fecha_primera_activacion IS NULL");
                s.executeUpdate("ALTER TABLE mantenimiento MODIFY fase ENUM('PROGRAMADO','EN_PROGRESO','FINALIZADO','CANCELADO') NOT NULL DEFAULT 'PROGRAMADO'");
                s.executeUpdate("ALTER TABLE incidencia MODIFY fase ENUM('DETECTADA','EN_ANALISIS','REPARACION_PROGRAMADA','EN_REPARACION','RESTAURADA','CERRADA','ANULADA') NOT NULL DEFAULT 'DETECTADA'");
                s.executeUpdate("ALTER TABLE observacion_incidencia MODIFY fase ENUM('DETECTADA','EN_ANALISIS','REPARACION_PROGRAMADA','EN_REPARACION','RESTAURADA','CERRADA','ANULADA') NOT NULL");
                s.executeUpdate("INSERT IGNORE INTO estado_solicitud_capacidad(nombre) VALUES ('CANCELADA'),('ANULADA')");
                s.executeUpdate("CREATE TABLE IF NOT EXISTS baja_registro (id_baja BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, entidad VARCHAR(30) NOT NULL, registro_id BIGINT UNSIGNED NOT NULL, accion VARCHAR(30) NOT NULL, motivo VARCHAR(2000) NOT NULL, realizado_por BIGINT UNSIGNED NOT NULL, fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(realizado_por) REFERENCES usuario(id_usuario), INDEX ix_baja_registro(entidad,registro_id))");
                s.executeUpdate("CREATE TABLE IF NOT EXISTS recuperacion_acceso (id_recuperacion BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, id_usuario BIGINT UNSIGNED NOT NULL, token_hash CHAR(64) NOT NULL UNIQUE, creado_en DATETIME NOT NULL, vence_en DATETIME NOT NULL, utilizado_en DATETIME NULL, FOREIGN KEY(id_usuario) REFERENCES usuario(id_usuario), INDEX ix_recuperacion_usuario(id_usuario,creado_en))");
                columna(c,"recuperacion_acceso","asistida","TINYINT NOT NULL DEFAULT 0");
                s.executeUpdate("ALTER TABLE estacion MODIFY condicion_operativa ENUM('OPERATIVA','DEGRADADA','EN_MANTENIMIENTO','FUERA_SERVICIO') NOT NULL DEFAULT 'OPERATIVA'");
                s.executeUpdate("UPDATE estacion e SET condicion_operativa='EN_MANTENIMIENTO' WHERE e.id_estacion>0 AND EXISTS(SELECT 1 FROM mantenimiento m WHERE m.id_estacion=e.id_estacion AND m.fase='EN_PROGRESO')");
                s.executeUpdate("UPDATE segmento e SET condicion_operativa='EN_MANTENIMIENTO' WHERE e.id_segmento>0 AND EXISTS(SELECT 1 FROM mantenimiento m WHERE m.id_segmento=e.id_segmento AND m.fase='EN_PROGRESO')");
                columna(c,"mantenimiento","condicion_final","VARCHAR(30) NULL");
                s.executeUpdate("CREATE TABLE IF NOT EXISTS acceso_evento (id_evento BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, id_usuario BIGINT UNSIGNED NOT NULL, actor_id BIGINT UNSIGNED NULL, evento VARCHAR(80) NOT NULL, fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(id_usuario) REFERENCES usuario(id_usuario), FOREIGN KEY(actor_id) REFERENCES usuario(id_usuario))");
                s.executeUpdate("INSERT INTO esquema_version(version) VALUES('20261118-flujos')");
                prepararAuditoria(c);
            } finally { s.execute("SELECT RELEASE_LOCK('oceanlink.migracion')"); }
            event.getServletContext().log("Migración aplicada, conservando los datos existentes.");
        } catch (SQLException e) { throw new IllegalStateException("No se pudo preparar el esquema de Oceanlink",e); }
    }
}
