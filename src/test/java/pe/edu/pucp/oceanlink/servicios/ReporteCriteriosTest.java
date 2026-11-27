package pe.edu.pucp.oceanlink.servicios;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
import pe.edu.pucp.oceanlink.presentacion.FechasReporte;
class ReporteCriteriosTest {
 @Test void exportacionVaciaConservaCriterios() throws Exception {
  var out=new ByteArrayOutputStream();
  ExcelReporte.escribir(out,List.of("Codigo"),List.of(),Map.of("Alcance","SEG-0001","Desde","2026-11-01"));
  var entries=new HashMap<String,String>();
  try(var z=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){for(ZipEntry e;(e=z.getNextEntry())!=null;)entries.put(e.getName(),new String(z.readAllBytes(),StandardCharsets.UTF_8));}
  assertTrue(entries.get("xl/workbook.xml").contains("Criterios"));
  assertTrue(entries.get("xl/worksheets/sheet2.xml").contains("SEG-0001"));
  assertTrue(entries.get("xl/_rels/workbook.xml.rels").contains("worksheets/sheet2.xml"));
 }
 @Test void fechasSinConversionDeZona(){
  assertEquals("25/11/2026 15:30",FechasReporte.visible("2026-11-25 15:30:00.0"));
  assertEquals("25/11/2026 15:30",FechasReporte.visible("2026-11-25T15:30:00"));
  assertEquals("Sin captura original",FechasReporte.visible("Sin captura original"));
 }
}
