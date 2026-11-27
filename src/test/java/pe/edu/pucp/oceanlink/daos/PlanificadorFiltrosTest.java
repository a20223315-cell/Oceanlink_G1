package pe.edu.pucp.oceanlink.daos;

import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.sql.PreparedStatement;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class PlanificadorFiltrosTest {
    private Map<Integer,String> parametros(Object dao,String texto,String estado)throws Exception{
        Map<Integer,String> resultado=new LinkedHashMap<>();
        PreparedStatement statement=(PreparedStatement)Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{PreparedStatement.class},(proxy,method,args)->{
            if(method.getName().equals("setString"))resultado.put((Integer)args[0],(String)args[1]);
            return null;
        });
        var metodo=dao.getClass().getDeclaredMethod("filtros",PreparedStatement.class,String.class,String.class);metodo.setAccessible(true);metodo.invoke(dao,statement,texto,estado);
        var campo=dao.getClass().getDeclaredField("FILTRO");campo.setAccessible(true);String sql=(String)campo.get(null);
        assertEquals(sql.chars().filter(c->c=='?').count(),resultado.size());
        for(int i=1;i<=resultado.size();i++)assertTrue(resultado.containsKey(i));
        return resultado;
    }
    @Test void busquedaDeClienteIncluyeIdentificacionYNoExcluyeInactivosEnTodos()throws Exception{
        var parametros=parametros(new ClienteDAO(),"20547896321","");
        assertFalse(parametros.get(3).isBlank());assertEquals("",parametros.get(4));assertEquals("",parametros.get(5));
        var campo=ClienteDAO.class.getDeclaredField("FILTRO");campo.setAccessible(true);String sql=(String)campo.get(null);
        assertTrue(sql.contains("identificacion_fiscal REGEXP ?"));assertFalse(sql.contains("t.estado=1"));
    }
    @Test void serviciosFiltranEstadoSinExcluirCanceladosDeTodos()throws Exception{
        assertEquals("CANCELADO",parametros(new ServicioDAO(),"SRV-0001","CANCELADO").get(4));
        assertEquals("",parametros(new ServicioDAO(),"","").get(4));
        var campo=ServicioDAO.class.getDeclaredField("FILTRO");campo.setAccessible(true);assertFalse(((String)campo.get(null)).contains("NOT IN"));
    }
    @Test void incidenciasCombinanEtapasSinIncluirFinalizadas()throws Exception{
        assertEquals("DETECTADA,RESTAURADA",parametros(new IncidenciaDAO(),"prueba","DETECTADA,RESTAURADA").get(5));
        var campo=IncidenciaDAO.class.getDeclaredField("FILTRO");campo.setAccessible(true);String sql=(String)campo.get(null);
        assertTrue(sql.contains("NOT IN ('CERRADA','ANULADA')"));assertTrue(sql.contains("FIND_IN_SET(t.fase,?)"));
    }
    @Test void mantenimientoCombinaEtapasManteniendoSoloLosActivos()throws Exception{
        assertEquals("PROGRAMADO,EN_PROGRESO",parametros(new MantenimientoDAO(),"prueba","PROGRAMADO,EN_PROGRESO").get(5));
        var campo=MantenimientoDAO.class.getDeclaredField("FILTRO");campo.setAccessible(true);String sql=(String)campo.get(null);
        assertTrue(sql.contains("t.fase IN ('PROGRAMADO','EN_PROGRESO') AND"));assertTrue(sql.contains("FIND_IN_SET(t.fase,?)"));
    }
}
