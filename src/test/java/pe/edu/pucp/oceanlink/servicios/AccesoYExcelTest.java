package pe.edu.pucp.oceanlink.servicios;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;

class AccesoYExcelTest {
    @Test void passwordSaltYCompatibilidad(){
        String password="Una frase segura para Oceanlink 2026";
        String first=PasswordHash.crear(password),second=PasswordHash.crear(password);
        assertNotEquals(first,second);assertTrue(PasswordHash.coincide(password,first));assertFalse(PasswordHash.coincide("Otra contraseña",first));
        assertTrue(PasswordHash.coincide(password,PasswordHash.sha256(password)));assertFalse(PasswordHash.coincide(null,first));
        assertFalse(PasswordHash.coincide(password,"pbkdf2$99999999$a$b"));assertFalse(PasswordHash.coincide(password,"hash inválido"));
    }
    @Test void tokensYValidacion(){
        String a=SeguridadAcceso.aleatorio(),b=SeguridadAcceso.aleatorio();assertNotEquals(a,b);assertTrue(a.matches("[A-Za-z0-9_-]{43}"));
        assertThrows(IllegalArgumentException.class,()->SeguridadAcceso.validarClave("corta","corta"));
        assertThrows(IllegalArgumentException.class,()->SeguridadAcceso.validarClave("Frase segura 2026","Distinta 2026"));
        assertDoesNotThrow(()->SeguridadAcceso.validarClave("Frase segura 2026","Frase segura 2026"));
    }
    @Test void excelEsLibroRealConTodasLasFilasYTextoSeguro()throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        List<String[]> filas=new ArrayList<>();for(int i=0;i<75;i++)filas.add(new String[]{"INC-"+i,"Descripción de Perú & <red>","1.5000","=HYPERLINK(\"https://ejemplo.invalid\")"});
        ExcelReporte.escribir(bytes,List.of("Código","Descripción","Capacidad (Tbps)","Resultado"),filas);
        Map<String,byte[]> entries=new HashMap<>();try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))){for(ZipEntry e;(e=zip.getNextEntry())!=null;)entries.put(e.getName(),zip.readAllBytes());}
        assertTrue(entries.containsKey("[Content_Types].xml"));assertTrue(entries.containsKey("xl/workbook.xml"));
        var factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);
        for(byte[] xml:entries.values())assertNotNull(factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml)));
        String sheet=new String(entries.get("xl/worksheets/sheet1.xml"),StandardCharsets.UTF_8);
        assertTrue(sheet.contains("INC-74"));assertTrue(sheet.contains("&amp; &lt;red&gt;"));assertTrue(sheet.contains("t=\"n\"><v>1.5000</v>"));
        assertFalse(sheet.contains("<f>"));assertTrue(sheet.contains("inlineStr"));assertTrue(sheet.contains("A1:D76"));
    }
}
