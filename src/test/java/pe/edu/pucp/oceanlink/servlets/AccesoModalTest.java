package pe.edu.pucp.oceanlink.servlets;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AccesoModalTest {
    record Respuesta(int status,String tipo,String cuerpo) { }
    Respuesta enviar(Map<String,String> params)throws Exception {
        Map<String,Object> sessionAttrs=new HashMap<>(Map.of("csrfAcceso","csrf-de-prueba")),attrs=new HashMap<>();
        HttpSession session=(HttpSession)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{HttpSession.class},(p,m,a)->switch(m.getName()){
            case "getAttribute"->sessionAttrs.get((String)a[0]);case "setAttribute"->{sessionAttrs.put((String)a[0],a[1]);yield null;}default->null;
        });
        HttpServletRequest request=(HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{HttpServletRequest.class},(p,m,a)->switch(m.getName()){
            case "getMethod"->"POST";case "getProtocol"->"HTTP/1.1";case "getHeader"->"Accept".equals(a[0])?"application/json":null;case "getSession"->session;case "getContextPath"->"/oceanlink";case "getRemoteAddr"->"127.0.0.1";case "getParameter"->params.get((String)a[0]);case "getAttribute"->attrs.get((String)a[0]);case "setAttribute"->{attrs.put((String)a[0],a[1]);yield null;}default->null;
        });
        int[] status={200};String[] tipo={""};StringWriter body=new StringWriter();
        HttpServletResponse response=(HttpServletResponse)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{HttpServletResponse.class},(p,m,a)->switch(m.getName()){
            case "setStatus"->{status[0]=(Integer)a[0];yield null;}case "setContentType"->{tipo[0]=(String)a[0];yield null;}case "getWriter"->new PrintWriter(body);case "sendError"->{fail("El modal recibió una página de error HTML");yield null;}default->null;
        });
        AccesoServlet servlet=new AccesoServlet();try{servlet.service((ServletRequest)request,(ServletResponse)response);}finally{servlet.destroy();}
        return new Respuesta(status[0],tipo[0],body.toString());
    }
    @Test void csrfVencidoSeExplicaDentroDelModal()throws Exception{
        var respuesta=enviar(Map.of("action","cambiar","csrf","otro"));assertEquals(403,respuesta.status());assertTrue(respuesta.tipo().startsWith("application/json"));assertTrue(respuesta.cuerpo().contains("\"ok\":false"));assertTrue(respuesta.cuerpo().contains("Recarga"));
    }
    @Test void confirmacionIncorrectaConservaLaVistaDelFormulario()throws Exception{
        var respuesta=enviar(Map.of("action","cambiar","csrf","csrf-de-prueba","nueva","Frase de prueba 2026","confirmacion","Otra frase de prueba"));assertEquals(400,respuesta.status());assertTrue(respuesta.cuerpo().contains("no coinciden"));assertFalse(respuesta.cuerpo().contains("redirect"));
    }
    @Test void recuperacionRespondeDeFormaGenericaSinRevelarCuenta()throws Exception{
        var respuesta=enviar(Map.of("action","recuperar","csrf","csrf-de-prueba","identificador",""));assertEquals(200,respuesta.status());assertTrue(respuesta.cuerpo().contains("\"ok\":true"));assertTrue(respuesta.cuerpo().contains("Si la cuenta corresponde"));
    }
}
