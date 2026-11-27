package pe.edu.pucp.oceanlink.presentacion;

import java.util.*;

public final class FiltroEstadosOperativos {
    private FiltroEstadosOperativos(){}
    public static String incidencias(String valor){return normalizar(valor,List.of("DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA"));}
    public static String mantenimientos(String valor){return normalizar(valor,List.of("PROGRAMADO","EN_PROGRESO"));}
    private static String normalizar(String valor,List<String> permitidos){
        if(valor==null||valor.isBlank()||"TODAS".equals(valor))return "";
        Set<String> seleccion=new HashSet<>(Arrays.asList(valor.split(",",-1)));
        if(!permitidos.containsAll(seleccion))throw new IllegalArgumentException("Selecciona etapas activas válidas. Los registros finalizados se consultan en el historial.");
        return String.join(",",permitidos.stream().filter(seleccion::contains).toList());
    }
}
