package com.functorful.sesmonitoring.gateway;

import com.functorful.sesmonitoring.model.AlertMessage;

public interface MessageGateway {

    void send(AlertMessage message);
}
