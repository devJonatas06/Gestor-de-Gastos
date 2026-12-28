package com.gastos.config;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Avisa o Electron que o app está pronto, depois de todos os outros listeners (desktop-runtime.md §2). */
@Component
public class ReadySignalListener {

    @EventListener
    @Order(Ordered.LOWEST_PRECEDENCE)
    public void onReady(ApplicationReadyEvent event) {
        if (event.getApplicationContext() instanceof WebServerApplicationContext context
                && context.getWebServer() != null) {
            System.out.println("GASTOS_READY {\"port\":" + context.getWebServer().getPort() + "}");
            System.out.flush();
        }
    }
}
