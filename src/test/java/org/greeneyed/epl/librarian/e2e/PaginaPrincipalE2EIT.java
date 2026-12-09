package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.List;
import java.util.Map;

import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.PanelSumario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import com.microsoft.playwright.Request;

/**
 * Tests e2e de la carga de la pantalla principal: cabecera, sumario y botón de
 * cerrar.
 */
class PaginaPrincipalE2EIT extends BaseE2E {

  private static final String RUTA_EXIT = "**/librarian/exit";

  @Value("${git.build.version}")
  private String versionCompilada;

  @Test
  void abre_aplicacionArrancada_ocultaIndicadorYMuestraInterfaz() {
    PaginaPrincipal principal = abreAplicacion();

    assertThat(principal.indicadorCarga()).isHidden();
    assertThat(principal.nombreAplicacion()).hasText("EPL Librarian");
  }

  @Test
  void abre_aplicacionArrancada_muestraVersionCompilada() {
    PaginaPrincipal principal = abreAplicacion();

    assertThat(principal.version()).containsText(versionCompilada);
  }

  @Test
  void sumario_bibliotecaDePrueba_muestraTotalesYFechaActualizacion() {
    PanelSumario sumario = abreAplicacion().sumario();

    assertThat(sumario.titulo()).containsText("28 abr 2026, 10:30");
    assertThat(sumario.valor("Libros")).hasText(Integer.toString(DatosPruebaE2E.TOTAL_LIBROS));
    assertThat(sumario.valor("Autores")).hasText(Integer.toString(DatosPruebaE2E.TOTAL_AUTORES));
    assertThat(sumario.valor("Idiomas")).hasText(Integer.toString(DatosPruebaE2E.TOTAL_IDIOMAS));
    assertThat(sumario.valor("Generos")).hasText(Integer.toString(DatosPruebaE2E.TOTAL_GENEROS));
  }

  @Test
  void sumario_sinIntegracionNiRecarga_botonCalibreDeshabilitadoYSinBotonRecargar() {
    PaginaPrincipal principal = abreAplicacion();
    principal.despliegaMenuLateral();
    PanelSumario sumario = principal.sumario();

    assertThat(sumario.botonCalibre()).isDisabled();
    assertThat(sumario.botonRecargar()).hasCount(0);
  }

  @Test
  void menuLateral_plegadoPorDefecto_desplegarMuestraElSumario() {
    PaginaPrincipal principal = abreAplicacion();
    assertThat(principal.sumario()
        .titulo()).isHidden();

    principal.despliegaMenuLateral();

    assertThat(principal.sumario()
        .titulo()).isVisible();
  }

  @Test
  void cabecera_versionPublicadaMasNueva_muestraAvisoConEnlaceALaVersion() {
    modificaSumario(Map.of("buildVersion", "1.0.0", "latestVersion", "9.9.9"));

    PaginaPrincipal principal = abreAplicacion();

    assertThat(principal.avisoNuevaVersion()).containsText("Nueva versión: 9.9.9");
    assertThat(principal.avisoNuevaVersion()).hasAttribute("href", "https://github.com/Verdoso/epl_librarian/releases/tag/Release_Tag_v9.9.9");
  }

  @Test
  void cabecera_versionSnapshot_noMuestraAvisoNuevaVersion() {
    modificaSumario(Map.of("buildVersion", "1.0.0-SNAPSHOT", "latestVersion", "9.9.9"));

    PaginaPrincipal principal = abreAplicacion();

    assertThat(principal.version()).containsText("1.0.0-SNAPSHOT");
    assertThat(principal.avisoNuevaVersion()).hasCount(0);
  }

  @Test
  void cabecera_versionActualizada_noMuestraAvisoNuevaVersion() {
    modificaSumario(Map.of("buildVersion", "9.9.9", "latestVersion", "9.9.9"));

    PaginaPrincipal principal = abreAplicacion();

    assertThat(principal.version()).containsText("9.9.9");
    assertThat(principal.avisoNuevaVersion()).hasCount(0);
  }

  @Test
  void cierra_clicBotonCerrar_notificaAplicacionPorPostYMuestraMensaje() {
    List<Request> peticiones = simulaRespuesta(RUTA_EXIT, 200);
    PaginaPrincipal principal = abreAplicacion();

    principal.cierra();

    assertThat(principal.notificaciones()).containsText("La aplicación ha sido notificada, ya puede cerrar esta ventana.");
    compruebaPostConCabeceraCsrf(peticiones);
  }

  @Test
  void cierra_errorServidor_muestraMensajeError() {
    simulaRespuesta(RUTA_EXIT, 500);
    PaginaPrincipal principal = abreAplicacion();

    principal.cierra();

    assertThat(principal.notificaciones()).containsText("Error notificando aplicación");
  }
}
