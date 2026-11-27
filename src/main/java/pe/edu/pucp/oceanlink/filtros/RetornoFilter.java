package pe.edu.pucp.oceanlink.filtros;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.net.URI;

@WebFilter("/*")
public class RetornoFilter implements Filter {
 public void doFilter(ServletRequest request,ServletResponse response,FilterChain chain)throws IOException,ServletException {
  HttpServletRequest r=(HttpServletRequest)request;
  HttpServletResponse s=(HttpServletResponse)response;
  chain.doFilter(r,new HttpServletResponseWrapper(s){
   @Override public void sendRedirect(String target)throws IOException {
    String source=r.getParameter("retorno");
    if("POST".equals(r.getMethod())&&source!=null&&target.contains("ok=1")&&!target.contains("action=detalle"))try {
     URI from=URI.create(source),to=URI.create(target);
     if(!from.isAbsolute()&&from.getRawAuthority()==null&&from.getPath().startsWith(r.getContextPath()+"/")&&from.getPath().equals(to.getPath())&&!source.contains("\r")&&!source.contains("\n")){
      super.sendRedirect(source+(source.contains("?")?"&":"?")+"ok=1");return;
     }
    }catch(IllegalArgumentException ignored){}
    super.sendRedirect(target);
   }
  });
 }
}
