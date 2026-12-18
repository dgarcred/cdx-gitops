// Copia este fichero en src/main/java/<tu-paquete>/ (ajusta el package al que genere Spring Initializr)
package com.cdx.demo_app;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @Value("${CDX_ENVIRONMENT:local}")
    private String environment;

    // Inyectado desde Vault → ESO → Secret "demo-app-db" → envFrom (clave "username")
    @Value("${username:sin-secreto}")
    private String dbUser;

    @GetMapping("/")
    public String hello() {
        return "Hola desde demo-app · entorno=" + environment + " · usuario BBDD=" + dbUser;
    }
}
