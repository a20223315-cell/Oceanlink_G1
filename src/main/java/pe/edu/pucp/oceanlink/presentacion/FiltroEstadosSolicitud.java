package pe.edu.pucp.oceanlink.presentacion;

import java.util.*;

public final class FiltroEstadosSolicitud {
    private static final List<String> ESTADOS=List.of("REGISTRADA","EN_EVALUACION","PENDIENTE_CAPACIDAD","APROBADA","PROVISIONADA","ACTIVA","RECHAZADA","CANCELADA","ANULADA");
    private FiltroEstadosSolicitud(){}
    public static String normalizar(String valor){
        if(valor==null||valor.isBlank()||"TODAS".equals(valor))return "TODAS";
        String compatible=switch(valor){case "POR_ATENDER"->"REGISTRADA,EN_EVALUACION,PENDIENTE_CAPACIDAD";case "EN_PREPARACION"->"APROBADA,PROVISIONADA";case "ACTIVAS"->"ACTIVA";case "ARCHIVADAS"->"RECHAZADA,CANCELADA,ANULADA";default->valor;};
        Set<String> seleccion=new HashSet<>(Arrays.asList(compatible.split(",",-1)));
        if(!ESTADOS.containsAll(seleccion))throw new IllegalArgumentException("Selecciona estados de solicitud válidos.");
        return String.join(",",ESTADOS.stream().filter(seleccion::contains).toList());
    }
}
