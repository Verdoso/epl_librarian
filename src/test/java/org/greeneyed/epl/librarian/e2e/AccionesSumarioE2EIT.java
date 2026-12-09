package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.List;
import java.util.Map;

import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;

/**
 * Tests e2e de las acciones del sumario: sincronización con Calibre y recarga
 * desde ePubLibre. El servidor de prueba no tiene Calibre ni acceso a
 * ePubLibre, de manera que el sumario se modifica para habilitarlas y las
 * respuestas se simulan.
 */
class AccionesSumarioE2EIT extends BaseE2E {

  private static final String RUTA_CALIBRE = "**/librarian/updateCalibre";
  private static final String RUTA_RECARGA = "**/librarian/updateData";
  private static final String PATRON_LIBROS = "**/librarian/libros?**";

  @Test
  void calibre_sincronizacionCorrecta_muestraMensajeYRecargaLibros() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<Request> sincronizaciones = simulaRespuesta(RUTA_CALIBRE, 200);
    PaginaPrincipal principal = abreAplicacion();
    assertThat(principal.biblioteca()
        .titulos()).hasCount(15);
    List<Request> libros = registraPeticiones(PATRON_LIBROS);

    principal.despliegaMenuLateral();
    principal.sumario()
        .botonCalibre()
        .click();

    assertThat(principal.notificaciones()).containsText("Sincronización con Calibre finalizada correctamente.");
    compruebaPostConCabeceraCsrf(sincronizaciones);
    pagina().waitForCondition(() -> !libros.isEmpty(), new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @Test
  void calibre_errorSincronizacion_muestraMensajeError() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    simulaRespuesta(RUTA_CALIBRE, 500);
    PaginaPrincipal principal = abreAplicacion();

    principal.despliegaMenuLateral();
    principal.sumario()
        .botonCalibre()
        .click();

    assertThat(principal.notificaciones()).containsText("Error sincronizando con Calibre.");
  }

  @Test
  void recarga_habilitada_muestraBotonYRecargaLibros() {
    modificaSumario(Map.of("recargaEPLHabilitada", true));
    List<Request> recargas = simulaRespuesta(RUTA_RECARGA, 200);
    PaginaPrincipal principal = abreAplicacion();
    assertThat(principal.biblioteca()
        .titulos()).hasCount(15);
    List<Request> libros = registraPeticiones(PATRON_LIBROS);

    principal.despliegaMenuLateral();
    principal.sumario()
        .botonRecargar()
        .click();

    assertThat(principal.notificaciones()).containsText("Recargados los datos de la biblioteca.");
    compruebaPostConCabeceraCsrf(recargas);
    pagina().waitForCondition(() -> !libros.isEmpty(), new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @ParameterizedTest
  @CsvSource({ "304, No se han obtenido nuevos datos para la biblioteca.", "500, Error recargando los datos de la biblioteca." })
  void recarga_respuestaNoCorrecta_muestraMensaje(int estado,
      String mensaje) {
    modificaSumario(Map.of("recargaEPLHabilitada", true));
    simulaRespuesta(RUTA_RECARGA, estado);
    PaginaPrincipal principal = abreAplicacion();

    principal.despliegaMenuLateral();
    principal.sumario()
        .botonRecargar()
        .click();

    assertThat(principal.notificaciones()).containsText(mensaje);
  }
}
