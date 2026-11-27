package pe.edu.pucp.oceanlink.presentacion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FiltroEstadosOperativosTest {
    @Test void sinSeleccionConsultaTodosLosActivos(){
        assertEquals("",FiltroEstadosOperativos.incidencias(null));
        assertEquals("",FiltroEstadosOperativos.incidencias("TODAS"));
        assertEquals("",FiltroEstadosOperativos.mantenimientos(""));
    }
    @Test void combinaEtapasSinDuplicarYRespetaElOrden(){
        assertEquals("EN_ANALISIS,RESTAURADA",FiltroEstadosOperativos.incidencias("RESTAURADA,EN_ANALISIS,RESTAURADA"));
        assertEquals("PROGRAMADO,EN_PROGRESO",FiltroEstadosOperativos.mantenimientos("EN_PROGRESO,PROGRAMADO"));
    }
    @Test void estadosFinalesSeConsultanEnHistorial(){
        for(String valor:new String[]{"CERRADA","ANULADA","DETECTADA,CERRADA"})assertThrows(IllegalArgumentException.class,()->FiltroEstadosOperativos.incidencias(valor));
        for(String valor:new String[]{"FINALIZADO","CANCELADO","PROGRAMADO,CANCELADO"})assertThrows(IllegalArgumentException.class,()->FiltroEstadosOperativos.mantenimientos(valor));
    }
    @Test void rechazaValoresDesconocidosOSepardoresIncompletos(){
        assertThrows(IllegalArgumentException.class,()->FiltroEstadosOperativos.incidencias("DETECTADA,"));
        assertThrows(IllegalArgumentException.class,()->FiltroEstadosOperativos.mantenimientos("OTRO"));
    }
}
