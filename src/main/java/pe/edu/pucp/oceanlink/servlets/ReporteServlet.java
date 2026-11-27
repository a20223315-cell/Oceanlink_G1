package pe.edu.pucp.oceanlink.servlets;

import pe.edu.pucp.oceanlink.daos.Codigos;
import pe.edu.pucp.oceanlink.daos.Conexion;
import pe.edu.pucp.oceanlink.daos.DetalleDAO;
import pe.edu.pucp.oceanlink.validaciones.Entrada;
import pe.edu.pucp.oceanlink.presentacion.Etiquetas;
import pe.edu.pucp.oceanlink.presentacion.Pantallas;
import pe.edu.pucp.oceanlink.daos.ReporteContenido;
import pe.edu.pucp.oceanlink.beans.Usuario;
import jakarta.servlet.*;import jakarta.servlet.annotation.WebServlet;import jakarta.servlet.http.*;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.format.*;
import org.apache.commons.csv.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import pe.edu.pucp.oceanlink.daos.ReporteContenido.Reporte;
import java.sql.*;import java.io.IOException;import java.util.*;import java.time.*;
@WebServlet("/ReporteServlet")
@jakarta.servlet.annotation.MultipartConfig(maxFileSize=5L*1024*1024,maxRequestSize=20L*1024*1024,fileSizeThreshold=0)
public class ReporteServlet extends HttpServlet{
 protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        HttpSession sesion = r.getSession(false);
        s.setHeader("Cache-Control", "no-store");
        s.setHeader("Pragma", "no-cache");
        s.setDateHeader("Expires", 0);
        if (sesion == null || !(sesion.getAttribute("usuarioSesion") instanceof Usuario usuarioAutenticado) || usuarioAutenticado.getId() <= 0) {
            s.sendRedirect(r.getContextPath() + "/LoginServlet");
            return;
        }
        mostrar(r,s,false);}
 protected void doPost(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        HttpSession sesion = r.getSession(false);
        s.setHeader("Cache-Control", "no-store");
        s.setHeader("Pragma", "no-cache");
        s.setDateHeader("Expires", 0);
        if (sesion == null || !(sesion.getAttribute("usuarioSesion") instanceof Usuario usuarioAutenticado) || usuarioAutenticado.getId() <= 0) {
            s.sendRedirect(r.getContextPath() + "/LoginServlet");
            return;
        }
        if(r.getContentType()!=null && r.getContentType().toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) { importar(r,s,usuarioAutenticado);return; }
        mostrar(r,s,true);}
 private void importar(HttpServletRequest r,HttpServletResponse s,Usuario usuario)throws IOException,ServletException {
   if(!"SUPERVISOR".equals(usuario.getRolCodigo())){s.sendError(403);return;}
   List<Reporte> reportes=new ArrayList<>();
   Collection<Part> partes=List.of();
   try {
     partes=r.getParts();int archivos=0;
     for(Part parte:partes)if("archivos".equals(parte.getName())&&parte.getSubmittedFileName()!=null&&parte.getSize()>0){
       if(++archivos>20)throw new IllegalArgumentException("Selecciona como máximo 20 archivos.");
       try(var in=parte.getInputStream()){reportes.addAll(leer(in,parte.getSubmittedFileName()));}
       validarLote(reportes);
     }
     validarLote(reportes);
     int cantidad=ReporteContenido.importar(reportes,usuario.getId());
     r.getSession().setAttribute("flashExito",cantidad+" reporte(s) importado(s) correctamente.");
   }catch(IllegalArgumentException ex){r.getSession().setAttribute("flashError",ex.getMessage());}
   catch(SQLException|IOException|ServletException|RuntimeException ex){log("Error al importar reportes",ex);r.getSession().setAttribute("flashError","No se importaron los reportes. Verifica el formato, tamaño y criterios de los archivos.");}
   finally {for(Part parte:partes)try{parte.delete();}catch(IOException ex){log("No se pudo eliminar archivo temporal",ex);}}
   s.sendRedirect(r.getContextPath()+"/ConsultaServlet?vista=reportes&menu=sup");
 }
 private void mostrar(HttpServletRequest r,HttpServletResponse s,boolean guardar)throws ServletException,IOException{
  r.setAttribute("menu","sup");r.setAttribute("rol","Supervisor");r.setAttribute("titulo","Reporte operativo");r.setAttribute("etiquetas",Etiquetas.todas());Pantallas.perfil(r);
  try{
   String tipo=Objects.toString(r.getParameter("tipo"),"OPERACION_GENERAL"),desde=Objects.toString(r.getParameter("desde"),LocalDate.now(ZoneId.of("America/Lima")).minusDays(30).toString()),hasta=Objects.toString(r.getParameter("hasta"),LocalDate.now(ZoneId.of("America/Lima")).toString());long segmento=Entrada.opcional(r,"segmento");
   if(r.getParameter("id")!=null){List<String[]> data=DetalleDAO.filas("SELECT tipo,DATE_FORMAT(fecha_inicio,'%Y-%m-%d'),DATE_FORMAT(fecha_fin,'%Y-%m-%d'),COALESCE(id_segmento,0) FROM reporte_generado WHERE id_reporte=?",Entrada.id(r,"id"));if(data.isEmpty()){s.sendError(404);return;}tipo=data.get(0)[0];desde=data.get(0)[1];hasta=data.get(0)[2];segmento=Long.parseLong(data.get(0)[3]);}
   String vistaToken=r.getParameter("vistaPrevia");pe.edu.pucp.oceanlink.servicios.VistaReporte vista=null;
   if(vistaToken!=null&&r.getParameter("id")==null){vista=pe.edu.pucp.oceanlink.servicios.VistaReporte.buscar(r.getSession(),vistaToken);if(vista==null){s.sendError(410,"La vista previa vencio. Genere una nueva consulta.");return;}tipo=vista.tipo();desde=vista.desde();hasta=vista.hasta();segmento=vista.segmento();}
   LocalDate start=LocalDate.parse(desde),end=LocalDate.parse(hasta);if(end.isBefore(start))throw new IllegalArgumentException();
   String sql;List<String> columnas;
   switch(tipo){
    case "INCIDENCIAS":columnas=List.of("Codigo","Segmentos y estaciones","Severidad","Estado","Deteccion","Inicio previsto reparacion","Inicio real reparacion","Restauracion","Cierre","Descripcion","Registrado por","Resultado","Bitacora","Servicios y clientes (captura)","Referencia de impacto");sql="SELECT i.codigo_incidencia,(SELECT GROUP_CONCAT(CONCAT(seg.codigo_segmento,': ',o.nombre,' - ',d.nombre) ORDER BY seg.id_segmento SEPARATOR '; ') FROM incidencia_segmento x JOIN segmento seg ON seg.id_segmento=x.id_segmento JOIN estacion o ON o.id_estacion=seg.id_estacion_origen JOIN estacion d ON d.id_estacion=seg.id_estacion_destino WHERE x.id_incidencia=i.id_incidencia),i.severidad,i.fase,i.fecha_deteccion,i.inicio_reparacion_previsto,i.inicio_reparacion_real,i.fecha_restauracion,i.fecha_cierre,i.descripcion,u.nombre_completo,COALESCE(i.resultado,''),(SELECT GROUP_CONCAT(CONCAT(a.fecha,' | ',a.fase,' | ',autor.nombre_completo,': ',a.observacion) ORDER BY a.fecha,a.id_observacion SEPARATOR '\n') FROM observacion_incidencia a JOIN usuario autor ON autor.id_usuario=a.registrado_por WHERE a.id_incidencia=i.id_incidencia),(SELECT contenido FROM impacto_captura p WHERE p.entidad='incidencia' AND p.registro_id=i.id_incidencia ORDER BY version DESC LIMIT 1),(SELECT MAX(capturado_en) FROM impacto_captura p WHERE p.entidad='incidencia' AND p.registro_id=i.id_incidencia) FROM incidencia i JOIN usuario u ON u.id_usuario=i.creado_por WHERE DATE(i.fecha_deteccion) BETWEEN ? AND ? AND (?=0 OR EXISTS(SELECT 1 FROM incidencia_segmento x WHERE x.id_incidencia=i.id_incidencia AND x.id_segmento=?))";break;
    case "MANTENIMIENTOS":columnas=List.of("Codigo","Infraestructura","Tipo","Estado","Inicio programado","Fin programado","Inicio real","Cierre","Descripcion","Resultado","Condicion final","Registrado por","Bitacora","Servicios y clientes (captura)","Referencia de impacto");sql="SELECT m.codigo_mantenimiento,COALESCE(CONCAT(e.codigo_estacion,': ',e.nombre),CONCAT(seg.codigo_segmento,': ',o.nombre,' - ',d.nombre)),t.nombre,m.fase,m.inicio_programado,m.fin_programado,m.inicio_real,m.fecha_cierre,m.descripcion,COALESCE(m.resultado,''),m.condicion_final,u.nombre_completo,(SELECT GROUP_CONCAT(CONCAT(a.fecha,' | ',a.tipo_actividad,' | ',autor.nombre_completo,': ',a.descripcion) ORDER BY a.fecha,a.id_actividad SEPARATOR '\n') FROM actividad_mantenimiento a JOIN usuario autor ON autor.id_usuario=a.registrado_por WHERE a.id_mantenimiento=m.id_mantenimiento),(SELECT contenido FROM impacto_captura p WHERE p.entidad='mantenimiento' AND p.registro_id=m.id_mantenimiento ORDER BY version DESC LIMIT 1),(SELECT MAX(capturado_en) FROM impacto_captura p WHERE p.entidad='mantenimiento' AND p.registro_id=m.id_mantenimiento) FROM mantenimiento m JOIN tipo_mantenimiento t ON t.id_tipo_mantenimiento=m.id_tipo_mantenimiento JOIN usuario u ON u.id_usuario=m.creado_por LEFT JOIN estacion e ON e.id_estacion=m.id_estacion LEFT JOIN segmento seg ON seg.id_segmento=m.id_segmento LEFT JOIN estacion o ON o.id_estacion=seg.id_estacion_origen LEFT JOIN estacion d ON d.id_estacion=seg.id_estacion_destino WHERE DATE(m.inicio_programado) BETWEEN ? AND ? AND (?=0 OR EXISTS(SELECT 1 FROM segmento z WHERE z.id_segmento=? AND (m.id_segmento=z.id_segmento OR m.id_estacion IN(z.id_estacion_origen,z.id_estacion_destino))))";break;
    case "SERVICIOS_CLIENTES":columnas=List.of("Servicio","Cliente","Capacidad (Tbps)","Estado");sql="SELECT v.codigo_servicio,c.razon_social,v.capacidad_contratada_tbps,v.estado FROM servicio v JOIN solicitud_capacidad sol ON sol.id_solicitud=v.id_solicitud JOIN cliente c ON c.id_cliente=sol.id_cliente WHERE DATE(COALESCE(v.fecha_activacion,sol.fecha_solicitud)) BETWEEN ? AND ? AND (?=0 OR EXISTS(SELECT 1 FROM servicio_segmento x WHERE x.id_servicio=v.id_servicio AND x.id_segmento=?))";break;
    case "CAPACIDAD_CLIENTES":columnas=List.of("Cliente","Servicios activos","Capacidad contratada (Tbps)");sql="SELECT c.razon_social,COUNT(*),SUM(v.capacidad_contratada_tbps) FROM servicio v JOIN solicitud_capacidad sol ON sol.id_solicitud=v.id_solicitud JOIN cliente c ON c.id_cliente=sol.id_cliente WHERE v.estado='ACTIVO' AND DATE(v.fecha_activacion) BETWEEN ? AND ? AND (?=0 OR EXISTS(SELECT 1 FROM servicio_segmento x WHERE x.id_servicio=v.id_servicio AND x.id_segmento=?)) GROUP BY c.id_cliente,c.razon_social";break;
    case "OPERACION_GENERAL":columnas=List.of("Área","Código","Estado","Fecha");sql="WITH criterios AS (SELECT CAST(? AS DATE) desde,CAST(? AS DATE) hasta,? segmento,? alcance) SELECT 'Incidencia',i.codigo_incidencia,i.fase,DATE_FORMAT(i.fecha_deteccion,'%d/%m/%Y %H:%i') FROM incidencia i CROSS JOIN criterios c WHERE DATE(i.fecha_deteccion) BETWEEN c.desde AND c.hasta AND (c.segmento=0 OR EXISTS(SELECT 1 FROM incidencia_segmento x WHERE x.id_incidencia=i.id_incidencia AND x.id_segmento=c.segmento)) UNION ALL SELECT 'Mantenimiento',m.codigo_mantenimiento,m.fase,DATE_FORMAT(m.inicio_programado,'%d/%m/%Y %H:%i') FROM mantenimiento m CROSS JOIN criterios c WHERE DATE(m.inicio_programado) BETWEEN c.desde AND c.hasta AND (c.segmento=0 OR EXISTS(SELECT 1 FROM segmento z WHERE z.id_segmento=c.segmento AND (m.id_segmento=z.id_segmento OR m.id_estacion IN(z.id_estacion_origen,z.id_estacion_destino)))) UNION ALL SELECT 'Servicio',v.codigo_servicio,v.estado,DATE_FORMAT(v.fecha_activacion,'%d/%m/%Y %H:%i') FROM servicio v CROSS JOIN criterios c WHERE DATE(v.fecha_activacion) BETWEEN c.desde AND c.hasta AND (c.segmento=0 OR EXISTS(SELECT 1 FROM servicio_segmento x WHERE x.id_servicio=v.id_servicio AND x.id_segmento=c.segmento))";break;
    case "CAPACIDAD_UTILIZACION":case "INDICADORES_HISTORICOS":columnas=List.of("Segmento","Fecha","Total (Tbps)","Utilizada (Tbps)","Reservada (Tbps)");sql="SELECT s.codigo_segmento,h.fecha,h.capacidad_total_tbps,h.capacidad_utilizada_tbps,h.capacidad_reservada_tbps FROM historial_capacidad_segmento h JOIN segmento s ON s.id_segmento=h.id_segmento WHERE DATE(h.fecha) BETWEEN ? AND ? AND (?=0 OR h.id_segmento=?) ORDER BY h.fecha";break;
    default:throw new IllegalArgumentException();
   }
   sql += tipo.equals("CAPACIDAD_UTILIZACION")||tipo.equals("INDICADORES_HISTORICOS") ? ",s.id_segmento" : " ORDER BY 1";
   boolean guardado=r.getParameter("id")!=null&&ReporteContenido.cargar(r,Entrada.id(r,"id"));
   List<String[]> rows=new ArrayList<>();if(guardado){
    @SuppressWarnings("unchecked") List<String> colsGuardadas=(List<String>)r.getAttribute("columnas");
    @SuppressWarnings("unchecked") List<String[]> filasGuardadas=(List<String[]>)r.getAttribute("filas");
    columnas=colsGuardadas;rows=filasGuardadas;
   }else if(vista!=null){columnas=vista.columnas();rows=new ArrayList<>(vista.filas());}else try(Connection c=Conexion.abrir();PreparedStatement ps=c.prepareStatement(sql)){ps.setString(1,desde);ps.setString(2,hasta);ps.setLong(3,segmento);ps.setLong(4,segmento);try(ResultSet rs=ps.executeQuery()){while(rs.next()){String[] row=new String[columnas.size()];boolean impacto=tipo.equals("INCIDENCIAS")||tipo.equals("MANTENIMIENTOS");int normales=impacto?row.length-2:row.length;for(int i=0;i<normales;i++)row[i]=rs.getString(i+1);if(impacto){row[normales]=pe.edu.pucp.oceanlink.daos.ImpactoHistorico.resumen(rs.getBytes(normales+1));row[normales+1]=Objects.toString(rs.getString(normales+2),"Sin captura original");}rows.add(row);}}}
   if(r.getParameter("id")==null){if(vistaToken==null)vistaToken=pe.edu.pucp.oceanlink.servicios.VistaReporte.conservar(r.getSession(),new pe.edu.pucp.oceanlink.servicios.VistaReporte(tipo,desde,hasta,segmento,columnas,rows));r.setAttribute("vistaPrevia",vistaToken);}
   if(guardar){if(!(r.getAttribute("perfil") instanceof Usuario usuario)){s.sendError(400);return;}try(Connection c=Conexion.abrir()){ReporteContenido.preparar(c);c.setAutoCommit(false);try(PreparedStatement ps=c.prepareStatement("INSERT INTO reporte_generado(codigo_reporte,tipo,id_segmento,fecha_inicio,fecha_fin,generado_por) VALUES(?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){ps.setString(1,"REP-"+UUID.randomUUID().toString().substring(0,12));ps.setString(2,tipo);if(segmento==0)ps.setNull(3,Types.BIGINT);else ps.setLong(3,segmento);ps.setString(4,desde+" 00:00:00");ps.setString(5,hasta+" 23:59:59");ps.setLong(6,usuario.getId());ps.executeUpdate();try(ResultSet key=ps.getGeneratedKeys()){key.next();Codigos.asignar(c,"reporte_generado","id_reporte","codigo_reporte",key.getLong(1),"REP");ReporteContenido.guardar(c,key.getLong(1),columnas,rows);c.commit();s.sendRedirect(r.getContextPath()+"/ReporteServlet?id="+key.getLong(1));return;}}}}
   for(String[] row:rows)for(int i=0;i<row.length;i++)row[i]=pe.edu.pucp.oceanlink.presentacion.FechasReporte.visible(row[i]);r.setAttribute("tituloReporte",Map.of("INCIDENCIAS","Incidencias","MANTENIMIENTOS","Mantenimientos","SERVICIOS_CLIENTES","Servicios y clientes","OPERACION_GENERAL","Operación general","CAPACIDAD_UTILIZACION","Capacidad y utilización","CAPACIDAD_CLIENTES","Capacidad contratada por cliente","INDICADORES_HISTORICOS","Indicadores históricos").get(tipo));r.setAttribute("periodoReporte",start.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" - "+end.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));r.setAttribute("columnas",columnas);r.setAttribute("filas",rows);r.setAttribute("tipoReporte",tipo);r.setAttribute("desdeReporte",desde);r.setAttribute("hastaReporte",hasta);r.setAttribute("segmentoReporte",segmento);if(r.getParameter("id")!=null&&!guardado)r.setAttribute("reporteAnterior",true);@SuppressWarnings("unchecked") List<String[]> visibles=(List<String[]>)r.getAttribute("filas");for(String[] row:visibles)for(int i=0;i<row.length;i++)row[i]=pe.edu.pucp.oceanlink.presentacion.FechasReporte.visible(row[i]);if("xlsx".equals(r.getParameter("formato"))){
    @SuppressWarnings("unchecked") List<String> cols=(List<String>)r.getAttribute("columnas");
    @SuppressWarnings("unchecked") List<String[]> datos=(List<String[]>)r.getAttribute("filas");
    var labels=Etiquetas.todas();List<String[]> exportados=new ArrayList<>();
    for(String[] original:datos){String[] fila=original.clone();for(int i=0;i<fila.length;i++)if((cols.get(i).equals("Estado")||cols.get(i).equals("Severidad"))&&labels.containsKey(fila[i]))fila[i]=labels.get(fila[i]);exportados.add(fila);}
    s.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    s.setHeader("Content-Disposition","attachment; filename=\"OceanLink-"+tipo+"-"+desde+"-"+hasta+".xlsx\"");
    pe.edu.pucp.oceanlink.servicios.ExcelReporte.escribir(s.getOutputStream(),cols,exportados,Map.of("Tipo",tipo,"Desde",desde,"Hasta",hasta,"Alcance",segmento==0?"Toda la red":"Segmento ID "+segmento));return;
   }
   r.getRequestDispatcher("/WEB-INF/views/reporte.jsp").forward(r,s);
  }catch(SQLException|IllegalArgumentException ex){log("Error en reporte",ex);r.setAttribute("error","Revisa el periodo: la fecha inicial debe ser anterior o igual a la final.");r.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(r,s);}
 }

    private static final Set<String> TIPOS=Set.of("OPERACION_GENERAL","CAPACIDAD_UTILIZACION","INCIDENCIAS",
        "MANTENIMIENTOS","SERVICIOS_CLIENTES","CAPACIDAD_CLIENTES","INDICADORES_HISTORICOS");
    private static final int MAX_REPORTES=20, MAX_FILAS=10000;

    private static List<Reporte> leer(InputStream in,String nombre) throws IOException {
        List<Reporte> reportes=new ArrayList<>();
        String ext=nombre.toLowerCase(Locale.ROOT);
        if(ext.endsWith(".csv")) {
            String texto=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            if(texto.startsWith("\uFEFF"))texto=texto.substring(1);
            char sep=texto.stripLeading().toUpperCase(Locale.ROOT).startsWith("REPORTE;")?';':',';
            List<List<String>> filas=new ArrayList<>();
            try(CSVParser parser=CSVFormat.DEFAULT.builder().setDelimiter(sep).build().parse(new StringReader(texto))) {
                for(CSVRecord registro:parser){List<String> fila=new ArrayList<>();registro.forEach(fila::add);agregar(filas,fila);}
            }
            bloques(filas,reportes);
        } else if(ext.endsWith(".xlsx")) {
            try(Workbook libro=new XSSFWorkbook(in)) {
                DataFormatter formato=new DataFormatter(Locale.ROOT);
                Sheet datos=libro.getSheet("Reporte OceanLink"), criterios=libro.getSheet("Criterios");
                if(datos!=null && criterios!=null) {
                    Map<String,String> meta=new HashMap<>();
                    for(List<String> fila:hoja(criterios,formato))if(fila.size()>=2)meta.put(fila.get(0).trim().toLowerCase(Locale.ROOT),fila.get(1));
                    List<List<String>> tabla=hoja(datos,formato);
                    String alcance=meta.get("alcance");if(alcance==null)throw error("Falta el alcance en Criterios.");
                    List<String> cab=Arrays.asList("REPORTE",meta.get("tipo"),meta.get("desde"),meta.get("hasta"),alcance);
                    if(tabla.isEmpty())throw error("La hoja de reporte está vacía.");
                    reportes.add(crear(cab,tabla.get(0),tabla.subList(1,tabla.size())));
                } else {
                    for(Sheet sheet:libro){List<List<String>> tabla=hoja(sheet,formato);if(!tabla.isEmpty())bloques(tabla,reportes);}
                }
            }
        } else throw error("Solo se admiten archivos CSV y XLSX.");
        validarLote(reportes);return reportes;
    }
    private static void agregar(List<List<String>> filas,List<String> fila){
        if(fila.size()>100)throw error("Máximo 100 columnas por fila.");
        for(String celda:fila)if(celda.length()>10000)throw error("Una celda supera los 10000 caracteres.");
        if(fila.stream().allMatch(String::isBlank))return;
        if(filas.size()>=MAX_FILAS+MAX_REPORTES*2)throw error("Demasiadas filas en el archivo.");
        filas.add(fila);
    }
    private static List<List<String>> hoja(Sheet hoja,DataFormatter formato){
        List<List<String>> filas=new ArrayList<>();
        for(Row row:hoja){List<String> fila=new ArrayList<>();int n=row.getLastCellNum();if(n>100)throw error("Máximo 100 columnas por fila.");
            for(int i=0;i<n;i++){Cell c=row.getCell(i);String valor="";
                if(c!=null){if(c.getCellType()==CellType.FORMULA)throw error("Reemplaza las fórmulas por sus valores antes de importar.");
                    if(c.getCellType()==CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
                        LocalDateTime fecha=c.getLocalDateTimeCellValue();valor=fecha.toLocalTime().equals(LocalTime.MIDNIGHT)?fecha.toLocalDate().toString():fecha.toString();
                    }else valor=formato.formatCellValue(c);}
                fila.add(valor);}
            agregar(filas,fila);
        }return filas;
    }
    private static boolean marcador(List<String> fila){return !fila.isEmpty()&&"REPORTE".equalsIgnoreCase(fila.get(0).trim());}
    private static void bloques(List<List<String>> tabla,List<Reporte> salida){
        int i=0;while(i<tabla.size()){
            List<String> meta=tabla.get(i++);if(!marcador(meta)||i>=tabla.size())throw error("Cada reporte debe comenzar con REPORTE,tipo,desde,hasta,segmento y una fila de encabezados.");
            List<String> columnas=tabla.get(i++);int inicio=i;while(i<tabla.size()&&!marcador(tabla.get(i)))i++;
            if(salida.size()>=MAX_REPORTES)throw error("Máximo 20 reportes por importación.");
            salida.add(crear(meta,columnas,tabla.subList(inicio,i)));
        }
    }
    private static Reporte crear(List<String> meta,List<String> encabezados,List<List<String>> datos){
        if(meta.size()<5 || meta.subList(0,5).stream().anyMatch(Objects::isNull))throw error("Faltan criterios del reporte.");
        String tipo=meta.get(1).trim().toUpperCase(Locale.ROOT);if(!TIPOS.contains(tipo))throw error("Tipo de reporte no reconocido: "+tipo);
        LocalDate desde=fecha(meta.get(2)),hasta=fecha(meta.get(3));if(hasta.isBefore(desde)||desde.getYear()<1000||hasta.getYear()>9999)throw error("Periodo inválido.");
        String segmento=meta.get(4).trim();if(segmento.isEmpty())throw error("Indica el segmento o TODA LA RED.");
        List<String> columnas=new ArrayList<>(encabezados);while(!columnas.isEmpty()&&columnas.get(columnas.size()-1).isBlank())columnas.remove(columnas.size()-1);
        columnas.replaceAll(String::trim);if(columnas.isEmpty()||columnas.stream().anyMatch(String::isBlank)||new HashSet<>(columnas).size()!=columnas.size())throw error("Encabezados vacíos o duplicados.");
        List<String[]> filas=new ArrayList<>();for(List<String> dato:datos){int n=columnas.size();if(dato.size()>n&&dato.subList(n,dato.size()).stream().anyMatch(v->!v.isBlank()))throw error("Una fila tiene más valores que encabezados.");String[] fila=new String[n];Arrays.fill(fila,"");for(int j=0;j<Math.min(n,dato.size());j++)fila[j]=dato.get(j);filas.add(fila);}
        return new Reporte(tipo,desde,hasta,segmento,List.copyOf(columnas),List.copyOf(filas));
    }
    private static LocalDate fecha(String texto){try{return LocalDate.parse(texto.trim());}catch(DateTimeException e){try{return LocalDate.parse(texto.trim(),DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT));}catch(DateTimeException ex){throw error("Usa fechas AAAA-MM-DD o DD/MM/AAAA.");}}}
    private static void validarLote(List<Reporte> lista){
        if(lista.isEmpty()||lista.size()>MAX_REPORTES)throw error("Importa entre 1 y 20 reportes.");
        long filas=0, caracteres=0;for(Reporte reporte:lista){filas+=reporte.filas().size();for(String[] fila:reporte.filas())for(String v:fila)caracteres+=v.length();}
        if(filas>MAX_FILAS||caracteres>5000000)throw error("El lote supera 10000 filas o 5 millones de caracteres.");
    }
    private static IllegalArgumentException error(String mensaje){return new IllegalArgumentException(mensaje);}
}
