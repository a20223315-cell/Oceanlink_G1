package pe.edu.pucp.oceanlink.servicios;

import java.time.LocalDateTime;

import java.util.Set;

public final class PoliticaIncidencia {
 private PoliticaIncidencia() {}
 public static boolean permiteSeveridad(String fase){return Set.of("DETECTADA","EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION").contains(fase);}
 public static void validarEdicion(String fase,boolean descripcion,boolean segmentos,boolean severidad,String motivo){
  if(!"DETECTADA".equals(fase)&&(descripcion||segmentos))throw new IllegalArgumentException("El reporte y sus segmentos se conservan desde el inicio del analisis. Registra informacion adicional en la bitacora.");
  if(severidad&&!permiteSeveridad(fase))throw new IllegalArgumentException("La severidad se conserva cuando el servicio ya esta restaurado.");
  if(severidad&&!"DETECTADA".equals(fase)&&(motivo==null||motivo.isBlank()))throw new IllegalArgumentException("Indica el motivo del cambio de severidad.");
 }
 public static void validarProgramacion(LocalDateTime fecha,LocalDateTime ahora,String motivo){
  if(fecha==null||fecha.isBefore(ahora.minusMinutes(1)))throw new IllegalArgumentException("El inicio previsto debe ser ahora o una fecha futura.");
  if(motivo==null||motivo.isBlank())throw new IllegalArgumentException("Describe el trabajo previsto o el motivo de reprogramacion.");
 }
 public static void validarInicio(LocalDateTime previsto,LocalDateTime ahora,String motivo){
  if(previsto!=null&&ahora.isBefore(previsto)&&(motivo==null||motivo.isBlank()))throw new IllegalArgumentException("Indica el motivo para iniciar antes de la fecha prevista.");
 }
}
