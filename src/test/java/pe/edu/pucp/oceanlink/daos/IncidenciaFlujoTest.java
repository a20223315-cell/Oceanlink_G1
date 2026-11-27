package pe.edu.pucp.oceanlink.daos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IncidenciaFlujoTest {
 @Test void registroSiempreDetectado(){assertDoesNotThrow(()->IncidenciaDAO.validarTransicion("DETECTADA","DETECTADA",true));assertThrows(IllegalArgumentException.class,()->IncidenciaDAO.validarTransicion("DETECTADA","EN_ANALISIS",true));}
 @Test void respetaTodasLasEtapas(){String[] fases={"DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA","CERRADA"};for(int i=0;i<5;i++){String actual=fases[i],siguiente=fases[i+1];assertDoesNotThrow(()->IncidenciaDAO.validarTransicion(actual,siguiente,false));assertDoesNotThrow(()->IncidenciaDAO.validarTransicion(actual,actual,false));}assertThrows(IllegalArgumentException.class,()->IncidenciaDAO.validarTransicion("DETECTADA","EN_REPARACION",false));assertThrows(IllegalArgumentException.class,()->IncidenciaDAO.validarTransicion("RESTAURADA","EN_ANALISIS",false));}
 @Test void terminalesYDesconocidosNoSeEditan(){for(String fase:new String[]{"CERRADA","ANULADA","OTRA"})assertThrows(IllegalArgumentException.class,()->IncidenciaDAO.validarTransicion(fase,fase,false));}
}
