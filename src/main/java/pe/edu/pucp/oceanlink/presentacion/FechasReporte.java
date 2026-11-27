package pe.edu.pucp.oceanlink.presentacion;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class FechasReporte {
    private FechasReporte() {}
    public static String visible(String value) {
        if (value == null || !value.matches("\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?")) return value;
        try { return LocalDateTime.parse(value.replace(' ', 'T')).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")); }
        catch (java.time.DateTimeException ex) { return value; }
    }
}
