package pe.edu.pucp.oceanlink.servicios;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import pe.edu.pucp.oceanlink.beans.Solicitud;
import java.math.BigDecimal;
class SolicitudRevisionTest {
 @Test void revisionDetectaCambiosDeDatosEstadoYRuta(){
  Solicitud s=new Solicitud();s.setId(1);s.setEstado("EN_EVALUACION");s.setCapacidad(new BigDecimal("1.0000"));s.setRuta("1,2");
  String initial=s.getRevision();assertEquals(initial,s.getRevision());
  s.setObservacion("Evaluacion actualizada");assertNotEquals(initial,s.getRevision());
  String modified=s.getRevision();s.setRuta("2,1");assertNotEquals(modified,s.getRevision());
  modified=s.getRevision();s.setEstado("APROBADA");assertNotEquals(modified,s.getRevision());
 }
}