package pe.edu.pucp.oceanlink.presentacion;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CambiosIncidenciaTest {
 @Test void auditoriaAnteriorUsaCodigosRealesEnAmbosFormatos(){
  List<String[]> cambios=Collections.singletonList(new String[]{"fecha","autor","Severidad: ALTA\nSegmentos: 10","Severidad: CRITICA\nSegmentos: [10]"});
  var visibles=CambiosIncidencia.visibles(cambios,Collections.singletonList(new String[]{"10","SEG-0029"}));
  assertTrue(visibles.get(0)[2].contains("Segmentos: SEG-0029"));assertTrue(visibles.get(0)[3].contains("Segmentos: SEG-0029"));assertTrue(cambios.get(0)[2].contains("Segmentos: 10"));
 }
}
