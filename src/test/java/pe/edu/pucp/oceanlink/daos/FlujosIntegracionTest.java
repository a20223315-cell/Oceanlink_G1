package pe.edu.pucp.oceanlink.daos;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;
import pe.edu.pucp.oceanlink.beans.*;
import pe.edu.pucp.oceanlink.servicios.*;
import jakarta.servlet.*;
import java.lang.reflect.Proxy;
import java.sql.*;
import java.time.*;
import java.util.*;

 
@EnabledIfSystemProperty(named="oceanlink.integration",matches="true")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="OCEANLINK_TEST_MODE",matches="true")
class FlujosIntegracionTest {
    final Map<String,Object> sesionReporte=new HashMap<>();
    final List<Long> serviciosPrueba=new ArrayList<>();
    long admin,estacionA,estacionB,segmento,usuario;
    List<Long> mantenimientos=new ArrayList<>(),solicitudes=new ArrayList<>(),incidencias=new ArrayList<>(),reportes=new ArrayList<>();
    String tag="V2T"+UUID.randomUUID().toString().replace("-","").substring(0,8);
    Connection abrir()throws SQLException{return DaoBase.obtenerConexion();}
    long insertar(String sql,Object... args)throws SQLException{try(Connection c=abrir();PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){r.next();return r.getLong(1);}}}
    void ejecutar(String sql,Object... args)throws SQLException{try(Connection c=abrir();PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);p.executeUpdate();}}
    String dato(String sql,Object... args)throws SQLException{try(Connection c=abrir();PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);try(ResultSet r=p.executeQuery()){return r.next()?r.getString(1):null;}}}
    @BeforeEach void preparar()throws Exception{
        try(var c=abrir()){assertTrue(c.getCatalog().startsWith("oceanlink_test_"),"Las integraciones solo se ejecutan en una base de prueba separada");}

        ServletContext context=(ServletContext)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{ServletContext.class},(p,m,a)->null);
        new EsquemaOceanlink().contextInitialized(new ServletContextEvent(context));
        admin=Long.parseLong(dato("SELECT u.id_usuario FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE r.codigo_rol='ADMIN' AND u.estado=1 LIMIT 1"));
        long pais=Long.parseLong(dato("SELECT id_pais FROM pais WHERE codigo_pais='PE'"));
        estacionA=insertar("INSERT INTO estacion(codigo_estacion,nombre,ubicacion,id_pais,capacidad_energia_kw) VALUES(?,?,?, ?,100)",tag+"A",tag+" A","Prueba",pais);
        estacionB=insertar("INSERT INTO estacion(codigo_estacion,nombre,ubicacion,id_pais,capacidad_energia_kw) VALUES(?,?,?, ?,100)",tag+"B",tag+" B","Prueba",pais);
        segmento=insertar("INSERT INTO segmento(codigo_segmento,id_estacion_origen,id_estacion_destino,capacidad_total_tbps) VALUES(?,?,?,10)",tag,estacionA,estacionB);
        usuario=insertar("INSERT INTO usuario(codigo_usuario,nombre_completo,correo,correo_personal,hash_contrasena,telefono,telefono_region,id_rol,id_pais,estado,fecha_ingreso,credenciales_enviadas) VALUES(?,?,?,?,?,'+51911111111','PE',(SELECT id_rol FROM rol WHERE codigo_rol='MAINTENANCE'),?,0,CURRENT_TIMESTAMP,0)",tag,"Prueba, V2",tag+"@oceanlink.pe",tag+"@example.invalid",PasswordHash.crear("Inicial de prueba 2026"),pais);
    }
    Mantenimiento programar()throws Exception{
        Mantenimiento m=new Mantenimiento();m.setTipoId(Long.parseLong(dato("SELECT id_tipo_mantenimiento FROM tipo_mantenimiento LIMIT 1")));m.setSegmentoId(segmento);m.setInicio(LocalDateTime.now().plusDays(1));m.setFin(m.getInicio().plusHours(2));m.setDescripcion("Intervención de prueba "+tag);new MantenimientoDAO().programar(m,admin);mantenimientos.add(m.getId());return m;
    }
    @Test void mantenimientoConcurrenciaYBajaConservanDatos()throws Exception{
        var dao=new MantenimientoDAO();var primero=programar();var segundo=programar();var cancelado=programar();
        assertEquals("OPERATIVO",dato("SELECT condicion_operativa FROM segmento WHERE id_segmento=?",segmento));
        AnulacionDAO.aplicar("mantenimiento",cancelado.getId(),admin,"Programación anulada para prueba");assertEquals("CANCELADO",dao.buscar(cancelado.getId()).getFase());assertFalse(dao.actividades(cancelado.getId()).isEmpty());
        dao.iniciar(primero.getId(),admin);dao.iniciar(segundo.getId(),admin);assertEquals("EN_MANTENIMIENTO",dato("SELECT condicion_operativa FROM segmento WHERE id_segmento=?",segmento));
        assertThrows(IllegalArgumentException.class,()->dao.finalizar(primero.getId(),"Resultado","OPERATIVO",admin));
        dao.registrarActividad(primero.getId(),"Medición óptica",admin);dao.registrarActividad(segundo.getId(),"Verificación",admin);
         
        insertar("INSERT INTO actividad_mantenimiento(id_mantenimiento,tipo_actividad,descripcion,registrado_por) VALUES(?,'Seguimiento','Verificación técnica',?)",primero.getId(),admin);
        assertEquals(2,dao.actividadesTecnicas(primero.getId()));dao.finalizar(primero.getId(),"Mediciones completadas","OPERATIVO",admin);
        assertEquals("EN_MANTENIMIENTO",dato("SELECT condicion_operativa FROM segmento WHERE id_segmento=?",segmento));
        dao.finalizar(segundo.getId(),"Persisten observaciones","DEGRADADO",admin);assertEquals("DEGRADADO",dato("SELECT condicion_operativa FROM segmento WHERE id_segmento=?",segmento));
        assertThrows(IllegalArgumentException.class,()->AnulacionDAO.aplicar("mantenimiento",primero.getId(),admin,"No permitido"));
        assertEquals("FINALIZADO",dao.buscar(primero.getId()).getFase());
    }
    @Test void recuperacionNoActivaCuentaYTokenNoSeReutiliza()throws Exception{
        var dao=new AccesoDAO();var entrega=dao.activar(usuario,admin,false);assertNotNull(entrega);assertTrue(new UsuarioDAO().buscar(usuario).isRequiereCambio());
        var recovery=dao.recuperar(tag,null,false,null);assertNotNull(recovery);assertTrue(dao.tokenValido(recovery.secreto()));
        assertEquals(PasswordHash.sha256(recovery.secreto()),dato("SELECT token_hash FROM recuperacion_acceso WHERE id_usuario=? AND utilizado_en IS NULL",usuario));
        ejecutar("UPDATE usuario SET estado=0,version_sesion=version_sesion+1 WHERE id_usuario=?",usuario);
        assertFalse(dao.tokenValido(recovery.secreto()));assertThrows(IllegalArgumentException.class,()->dao.restablecer(recovery.secreto(),"Nueva frase segura 2026"));
        assertNull(dao.recuperar(tag,null,false,null));assertEquals("0",dato("SELECT estado FROM usuario WHERE id_usuario=?",usuario));
        ejecutar("UPDATE usuario SET estado=1 WHERE id_usuario=?",usuario);dao.restablecer(recovery.secreto(),"Nueva frase segura 2026");assertFalse(dao.tokenValido(recovery.secreto()));
        assertThrows(IllegalArgumentException.class,()->dao.restablecer(recovery.secreto(),"Otra frase segura 2026"));assertFalse(new UsuarioDAO().buscar(usuario).isRequiereCambio());
        assertTrue(PasswordHash.coincide("Nueva frase segura 2026",dato("SELECT hash_contrasena FROM usuario WHERE id_usuario=?",usuario)));
        String hashActual=dato("SELECT hash_contrasena FROM usuario WHERE id_usuario=?",usuario);
        assertNull(dao.activar(usuario,admin,false));assertEquals(hashActual,dato("SELECT hash_contrasena FROM usuario WHERE id_usuario=?",usuario));
        assertTrue(Long.parseLong(dato("SELECT version_sesion FROM usuario WHERE id_usuario=?",usuario))>=2);
        ejecutar("UPDATE recuperacion_acceso SET creado_en=DATE_SUB(creado_en,INTERVAL 2 MINUTE) WHERE id_usuario=?",usuario);
        var assisted=dao.recuperar(tag,admin,true,"Verificado con el titular por canal conocido");assertNotNull(assisted);dao.restablecer(assisted.secreto(),"Acceso recuperado 2026");assertEquals("0",dato("SELECT estado FROM usuario WHERE id_usuario=?",usuario));
    }
    @Test void anulacionMantieneRelacionesYLiberaReserva()throws Exception{
        long cliente=Long.parseLong(dato("SELECT id_cliente FROM cliente WHERE estado=1 LIMIT 1"));
        long solicitud=insertar("INSERT INTO solicitud_capacidad(codigo_solicitud,id_cliente,id_estacion_origen,id_estacion_destino,id_estado_solicitud,capacidad_solicitada_tbps,creado_por) VALUES(?,?,?,?,(SELECT id_estado_solicitud FROM estado_solicitud_capacidad WHERE nombre='PROVISIONADA'),2,?)",tag,cliente,estacionA,estacionB,admin);solicitudes.add(solicitud);
        insertar("INSERT INTO solicitud_segmento(id_solicitud,id_segmento,orden,fecha_reserva) VALUES(?,?,1,CURRENT_TIMESTAMP)",solicitud,segmento);
        try(Connection c=abrir()){assertEquals(0,new java.math.BigDecimal("2").compareTo(CapacidadDAO.ocupada(c,segmento,0,0)));}
        AnulacionDAO.aplicar("solicitud",solicitud,admin,"Se cancela la reserva de prueba");assertEquals("CANCELADA",new SolicitudDAO().buscar(solicitud).getEstado());
        assertEquals("1",dato("SELECT COUNT(*) FROM solicitud_segmento WHERE id_solicitud=?",solicitud));try(Connection c=abrir()){assertEquals(0,CapacidadDAO.ocupada(c,segmento,0,0).signum());}
        long incidencia=insertar("INSERT INTO incidencia(codigo_incidencia,severidad,fecha_deteccion,descripcion,creado_por) VALUES(?,'BAJA',CURRENT_TIMESTAMP,'Prueba de conservación',?)",tag,admin);incidencias.add(incidencia);
        insertar("INSERT INTO incidencia_segmento(id_incidencia,id_segmento) VALUES(?,?)",incidencia,segmento);AnulacionDAO.aplicar("incidencia",incidencia,admin,"Registro duplicado de prueba");
        assertEquals("ANULADA",new IncidenciaDAO().buscar(incidencia).getFase());assertEquals("1",dato("SELECT COUNT(*) FROM incidencia_segmento WHERE id_incidencia=?",incidencia));assertEquals(1,new IncidenciaDAO().observaciones(incidencia).size());
        assertThrows(IllegalArgumentException.class,()->AnulacionDAO.aplicar("segmento",segmento,admin,""));
    }
    @Test void consultasDeTodosLosModulosAceptanFiltrosNuevos()throws Exception{
        assertNotNull(new UsuarioDAO().listar("","",1,10));assertNotNull(new UsuarioDAO().listar("","0",1,10));
        assertNotNull(new EstacionDAO().listar("","",1,10));assertNotNull(new EstacionDAO().listar("","0",1,10));
        assertNotNull(new SegmentoDAO().listar("","",1,10));assertNotNull(new ClienteDAO().listar("","",1,10));
        assertNotNull(new ServicioDAO().listar("","CANCELADO",1,10));assertNotNull(new SolicitudDAO().listar("","ANULADA",1,10));
        assertNotNull(new IncidenciaDAO().listar("","ANULADA",1,10));assertNotNull(new MantenimientoDAO().listar("","CANCELADO",1,10));
    }
    @Test void supervisorConsultaDatosCompartidosYExportaInstantanea()throws Exception{
        long supervisor=Long.parseLong(dato("SELECT u.id_usuario FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE r.codigo_rol='SUPERVISOR' AND u.estado=1 LIMIT 1"));
        String hoy=LocalDate.now(ZoneId.of("America/Lima")).toString();
        long primero=insertar("INSERT INTO incidencia(codigo_incidencia,severidad,fecha_deteccion,descripcion,creado_por) VALUES(?,'BAJA',?,'Prueba de datos compartidos',?)",tag+"I1",hoy+" 10:00:00",admin);incidencias.add(primero);
        insertar("INSERT INTO incidencia_segmento(id_incidencia,id_segmento) VALUES(?,?)",primero,segmento);
        Map<String,String> params=new HashMap<>(Map.of("tipo","INCIDENCIAS","desde",hoy,"hasta",hoy,"segmento",Long.toString(segmento)));
        Map<String,Object> attrs=new HashMap<>();java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        consultarReporte(supervisor,params,attrs,bytes);
        @SuppressWarnings("unchecked") var filas=(List<String[]>)attrs.get("filas");
        assertEquals(1,filas.size());assertEquals(tag+"I1",filas.get(0)[0]);
        for(String tipo:List.of("MANTENIMIENTOS","SERVICIOS_CLIENTES","OPERACION_GENERAL","CAPACIDAD_UTILIZACION","INDICADORES_HISTORICOS","CAPACIDAD_CLIENTES")){
            var otros=new HashMap<>(params);otros.put("tipo",tipo);var resultado=new HashMap<String,Object>();consultarReporte(supervisor,otros,resultado,new java.io.ByteArrayOutputStream());assertNotNull(resultado.get("filas"),tipo);
        }
        long reporte=insertar("INSERT INTO reporte_generado(codigo_reporte,tipo,id_segmento,fecha_inicio,fecha_fin,generado_por) VALUES(?,'INCIDENCIAS',?,?,?,?)",tag,segmento,hoy+" 00:00:00",hoy+" 23:59:59",supervisor);reportes.add(reporte);
        try(Connection c=abrir()){ReporteContenido.preparar(c);@SuppressWarnings("unchecked") var cols=(List<String>)attrs.get("columnas");ReporteContenido.guardar(c,reporte,cols,filas);}
        long segundo=insertar("INSERT INTO incidencia(codigo_incidencia,severidad,fecha_deteccion,descripcion,creado_por) VALUES(?,'BAJA',?,'Nuevo registro después del reporte',?)",tag+"I2",hoy+" 11:00:00",admin);incidencias.add(segundo);
        insertar("INSERT INTO incidencia_segmento(id_incidencia,id_segmento) VALUES(?,?)",segundo,segmento);
        attrs.clear();consultarReporte(supervisor,params,attrs,bytes);assertEquals(2,((List<?>)attrs.get("filas")).size());
        params.put("id",Long.toString(reporte));params.put("formato","xlsx");attrs.clear();consultarReporte(supervisor,params,attrs,bytes);
        assertEquals(1,((List<?>)attrs.get("filas")).size());
        try(var zip=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))){String xml="";for(var entry=zip.getNextEntry();entry!=null;entry=zip.getNextEntry())if(entry.getName().equals("xl/worksheets/sheet1.xml"))xml=new String(zip.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);assertTrue(xml.contains(tag+"I1"));assertFalse(xml.contains(tag+"I2"));}
    }
    void consultarReporte(long supervisor,Map<String,String> params,Map<String,Object> attrs,java.io.ByteArrayOutputStream bytes)throws Exception{
        var titular=new UsuarioDAO().buscar(supervisor);
        var contexto=(ServletContext)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{ServletContext.class},(p,m,a)->null);
        var session=(jakarta.servlet.http.HttpSession)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpSession.class},(p,m,a)->m.getName().equals("getAttribute")?switch((String)a[0]){case "usuarioSesion"->titular;case "rolCodigo"->"SUPERVISOR";case "rolNombre"->"Supervisor";default->sesionReporte.get((String)a[0]);}:m.getName().equals("setAttribute")?sesionReporte.put((String)a[0],a[1]):null);
        var dispatcher=(RequestDispatcher)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{RequestDispatcher.class},(p,m,a)->null);
        var req=(jakarta.servlet.http.HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpServletRequest.class},(p,m,a)->switch(m.getName()){
            case "getMethod"->"GET";case "getProtocol"->"HTTP/1.1";case "getSession"->session;case "getServletContext"->contexto;case "getContextPath"->"/oceanlink";case "getParameter"->params.get((String)a[0]);case "getAttribute"->attrs.get((String)a[0]);case "setAttribute"->{attrs.put((String)a[0],a[1]);yield null;}case "getRequestDispatcher"->dispatcher;case "getDateHeader"->-1L;default->null;
        });
        var stream=new ServletOutputStream(){public boolean isReady(){return true;}public void setWriteListener(WriteListener l){}public void write(int b){bytes.write(b);}};
        var res=(jakarta.servlet.http.HttpServletResponse)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpServletResponse.class},(p,m,a)->{if(m.getName().equals("sendError"))fail("Error del reporte: "+Arrays.toString(a));return m.getName().equals("getOutputStream")?stream:null;});
        new pe.edu.pucp.oceanlink.servlets.ReporteServlet().service((ServletRequest)req,(ServletResponse)res);
    }
    @Test void gruposFiltranYConservanLosEstadosOriginales()throws Exception{
        long cliente=Long.parseLong(dato("SELECT id_cliente FROM cliente WHERE estado=1 LIMIT 1"));
        for(String estado:List.of("REGISTRADA","PROVISIONADA","ACTIVA","ANULADA")){
            long id=insertar("INSERT INTO solicitud_capacidad(codigo_solicitud,id_cliente,id_estacion_origen,id_estacion_destino,id_estado_solicitud,capacidad_solicitada_tbps,creado_por) VALUES(?,?,?,?,(SELECT id_estado_solicitud FROM estado_solicitud_capacidad WHERE nombre=?),1,?)",tag+solicitudes.size(),cliente,estacionA,estacionB,estado,admin);solicitudes.add(id);
        }
        var dao=new SolicitudDAO();var esperados=Map.of("POR_ATENDER","REGISTRADA","EN_PREPARACION","PROVISIONADA","ACTIVAS","ACTIVA","ARCHIVADAS","ANULADA");
        for(var grupo:esperados.entrySet()){
            assertEquals(1,dao.contar(tag,grupo.getKey()));var filas=dao.listar(tag,grupo.getKey(),1,10);assertEquals(1,filas.size());assertEquals(grupo.getValue(),filas.get(0).getEstado());
        }
        assertEquals(4,dao.contar(tag,"TODAS"));assertEquals(1,dao.listar(tag,"TODAS",2,1).size());assertTrue(dao.resumenGrupos().get("TODAS")>=4);
    }
    @Test void impactoConservadoYEdicionesConcurrentes()throws Exception{
        long cliente=Long.parseLong(dato("SELECT id_cliente FROM cliente WHERE estado=1 LIMIT 1"));
        long solicitud=insertar("INSERT INTO solicitud_capacidad(codigo_solicitud,id_cliente,id_estacion_origen,id_estacion_destino,id_estado_solicitud,capacidad_solicitada_tbps,creado_por) VALUES(?,?,?,?,(SELECT id_estado_solicitud FROM estado_solicitud_capacidad WHERE nombre='ACTIVA'),1,?)",tag+"S",cliente,estacionA,estacionB,admin);solicitudes.add(solicitud);
        long servicio=insertar("INSERT INTO servicio(codigo_servicio,id_solicitud,capacidad_contratada_tbps,estado,fecha_activacion) VALUES(?,?,1,'ACTIVO',CURRENT_TIMESTAMP)",tag+"V",solicitud);serviciosPrueba.add(servicio);
        insertar("INSERT INTO servicio_segmento(id_servicio,id_segmento,orden) VALUES(?,?,1)",servicio,segmento);
        var e=new Incidencia();e.setSeveridad("ALTA");e.setFase("DETECTADA");e.setDeteccion(LocalDateTime.now(ZoneId.of("America/Lima")).minusHours(2).withNano(0));e.setDescripcion("Problema de prueba");e.setResultado("");e.setCreadoPor(admin);
        var dao=new IncidenciaDAO();dao.guardar(e,List.of(segmento),"",admin);incidencias.add(e.getId());
        assertEquals(1,ImpactoHistorico.leer("incidencia",e.getId()).size());
        ejecutar("UPDATE servicio SET estado='CANCELADO',fecha_cancelacion=CURRENT_TIMESTAMP WHERE id_servicio=?",servicio);
        assertEquals(0,dao.afectados(e.getId()).size());assertEquals(1,ImpactoHistorico.leer("incidencia",e.getId()).size());
        var primero=dao.buscar(e.getId());var obsoleto=dao.buscar(e.getId());primero.setDescripcion("Descripcion editada");dao.guardar(primero,List.of(segmento),"",admin,"DETECTADA");
        obsoleto.setSeveridad("CRITICA");assertThrows(IllegalArgumentException.class,()->dao.guardar(obsoleto,List.of(segmento),"",admin,"DETECTADA"));
        assertEquals("1",dato("SELECT COUNT(*) FROM incidencia_edicion WHERE id_incidencia=?",e.getId()));
        for(String fase:List.of("EN_ANALISIS","REPARACION_PROGRAMADA","EN_REPARACION","RESTAURADA")){var actual=dao.buscar(e.getId());actual.setFase(fase);if(fase.equals("REPARACION_PROGRAMADA"))actual.setInicioReparacionPrevisto(LocalDateTime.now(ZoneId.of("America/Lima")));if(fase.equals("RESTAURADA"))actual.setRestauracion(LocalDateTime.now(ZoneId.of("America/Lima")).withNano(0));dao.guardar(actual,List.of(segmento),"Validacion de prueba",admin);}
        Map<String,Object> attrs=new HashMap<>();var sess=(jakarta.servlet.http.HttpSession)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpSession.class},(p,m,a)->m.getName().equals("getAttribute")?"SUPERVISOR":null);
        var req=(jakarta.servlet.http.HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpServletRequest.class},(p,m,a)->switch(m.getName()){case "getSession"->sess;case "setAttribute"->{attrs.put((String)a[0],a[1]);yield null;}case "getParameter"->null;default->null;});
        pe.edu.pucp.oceanlink.presentacion.Pantallas.preparar(req,"incidencias",List.of());
        @SuppressWarnings("unchecked") var tablas=(List<List<String[]>>)attrs.get("tablas");assertTrue(tablas.get(0).stream().anyMatch(f->f[0].equals(e.getCodigo())||f[0].equals(daoCodigo(e.getId()))));
    }
    String daoCodigo(long id){try{return new IncidenciaDAO().buscar(id).getCodigo();}catch(Exception e){throw new RuntimeException(e);}}
    @Test void historicoUsaUltimaMedicionRealDelDia()throws Exception{
        ejecutar("INSERT INTO historial_capacidad_segmento(id_segmento,fecha,capacidad_total_tbps,capacidad_utilizada_tbps,capacidad_reservada_tbps) VALUES(?,'2026-11-10 13:00:00',100,2,0)",segmento);
        ejecutar("INSERT INTO historial_capacidad_segmento(id_segmento,fecha,capacidad_total_tbps,capacidad_utilizada_tbps,capacidad_reservada_tbps) VALUES(?,'2026-11-10 10:00:00',100,1,0)",segmento);
        Map<String,Object> attrs=new HashMap<>();var req=(jakarta.servlet.http.HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpServletRequest.class},(p,m,a)->{if(m.getName().equals("setAttribute"))attrs.put((String)a[0],a[1]);return null;});
        pe.edu.pucp.oceanlink.presentacion.ResumenPantallas.cargar(req,"historicos",List.of());
        @SuppressWarnings("unchecked") var serie=(List<String[]>)attrs.get("serie");var muestras=serie.stream().filter(f->f[2].equals(Long.toString(segmento))).toList();assertEquals(1,muestras.size());assertEquals(0,new java.math.BigDecimal("2").compareTo(new java.math.BigDecimal(muestras.get(0)[3])));assertEquals("2026-11-10",muestras.get(0)[0]);
    }
    @Test void filtroRechazaMutacionesSinCsrf()throws Exception{
        long operador=Long.parseLong(dato("SELECT u.id_usuario FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE r.codigo_rol='NETWORK' AND u.estado=1 LIMIT 1"));var user=new UsuarioDAO().buscar(operador);user.setRolCodigo("NETWORK");Map<String,Object> values=new HashMap<>();values.put("usuarioSesion",user);
        var session=(jakarta.servlet.http.HttpSession)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpSession.class},(p,m,a)->switch(m.getName()){case "getAttribute"->values.get((String)a[0]);case "setAttribute"->{values.put((String)a[0],a[1]);yield null;}default->null;});
        String token=SeguridadAcceso.csrf(session);boolean[] valid={false},reached={false};int[] status={0};
        var req=(jakarta.servlet.http.HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpServletRequest.class},(p,m,a)->switch(m.getName()){case "getMethod"->"POST";case "getServletPath"->"/IncidenciaServlet";case "getSession"->session;case "getParameter"->"action".equals(a[0])?"crear":null;case "getHeader"->valid[0]?token:null;default->null;});
        var res=(jakarta.servlet.http.HttpServletResponse)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{jakarta.servlet.http.HttpServletResponse.class},(p,m,a)->{if(m.getName().equals("sendError"))status[0]=(Integer)a[0];return null;});
        var filter=new pe.edu.pucp.oceanlink.filtros.AuthFilter();filter.doFilter(req,res,(a,b)->reached[0]=true);assertEquals(403,status[0]);assertFalse(reached[0]);valid[0]=true;status[0]=0;filter.doFilter(req,res,(a,b)->reached[0]=true);assertTrue(reached[0]);assertEquals(0,status[0]);
    }
    @Test void vistaPreviaExcelNoIncorporaRegistrosPosteriores()throws Exception{
        long supervisor=Long.parseLong(dato("SELECT u.id_usuario FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE r.codigo_rol='SUPERVISOR' AND u.estado=1 LIMIT 1"));String hoy=LocalDate.now(ZoneId.of("America/Lima")).toString();
        long id=insertar("INSERT INTO incidencia(codigo_incidencia,severidad,fecha_deteccion,descripcion,creado_por) VALUES(?,'BAJA',?,'Primera',?)",tag+"P1",hoy+" 09:00:00",admin);incidencias.add(id);insertar("INSERT INTO incidencia_segmento(id_incidencia,id_segmento) VALUES(?,?)",id,segmento);
        Map<String,String> params=new HashMap<>(Map.of("tipo","INCIDENCIAS","desde",hoy,"hasta",hoy,"segmento",Long.toString(segmento)));Map<String,Object> attrs=new HashMap<>();consultarReporte(supervisor,params,attrs,new java.io.ByteArrayOutputStream());String token=(String)attrs.get("vistaPrevia");assertNotNull(token);assertTrue(((List<?>)attrs.get("columnas")).contains("Segmentos y estaciones"));
        id=insertar("INSERT INTO incidencia(codigo_incidencia,severidad,fecha_deteccion,descripcion,creado_por) VALUES(?,'MEDIA',?,'Segunda',?)",tag+"P2",hoy+" 10:00:00",admin);incidencias.add(id);insertar("INSERT INTO incidencia_segmento(id_incidencia,id_segmento) VALUES(?,?)",id,segmento);
        params.put("vistaPrevia",token);params.put("formato","xlsx");attrs.clear();var out=new java.io.ByteArrayOutputStream();consultarReporte(supervisor,params,attrs,out);assertEquals(1,((List<?>)attrs.get("filas")).size());assertTrue(out.size()>0);
        params.remove("vistaPrevia");params.remove("formato");attrs.clear();consultarReporte(supervisor,params,attrs,new java.io.ByteArrayOutputStream());assertEquals(2,((List<?>)attrs.get("filas")).size());
    }
    @Test void programacionObsoletaYRevisionesNegativasSeRechazan()throws Exception{
        var dao=new MantenimientoDAO();var m=programar();var uno=dao.buscar(m.getId());var otro=dao.buscar(m.getId());
        uno.setDescripcion("Edición reciente");dao.reprogramar(uno,admin);
        otro.setDescripcion("Edición antigua");assertThrows(IllegalArgumentException.class,()->dao.reprogramar(otro,admin));
        otro.setRevision(-1);assertThrows(IllegalArgumentException.class,()->dao.reprogramar(otro,admin));
        assertEquals("Edición reciente",dao.buscar(m.getId()).getDescripcion());
    }
    @Test void infraestructuraInactivaNoAdmiteProgramacion()throws Exception{
        ejecutar("UPDATE segmento SET estado=0 WHERE id_segmento=?",segmento);
        assertThrows(IllegalArgumentException.class,()->programar());
    }
    @Test void incidenciaNoAceptaFechasFuturasNiRevisionesNegativas()throws Exception{
        var dao=new IncidenciaDAO();var e=new Incidencia();e.setDescripcion("Prueba de fechas");e.setResultado("");e.setFase("DETECTADA");e.setSeveridad("BAJA");e.setDeteccion(LocalDateTime.now(ZoneId.of("America/Lima")).plusDays(1));
        assertThrows(IllegalArgumentException.class,()->dao.guardar(e,List.of(segmento),"",admin));
        e.setDeteccion(LocalDateTime.now(ZoneId.of("America/Lima")).minusHours(1));dao.guardar(e,List.of(segmento),"",admin);incidencias.add(e.getId());
        var guardado=dao.buscar(e.getId());guardado.setRevision(-1);assertThrows(IllegalArgumentException.class,()->dao.guardar(guardado,List.of(segmento),"",admin));
    }
    @Test void ultimoAdministradorNoPuedePerderSuRol()throws Exception{
        try(var c=abrir()){c.setAutoCommit(false);try{
            long rol=Long.parseLong(dato("SELECT id_rol FROM rol WHERE codigo_rol='ADMIN'"));
            try(var p=c.prepareStatement("UPDATE usuario SET estado=0 WHERE id_rol=? AND id_usuario<>?")){p.setLong(1,rol);p.setLong(2,admin);p.executeUpdate();}
            assertThrows(IllegalArgumentException.class,()->ProteccionAdministrador.validar(c,admin,0,0));
            ProteccionAdministrador.validar(c,admin,rol,1);
        }finally{c.rollback();}}
    }
    @Test void aprobacionReservaAntesDeProvisionYCancelacionLibera()throws Exception{
        long cliente=Long.parseLong(dato("SELECT id_cliente FROM cliente WHERE estado=1 LIMIT 1"));var dao=new SolicitudDAO();var e=new Solicitud();e.setClienteId(cliente);e.setOrigenId(estacionA);e.setDestinoId(estacionB);e.setCapacidad(new java.math.BigDecimal("2"));e.setObservacion("");e.setCreadoPor(admin);e.setEstado("REGISTRADA");dao.guardar(e,List.of(segmento));solicitudes.add(e.getId());
        e.setEstado("EN_EVALUACION");dao.guardar(e,List.of(segmento));e.setEstado("APROBADA");dao.guardar(e,List.of(segmento));
        assertNotNull(dato("SELECT fecha_reserva FROM solicitud_segmento WHERE id_solicitud=?",e.getId()));
        try(var c=abrir()){assertEquals(0,new java.math.BigDecimal("2").compareTo(CapacidadDAO.ocupada(c,segmento,0,0)));}
        ejecutar("UPDATE solicitud_segmento SET fecha_reserva=NULL WHERE id_solicitud=?",e.getId());e.setEstado("PROVISIONADA");assertThrows(IllegalArgumentException.class,()->dao.guardar(e,List.of(segmento)));
        ejecutar("UPDATE solicitud_segmento SET fecha_reserva=CURRENT_TIMESTAMP WHERE id_solicitud=?",e.getId());dao.guardar(e,List.of(segmento));
        AnulacionDAO.aplicar("solicitud",e.getId(),admin,"Reserva cancelada");try(var c=abrir()){assertEquals(0,CapacidadDAO.ocupada(c,segmento,0,0).signum());}
    }
    @Test void servicioActivoIncidenciaYReporteCompartenElSegmentoNuevo()throws Exception{
        long cliente=Long.parseLong(dato("SELECT id_cliente FROM cliente WHERE estado=1 LIMIT 1"));var dao=new SolicitudDAO();var e=new Solicitud();e.setClienteId(cliente);e.setOrigenId(estacionA);e.setDestinoId(estacionB);e.setCapacidad(new java.math.BigDecimal("2"));e.setObservacion("");e.setCreadoPor(admin);
        for(String fase:List.of("REGISTRADA","EN_EVALUACION","APROBADA","PROVISIONADA","ACTIVA")){e.setEstado(fase);dao.guardar(e,List.of(segmento));if(solicitudes.isEmpty())solicitudes.add(e.getId());}
        long servicio=Long.parseLong(dato("SELECT id_servicio FROM servicio WHERE id_solicitud=?",e.getId()));serviciosPrueba.add(servicio);
        assertTrue(new CatalogoDAO().segmentos().stream().anyMatch(o->o.getId()==segmento));
        var inc=new Incidencia();inc.setSeveridad("ALTA");inc.setFase("DETECTADA");inc.setDescripcion("Incidencia del servicio nuevo");inc.setResultado("");inc.setDeteccion(LocalDateTime.now(ZoneId.of("America/Lima")).minusMinutes(1));new IncidenciaDAO().guardar(inc,List.of(segmento),"",admin);incidencias.add(inc.getId());
        assertEquals(1,ImpactoHistorico.leer("incidencia",inc.getId()).size());
        long supervisor=Long.parseLong(dato("SELECT u.id_usuario FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE r.codigo_rol='SUPERVISOR' AND u.estado=1 LIMIT 1"));String hoy=LocalDate.now(ZoneId.of("America/Lima")).toString();var attrs=new HashMap<String,Object>();consultarReporte(supervisor,new HashMap<>(Map.of("tipo","INCIDENCIAS","desde",hoy,"hasta",hoy,"segmento",Long.toString(segmento))),attrs,new java.io.ByteArrayOutputStream());
        assertEquals(1,((List<?>)attrs.get("filas")).size());AnulacionDAO.aplicar("servicio",servicio,admin,"Cancelación de verificación");try(var c=abrir()){assertEquals(0,CapacidadDAO.ocupada(c,segmento,0,0).signum());}assertEquals(1,ImpactoHistorico.leer("incidencia",inc.getId()).size());
    }
    @AfterEach void limpiar()throws Exception{
         
        for(long id:reportes){ejecutar("DELETE FROM reporte_contenido WHERE id_reporte=?",id);ejecutar("DELETE FROM reporte_generado WHERE id_reporte=?",id);}
        for(long id:mantenimientos){ejecutar("DELETE FROM impacto_captura WHERE entidad='mantenimiento' AND registro_id=?",id);ejecutar("DELETE FROM actividad_mantenimiento WHERE id_mantenimiento=?",id);ejecutar("DELETE FROM baja_registro WHERE entidad='mantenimiento' AND registro_id=?",id);ejecutar("DELETE FROM mantenimiento WHERE id_mantenimiento=?",id);}
        for(long id:incidencias){ejecutar("DELETE FROM incidencia_edicion WHERE id_incidencia=?",id);ejecutar("DELETE FROM impacto_captura WHERE entidad='incidencia' AND registro_id=?",id);ejecutar("DELETE FROM observacion_incidencia WHERE id_incidencia=?",id);ejecutar("DELETE FROM incidencia_segmento WHERE id_incidencia=?",id);ejecutar("DELETE FROM baja_registro WHERE entidad='incidencia' AND registro_id=?",id);ejecutar("DELETE FROM incidencia WHERE id_incidencia=?",id);}
        for(long id:serviciosPrueba){ejecutar("DELETE FROM servicio_segmento WHERE id_servicio=?",id);ejecutar("DELETE FROM servicio WHERE id_servicio=?",id);}
        for(long id:solicitudes){ejecutar("DELETE FROM historial_capacidad_segmento WHERE id_segmento=?",segmento);ejecutar("DELETE FROM solicitud_segmento WHERE id_solicitud=?",id);ejecutar("DELETE FROM baja_registro WHERE entidad='solicitud' AND registro_id=?",id);ejecutar("DELETE FROM solicitud_capacidad WHERE id_solicitud=?",id);}
        if(usuario>0){ejecutar("DELETE FROM acceso_evento WHERE id_usuario=?",usuario);ejecutar("DELETE FROM recuperacion_acceso WHERE id_usuario=?",usuario);ejecutar("DELETE FROM baja_registro WHERE entidad='usuario' AND registro_id=?",usuario);ejecutar("DELETE FROM usuario WHERE id_usuario=?",usuario);}
        if(segmento>0){ejecutar("DELETE FROM historial_capacidad_segmento WHERE id_segmento=?",segmento);ejecutar("DELETE FROM baja_registro WHERE entidad='segmento' AND registro_id=?",segmento);ejecutar("DELETE FROM segmento WHERE id_segmento=?",segmento);}
        if(estacionA>0)ejecutar("DELETE FROM estacion WHERE id_estacion=?",estacionA);if(estacionB>0)ejecutar("DELETE FROM estacion WHERE id_estacion=?",estacionB);
    }
}
