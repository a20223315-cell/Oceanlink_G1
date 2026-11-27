package pe.edu.pucp.oceanlink.presentacion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FiltroEstadosSolicitudTest {
    @Test void ausenciaDeSeleccionIncluyeTodos(){
        assertEquals("TODAS",FiltroEstadosSolicitud.normalizar(null));
        assertEquals("TODAS",FiltroEstadosSolicitud.normalizar(""));
        assertEquals("TODAS",FiltroEstadosSolicitud.normalizar("TODAS"));
    }
    @Test void permiteCombinarSinDuplicadosYConOrdenEstable(){
        assertEquals("APROBADA,PROVISIONADA",FiltroEstadosSolicitud.normalizar("PROVISIONADA,APROBADA,APROBADA"));
        assertEquals("RECHAZADA,CANCELADA,ANULADA",FiltroEstadosSolicitud.normalizar("ANULADA,CANCELADA,RECHAZADA"));
    }
    @Test void rechazaValoresDesconocidosYCombinacionesIncompletas(){
        assertThrows(IllegalArgumentException.class,()->FiltroEstadosSolicitud.normalizar("APROBADA,OTRO"));
        assertThrows(IllegalArgumentException.class,()->FiltroEstadosSolicitud.normalizar("APROBADA,"));
        assertThrows(IllegalArgumentException.class,()->FiltroEstadosSolicitud.normalizar("TODAS,ACTIVA"));
    }
    @Test void conservaCompatibilidadConEnlacesAnteriores(){
        assertEquals("APROBADA,PROVISIONADA",FiltroEstadosSolicitud.normalizar("EN_PREPARACION"));
        assertEquals("ACTIVA",FiltroEstadosSolicitud.normalizar("ACTIVAS"));
    }
}
