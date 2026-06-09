package service;

import com.factory.patron.factory.NotificacionFactory;
import com.factory.patron.interfaces.Notificacion;
import org.springframework.stereotype.Service;

@Service
public class NotificacionService {

    public String enviarNotificacion(String tipo) {
        Notificacion notificacion = NotificacionFactory.crearNotificacion(tipo);
        return notificacion.enviar();
    }
}
