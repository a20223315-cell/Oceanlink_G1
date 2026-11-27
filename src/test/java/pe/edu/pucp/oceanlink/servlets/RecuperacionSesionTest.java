package pe.edu.pucp.oceanlink.servlets;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.junit.jupiter.api.Test;
import pe.edu.pucp.oceanlink.beans.Usuario;
import pe.edu.pucp.oceanlink.daos.AccesoDAO;
import pe.edu.pucp.oceanlink.servicios.SesionAjenaException;
import java.lang.reflect.Proxy;
import java.io.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RecuperacionSesionTest {
 static class Dao implements AccesoServlet.Enlaces {
  Long destino=3L;boolean modificado=false;
  @Override public Long usuarioDelToken(String token){return destino;}

  @Override public AccesoDAO.Entrega restablecer(String token,String clave,Long conectado){modificado=true;throw new AssertionError("No debe modificarse una cuenta ajena");}
 }
 record Resultado(Map<String,Object> attrs,boolean invalidada,int status,String cuerpo,boolean modificado){}
 Resultado probar(String metodo,Long conectado,Long destino)throws Exception{
  Map<String,Object> attrs=new HashMap<>(),sesion=new HashMap<>();sesion.put("csrfAcceso","csrf-prueba");
  if(conectado!=null){Usuario u=new Usuario();u.setId(conectado);sesion.put("usuarioSesion",u);}
  boolean[] invalidada={false};int[] status={200};StringWriter salida=new StringWriter();
  HttpSession session=(HttpSession)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{HttpSession.class},(p,m,a)->switch(m.getName()){
   case "getAttribute"->sesion.get(a[0]);case "setAttribute"->{sesion.put((String)a[0],a[1]);yield null;}case "invalidate"->{invalidada[0]=true;yield null;}default->null;});
  RequestDispatcher dispatch=(RequestDispatcher)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{RequestDispatcher.class},(p,m,a)->null);
  Map<String,String> params=Map.of("action","restablecer","token","A".repeat(43),"csrf","csrf-prueba","nueva","Clave de prueba 2026","confirmacion","Clave de prueba 2026");
  HttpServletRequest req=(HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{HttpServletRequest.class},(p,m,a)->switch(m.getName()){
   case "getSession"->session;case "getMethod"->metodo;case "getProtocol"->"HTTP/1.1";case "getRemoteAddr"->"127.0.0.1";case "getContextPath"->"/oceanlink";case "getHeader"->"Accept".equals(a[0])?"application/json":null;case "getParameter"->params.get(a[0]);case "getAttribute"->attrs.get(a[0]);case "setAttribute"->{attrs.put((String)a[0],a[1]);yield null;}case "getRequestDispatcher"->dispatch;default->null;});
  HttpServletResponse res=(HttpServletResponse)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{HttpServletResponse.class},(p,m,a)->switch(m.getName()){
   case "setStatus"->{status[0]=(Integer)a[0];yield null;}case "getWriter"->new PrintWriter(salida);case "sendError"->{fail("No debe enviar un error generico");yield null;}default->null;});
  Dao dao=new Dao();dao.destino=destino;AccesoServlet servlet=new AccesoServlet(dao);try{servlet.service((ServletRequest)req,(ServletResponse)res);}finally{servlet.destroy();}
  return new Resultado(attrs,invalidada[0],status[0],salida.toString(),dao.modificado);
 }
 @Test void enlaceAjenoMuestraAvisoSinInvalidarSesion()throws Exception{var r=probar("GET",1L,3L);assertEquals("conflicto",r.attrs().get("modoAcceso"));assertFalse(r.invalidada());assertFalse(r.modificado());}
 @Test void postDirectoAjenoSeRechazaSinCambiarClaveNiSesion()throws Exception{var r=probar("POST",1L,3L);assertEquals(409,r.status());assertTrue(r.cuerpo().contains("otra cuenta"));assertFalse(r.invalidada());assertFalse(r.modificado());}
 @Test void mismoUsuarioYSinSesionPuedenAbrirFormulario()throws Exception{assertEquals("restablecer",probar("GET",3L,3L).attrs().get("modoAcceso"));assertEquals("restablecer",probar("GET",null,3L).attrs().get("modoAcceso"));}
 @Test void enlaceInvalidoNoSePresentaComoConflicto()throws Exception{var r=probar("GET",1L,null);assertEquals("recuperar",r.attrs().get("modoAcceso"));assertFalse(r.invalidada());}
 @Test void validacionDeIdentidadReutilizadaPorLaTransaccion(){assertThrows(SesionAjenaException.class,()->SesionAjenaException.validar(1L,3));assertDoesNotThrow(()->SesionAjenaException.validar(null,3));assertDoesNotThrow(()->SesionAjenaException.validar(3L,3));}
}
