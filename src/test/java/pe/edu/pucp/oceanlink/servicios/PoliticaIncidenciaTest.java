package pe.edu.pucp.oceanlink.servicios;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDateTime;
class PoliticaIncidenciaTest {
 @Test void reporteEditableSoloAlDetectar(){
  assertDoesNotThrow(()->PoliticaIncidencia.validarEdicion("DETECTADA",true,true,true,""));
  for(String fase:new String[]{"EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA","CERRADA","ANULADA"}){
   assertThrows(IllegalArgumentException.class,()->PoliticaIncidencia.validarEdicion(fase,true,false,false,"motivo"));
   assertThrows(IllegalArgumentException.class,()->PoliticaIncidencia.validarEdicion(fase,false,true,false,"motivo"));
  }
 }
 @Test void severidadNecesitaJustificacionYNoCambiaTrasRestaurar(){
  for(String fase:new String[]{"EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION"}){
   assertThrows(IllegalArgumentException.class,()->PoliticaIncidencia.validarEdicion(fase,false,false,true,""));
   assertDoesNotThrow(()->PoliticaIncidencia.validarEdicion(fase,false,false,true,"Evaluacion tecnica"));
  }
  assertThrows(IllegalArgumentException.class,()->PoliticaIncidencia.validarEdicion("RESTAURADA",false,false,true,"motivo"));
 }
 @Test void programacionEInicioRealSonDistintos(){
  var now=LocalDateTime.of(2026,11,25,16,0);var before=now.minusMinutes(20);
  assertThrows(IllegalArgumentException.class,()->PoliticaIncidencia.validarProgramacion(before,now,"motivo"));
  assertThrows(IllegalArgumentException.class,()->PoliticaIncidencia.validarProgramacion(null,now,"motivo"));
  assertDoesNotThrow(()->PoliticaIncidencia.validarProgramacion(now,now,"Reparacion inmediata"));
  assertDoesNotThrow(()->PoliticaIncidencia.validarProgramacion(now.plusDays(1),now,"Trabajo previsto"));
  assertThrows(IllegalArgumentException.class,()->PoliticaIncidencia.validarInicio(now.plusDays(1),now,""));
  assertDoesNotThrow(()->PoliticaIncidencia.validarInicio(now.plusDays(1),now,"Ventana adelantada por emergencia"));
  assertDoesNotThrow(()->PoliticaIncidencia.validarInicio(before,now,""));
  assertDoesNotThrow(()->PoliticaIncidencia.validarInicio(null,now,""));
 }
}
