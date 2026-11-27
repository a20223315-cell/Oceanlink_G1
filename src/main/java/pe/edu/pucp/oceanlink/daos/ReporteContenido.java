package pe.edu.pucp.oceanlink.daos;

import pe.edu.pucp.oceanlink.daos.Conexion;
import java.sql.*;import java.io.*;import java.util.*;

public final class ReporteContenido {
 public static void preparar(Connection c)throws SQLException{try(Statement s=c.createStatement()){s.executeUpdate("CREATE TABLE IF NOT EXISTS reporte_contenido (id_reporte BIGINT UNSIGNED PRIMARY KEY, contenido LONGBLOB NOT NULL, FOREIGN KEY(id_reporte) REFERENCES reporte_generado(id_reporte)) ENGINE=InnoDB");}}
 public static void guardar(Connection c,long id,List<String> columnas,List<String[]> filas)throws SQLException,IOException{ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(DataOutputStream out=new DataOutputStream(bytes)){out.writeInt(columnas.size());for(String col:columnas)out.writeUTF(col);out.writeInt(filas.size());for(String[] fila:filas)for(String value:fila){byte[] text=Objects.toString(value,"").getBytes(java.nio.charset.StandardCharsets.UTF_8);out.writeInt(text.length);out.write(text);}}try(PreparedStatement ps=c.prepareStatement("INSERT INTO reporte_contenido VALUES(?,?)")){ps.setLong(1,id);ps.setBytes(2,bytes.toByteArray());ps.executeUpdate();}}
 public static boolean cargar(jakarta.servlet.http.HttpServletRequest r,long id)throws SQLException,IOException{try(Connection c=Conexion.abrir()){try(PreparedStatement ps=c.prepareStatement("SELECT contenido FROM reporte_contenido WHERE id_reporte=?")){ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())return false;try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(rs.getBytes(1)))){int n=in.readInt();if(n<1||n>100)throw new IOException("Reporte inválido");List<String> cols=new ArrayList<>();for(int i=0;i<n;i++)cols.add(in.readUTF());int count=in.readInt();if(count<0||count>1000000)throw new IOException("Reporte inválido");List<String[]> rows=new ArrayList<>();for(int i=0;i<count;i++){String[] row=new String[n];for(int k=0;k<n;k++){int len=in.readInt();if(len<0||len>10000000)throw new IOException("Reporte inválido");row[k]=new String(in.readNBytes(len),java.nio.charset.StandardCharsets.UTF_8);}rows.add(row);}r.setAttribute("columnas",cols);r.setAttribute("filas",rows);return true;}}}}catch(SQLSyntaxErrorException ex){if(ex.getErrorCode()==1146)return false;throw ex;}}

    public record Reporte(String tipo, java.time.LocalDate desde, java.time.LocalDate hasta, String segmento,
                          List<String> columnas, List<String[]> filas) {}
    public static int importar(List<Reporte> reportes,long usuario)throws SQLException,IOException {
        try(Connection c=Conexion.abrir()){
            ReporteContenido.preparar(c);c.setAutoCommit(false);
            try(PreparedStatement ps=c.prepareStatement("INSERT INTO reporte_generado(codigo_reporte,tipo,id_segmento,fecha_inicio,fecha_fin,generado_por) VALUES(?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
                for(var reporte:reportes){
                    Long id=segmento(c,reporte.segmento());ps.setString(1,"IMP-"+Codigos.temporal());ps.setString(2,reporte.tipo());
                    if(id==null)ps.setNull(3,Types.BIGINT);else ps.setLong(3,id);
                    ps.setTimestamp(4,Timestamp.valueOf(reporte.desde().atStartOfDay()));ps.setTimestamp(5,Timestamp.valueOf(reporte.hasta().atTime(23,59,59)));ps.setLong(6,usuario);ps.executeUpdate();
                    long generado=Codigos.insertado(ps);Codigos.asignar(c,"reporte_generado","id_reporte","codigo_reporte",generado,"IMP");
                    ReporteContenido.guardar(c,generado,reporte.columnas(),reporte.filas());
                }c.commit();return reportes.size();
            }catch(SQLException|IOException|RuntimeException e){c.rollback();throw e;}
        }
    }
    private static Long segmento(Connection c,String texto)throws SQLException {
        if(texto.equalsIgnoreCase("TODA LA RED")||texto.equals("0"))return null;
        String valor=texto.replaceFirst("(?i)^Segmento ID\\s+", "").trim();boolean numerico=valor.matches("[0-9]{1,18}");
        try(PreparedStatement ps=c.prepareStatement(numerico?"SELECT id_segmento FROM segmento WHERE id_segmento=?":"SELECT id_segmento FROM segmento WHERE codigo_segmento=?")){
            if(numerico)ps.setLong(1,Long.parseLong(valor));else ps.setString(1,valor);
            try(ResultSet rs=ps.executeQuery()){if(rs.next())return rs.getLong(1);}
        }throw new IllegalArgumentException("No existe el segmento indicado: "+texto);
    }
}
