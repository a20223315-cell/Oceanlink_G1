package pe.edu.pucp.oceanlink.servlets;
import org.junit.jupiter.api.Test;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Proxy;
import pe.edu.pucp.oceanlink.filtros.AuthFilter;
import static org.junit.jupiter.api.Assertions.*;
class IncidenciaPermisosTest {
 boolean permite(String rol,String metodo,String accion)throws Exception{
  var req=(HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{HttpServletRequest.class},(p,m,a)->switch(m.getName()){case "getServletPath"->"/IncidenciaServlet";case "getMethod"->metodo;case "getParameter"->"action".equals(a[0])?accion:null;default->null;});
  var metodoPermiso=AuthFilter.class.getDeclaredMethod("permitido",HttpServletRequest.class,String.class);metodoPermiso.setAccessible(true);return (boolean)metodoPermiso.invoke(new AuthFilter(),req,rol);
 }
 @Test void operadorAtiendeYSupervisorSoloConsulta()throws Exception{assertTrue(permite("NETWORK","POST","atender"));assertTrue(permite("SUPERVISOR","GET","detalle"));assertFalse(permite("SUPERVISOR","POST","atender"));assertFalse(permite("MAINTENANCE","POST","atender"));assertFalse(permite("CAPACITY","POST","crear"));}
}
