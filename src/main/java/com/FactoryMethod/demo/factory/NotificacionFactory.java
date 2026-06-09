package com.FactoryMethod.demo.factory;

import com.factory.patron.implementations.NotificacionEmail;
import com.factory.patron.implementations.NotificacionSMS;
import com.factory.patron.implementations.NotificacionWhatsApp;
import com.factory.patron.interfaces.Notificacion;

public class NotificacionFactory {

    public static Notificacion crearNotificacion(String tipo) {
        if (tipo.equalsIgnoreCase("EMAIL")) {
            return new NotificacionEmail();
        }
        if (tipo.equalsIgnoreCase("SMS")) {
            return new NotificacionSMS();
        }
        if (tipo.equalsIgnoreCase("WHATSAPP")) {
            return new NotificacionWhatsApp();
        }
        throw new IllegalArgumentException("Tipo de notificación no válido: " + tipo);
    }
}
