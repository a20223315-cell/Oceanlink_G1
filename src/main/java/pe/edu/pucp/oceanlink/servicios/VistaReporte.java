package pe.edu.pucp.oceanlink.servicios;
import java.util.*;import jakarta.servlet.http.HttpSession;
public record VistaReporte(String tipo,String desde,String hasta,long segmento,List<String> columnas,List<String[]> filas) implements java.io.Serializable {
 public VistaReporte{columnas=List.copyOf(columnas);filas=filas.stream().map(String[]::clone).toList();}
 @SuppressWarnings("unchecked") private static Map<String,VistaReporte> vistas(HttpSession s){var data=s.getAttribute("reporteVistas");if(data instanceof Map)return (Map<String,VistaReporte>)data;var map=new LinkedHashMap<String,VistaReporte>();s.setAttribute("reporteVistas",map);return map;}
 public static String conservar(HttpSession s,VistaReporte v){synchronized(s){var map=vistas(s);while(map.size()>=10)map.remove(map.keySet().iterator().next());String id=UUID.randomUUID().toString();map.put(id,v);return id;}}
 public static VistaReporte buscar(HttpSession s,String id){synchronized(s){return vistas(s).get(id);}}
}
