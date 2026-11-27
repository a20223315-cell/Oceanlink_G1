package pe.edu.pucp.oceanlink.presentacion;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.regex.*;
import static org.junit.jupiter.api.Assertions.*;

class FormulariosJspTest {
    private static int finApertura(String form){
        char quote=0;
        for(int i=0;i<form.length();i++){
            char c=form.charAt(i);
            if(quote!=0){if(c==quote)quote=0;}
            else if(c=='\''||c=='"')quote=c;
            else if(c=='>')return i;
        }
        return -1;
    }
    @Test void formulariosPostTienenUnSoloTokenFueraDeSusAtributos()throws Exception{
        try(var paths=Files.walk(Path.of("src/main/webapp"))){
            for(Path path:paths.filter(p->p.toString().endsWith(".jsp")||p.toString().endsWith(".jspf")).toList()){
                Matcher forms=Pattern.compile("<form\\b[\\s\\S]*?</form>",Pattern.CASE_INSENSITIVE).matcher(Files.readString(path));
                while(forms.find()){
                    String form=forms.group();int end=finApertura(form);assertTrue(end>0,path.toString());
                    String apertura=form.substring(0,end+1);
                    assertFalse(apertura.contains("<input"),path+": un campo no puede estar dentro de los atributos del formulario");
                    if(!apertura.toLowerCase().contains("method=\"post\"")||apertura.contains("action=\"LoginServlet\""))continue;
                    long tokens=Pattern.compile("name=\"csrf\"").matcher(form.substring(end+1)).results().count();
                    assertEquals(1,tokens,path+": cada formulario POST debe contener un solo token");
                }
            }
        }
    }
}
