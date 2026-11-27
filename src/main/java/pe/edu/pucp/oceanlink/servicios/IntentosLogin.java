package pe.edu.pucp.oceanlink.servicios;

import java.time.Clock;
import java.util.*;

public final class IntentosLogin {
    private final Clock reloj;
    private final Map<String,long[]> intentos=new HashMap<>();
    private static final long VENTANA=15*60*1000L;
    public IntentosLogin(){this(Clock.systemUTC());}
    public IntentosLogin(Clock reloj){this.reloj=reloj;}
    public synchronized boolean permitir(String ip,String usuario){
        long ahora=reloj.millis();intentos.entrySet().removeIf(e->ahora-e.getValue()[0]>=VENTANA);
        String cuenta=Objects.toString(usuario,"").trim().toLowerCase(Locale.ROOT);
        if(cuenta.length()>254)return false;
        String origen="ip:"+Objects.toString(ip,""),clave=origen+":"+cuenta;
        if(!intentos.containsKey(clave)&&intentos.size()>=4096)return false;
        long[] total=intentos.computeIfAbsent(origen,k->new long[]{ahora,0});
        long[] detalle=intentos.computeIfAbsent(clave,k->new long[]{ahora,0});
        if(total[1]>=100||detalle[1]>=10)return false;
        total[1]++;detalle[1]++;return true;
    }
    public synchronized void exito(String ip,String usuario){
        intentos.remove("ip:"+Objects.toString(ip,"")+":"+Objects.toString(usuario,"").trim().toLowerCase(Locale.ROOT));
    }
}
