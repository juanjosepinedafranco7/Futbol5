package com.FactoryMethod.demo.implementations;

import com.factory.patron.interfaces.Notificacion;

public class NotificacionSMS implements Notificacion {

    @Override
    public String enviar() {
        return "Notificación enviada por SMS";
    }
}
