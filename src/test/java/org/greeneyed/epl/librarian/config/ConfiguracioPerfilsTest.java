package org.greeneyed.epl.librarian.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;

/**
 * Tests unitaris de la configuració de {@code application.yml} segons el perfil
 * actiu.
 */
class ConfiguracioPerfilsTest {

  private static StandardEnvironment carregaEntorn(String... perfils) {
    StandardEnvironment entorn = new StandardEnvironment();
    entorn.setActiveProfiles(perfils);
    ConfigDataEnvironmentPostProcessor.applyTo(entorn, new DefaultResourceLoader(), null, List.of(perfils));
    return entorn;
  }

  @Test
  void serverAddress_perfilPerDefecte_escoltaNomesEnLoopback() {
    assertThat(carregaEntorn().getProperty("server.address")).as("Per defecte només s'ha d'escoltar en local")
        .isEqualTo("127.0.0.1");
  }

  @Test
  void serverAddress_perfilDocker_escoltaATotesLesInterficies() {
    assertThat(carregaEntorn("docker").getProperty("server.address")).as("Dins de Docker cal escoltar a totes les interfícies")
        .isEqualTo("0.0.0.0");
  }

  @Test
  void hostsPermesos_segonsPerfil_restringeixNomesForaDeDocker() {
    String propietat = "librarian.hosts-permesos";

    assertThat(carregaEntorn().getProperty(propietat)).as("Per defecte només s'admeten els hosts locals")
        .isEqualTo("localhost,127.0.0.1,[::1]");
    assertThat(carregaEntorn("docker").getProperty(propietat)).as("Dins de Docker s'admet qualsevol host")
        .isEqualTo("*");
  }

  @Test
  void actuator_segonsPerfil_exposaEndpointsCorresponents() {
    String propietat = "management.endpoints.web.exposure.include";

    assertThat(carregaEntorn().getProperty(propietat)).as("Per defecte només health i info")
        .isEqualTo("health,info");
    assertThat(carregaEntorn("devel").getProperty(propietat)).as("En desenvolupament s'exposen tots els endpoints")
        .contains("env", "configprops", "loggers");
  }
}
