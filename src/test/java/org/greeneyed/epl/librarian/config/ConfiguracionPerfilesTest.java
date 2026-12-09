package org.greeneyed.epl.librarian.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;

/**
 * Tests unitarios de la configuración de {@code application.yml} según el
 * perfil activo.
 */
class ConfiguracionPerfilesTest {

  private static StandardEnvironment cargaEntorno(String... perfiles) {
    StandardEnvironment entorno = new StandardEnvironment();
    entorno.setActiveProfiles(perfiles);
    ConfigDataEnvironmentPostProcessor.applyTo(entorno, new DefaultResourceLoader(), null, List.of(perfiles));
    return entorno;
  }

  @Test
  void serverAddress_perfilPorDefecto_escuchaSoloEnLoopback() {
    assertThat(cargaEntorno().getProperty("server.address")).as("Por defecto solo se debe escuchar en local")
        .isEqualTo("127.0.0.1");
  }

  @Test
  void serverAddress_perfilDocker_escuchaEnTodasLasInterfaces() {
    assertThat(cargaEntorno("docker").getProperty("server.address")).as("Dentro de Docker hay que escuchar en todas las interfaces")
        .isEqualTo("0.0.0.0");
  }

  @Test
  void hostsPermitidos_segunPerfil_restringeSoloFueraDeDocker() {
    String propiedad = "librarian.hosts-permitidos";

    assertThat(cargaEntorno().getProperty(propiedad)).as("Por defecto solo se admiten los hosts locales")
        .isEqualTo("localhost,127.0.0.1,[::1]");
    assertThat(cargaEntorno("docker").getProperty(propiedad)).as("Dentro de Docker se admite cualquier host")
        .isEqualTo("*");
  }

  @Test
  void actuator_segunPerfil_exponeEndpointsCorrespondientes() {
    String propiedad = "management.endpoints.web.exposure.include";

    assertThat(cargaEntorno().getProperty(propiedad)).as("Por defecto solo health e info")
        .isEqualTo("health,info");
    assertThat(cargaEntorno("devel").getProperty(propiedad)).as("En desarrollo se exponen todos los endpoints")
        .contains("env", "configprops", "loggers");
  }
}
