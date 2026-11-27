package pe.edu.pucp.oceanlink.presentacion;
import java.util.*;
import java.util.regex.*;

public final class CambiosIncidencia {
 private CambiosIncidencia(){}
 public static List<String[]> visibles(List<String[]> cambios,List<String[]> catalogo){
  Map<String,String> codigos=new HashMap<>();for(String[] fila:catalogo)codigos.put(fila[0],fila[1]);
  List<String[]> out=new ArrayList<>();
  for(String[] original:cambios){String[] fila=original.clone();for(int i=2;i<4;i++){
   String texto=fila[i];Matcher linea=Pattern.compile("(?m)^Segmentos: ([0-9, \\[\\]]+)$").matcher(texto);
   StringBuffer normalizado=new StringBuffer();while(linea.find()){
    Matcher ids=Pattern.compile("[0-9]+").matcher(linea.group(1));List<String> nombres=new ArrayList<>();while(ids.find())nombres.add(codigos.getOrDefault(ids.group(),"Segmento sin referencia"));
    linea.appendReplacement(normalizado,Matcher.quoteReplacement("Segmentos: "+String.join(", ",nombres)));
   }linea.appendTail(normalizado);texto=normalizado.toString();
   for(String nivel:List.of("BAJA","MEDIA","ALTA","CRITICA"))texto=texto.replace("Severidad: "+nivel,"Severidad: "+Etiquetas.todas().get(nivel));
   fila[i]=texto;
  }out.add(fila);}return out;
 }
}
