package pe.edu.pucp.oceanlink.servicios;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class IntentosLoginTest{
 static class Reloj extends Clock{long tiempo=0;public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return Instant.ofEpochMilli(tiempo);}public long millis(){return tiempo;}}
 @Test void limiteVenceSinBloquearLaCuentaPermanentemente(){var reloj=new Reloj();var control=new IntentosLogin(reloj);for(int i=0;i<10;i++)assertTrue(control.permitir("local","USR-1"));assertFalse(control.permitir("local","usr-1"));reloj.tiempo=900001;assertTrue(control.permitir("local","usr-1"));}
 @Test void exitoRestableceContadorDeLaCuenta(){var control=new IntentosLogin();for(int i=0;i<10;i++)assertTrue(control.permitir("local","USR-1"));control.exito("local","USR-1");assertTrue(control.permitir("local","USR-1"));assertTrue(control.permitir("otro","USR-1"));}
}
