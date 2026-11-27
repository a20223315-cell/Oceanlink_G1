package pe.edu.pucp.oceanlink.servicios;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

 
public final class ExcelReporte {
    private ExcelReporte() { }
    private static String xml(String v){return Objects.toString(v,"").replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]","").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    private static void archivo(ZipOutputStream z,String name,String value)throws IOException{z.putNextEntry(new ZipEntry(name));z.write(value.getBytes(StandardCharsets.UTF_8));z.closeEntry();}
    private static String columna(int n){String s="";for(n++;n>0;n=(n-1)/26)s=(char)('A'+(n-1)%26)+s;return s;}
    private static void fila(Writer out,int numero,List<String> values,List<String> headers,boolean cabecera)throws IOException{
        out.write("<row r=\""+numero+"\">");for(int i=0;i<values.size();i++){
            String value=Objects.toString(values.get(i),"");
            boolean numeric=!cabecera&&headers.get(i).contains("Tbps")&&value.matches("-?\\d+(\\.\\d+)?");
            String ref=columna(i)+numero;
            if(numeric)out.write("<c r=\""+ref+"\" t=\"n\"><v>"+value+"</v></c>");
            else out.write("<c r=\""+ref+"\" t=\"inlineStr\" s=\""+(cabecera?"1":"0")+"\"><is><t xml:space=\"preserve\">"+xml(value)+"</t></is></c>");
        }out.write("</row>");
    }
    public static void escribir(OutputStream stream,List<String> headers,List<String[]> rows)throws IOException{escribir(stream,headers,rows,java.util.Map.of());} public static void escribir(OutputStream stream,List<String> headers,List<String[]> rows,Map<String,String> criterios)throws IOException{
        if(rows.size()>1048575)throw new IllegalArgumentException("El reporte excede el límite de filas de Excel. Reduce el periodo.");
        try(ZipOutputStream z=new ZipOutputStream(stream,StandardCharsets.UTF_8)){
            archivo(z,"[Content_Types].xml","<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/><Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
            archivo(z,"_rels/.rels","<?xml version=\"1.0\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            archivo(z,"xl/workbook.xml","<?xml version=\"1.0\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Reporte OceanLink\" sheetId=\"1\" r:id=\"rId1\"/><sheet name=\"Criterios\" sheetId=\"2\" r:id=\"rId3\"/></sheets></workbook>");
            archivo(z,"xl/_rels/workbook.xml.rels","<?xml version=\"1.0\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/><Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/></Relationships>");
            archivo(z,"xl/styles.xml","<?xml version=\"1.0\"?><styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><name val=\"Calibri\"/><color rgb=\"FF08445A\"/></font></fonts><fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills><borders count=\"1\"><border/></borders><cellStyleXfs count=\"1\"><xf/></cellStyleXfs><cellXfs count=\"2\"><xf fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/><xf fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
            z.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));Writer out=new OutputStreamWriter(z,StandardCharsets.UTF_8);
            out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols>");
            for(int i=0;i<headers.size();i++)out.write("<col min=\""+(i+1)+"\" max=\""+(i+1)+"\" width=\""+(headers.get(i).matches("Descripción|Resultado")?60:25)+"\" customWidth=\"1\"/>");
            out.write("</cols><sheetData>");fila(out,1,headers,headers,true);int n=2;for(String[] row:rows)fila(out,n++,Arrays.asList(row),headers,false);
            out.write("</sheetData><autoFilter ref=\"A1:"+columna(headers.size()-1)+(rows.size()+1)+"\"/></worksheet>");out.flush();z.closeEntry();z.putNextEntry(new ZipEntry("xl/worksheets/sheet2.xml"));out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");int metaRow=1;for(var item:criterios.entrySet())fila(out,metaRow++,List.of(item.getKey(),item.getValue()),List.of("Criterio","Valor"),false);out.write("</sheetData></worksheet>");out.flush();z.closeEntry();
        }
    }
}
