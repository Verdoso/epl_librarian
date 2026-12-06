package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.List;
import java.util.Map;

import org.greeneyed.epl.librarian.e2e.pagines.PaginaPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;

/**
 * Tests e2e de les accions del sumari: sincronització amb Calibre i recàrrega
 * des d'ePubLibre. El servidor de prova no té Calibre ni accés a ePubLibre, de
 * manera que el sumari es modifica per habilitar-les i les respostes se
 * simulen.
 */
class AccionsSumariE2EIT extends BaseE2E {

  private static final String RUTA_CALIBRE = "**/librarian/updateCalibre";
  private static final String RUTA_RECARREGA = "**/librarian/updateData";
  private static final String PATRO_LLIBRES = "**/librarian/libros?**";

  @Test
  void calibre_sincronitzacioCorrecta_mostraMissatgeIRecarregaLlibres() {
    modificaSumari(Map.of("integracionCalibreHabilitada", true));
    List<Request> sincronitzacions = simulaResposta(RUTA_CALIBRE, 200);
    PaginaPrincipal principal = obreAplicacio();
    assertThat(principal.biblioteca()
        .titols()).hasCount(15);
    List<Request> llibres = registraPeticions(PATRO_LLIBRES);

    principal.desplegaMenuLateral();
    principal.sumari()
        .botoCalibre()
        .click();

    assertThat(principal.notificacions()).containsText("Sincronización con Calibre finalizada correctamente.");
    comprovaPostAmbCapcaleraCsrf(sincronitzacions);
    pagina().waitForCondition(() -> !llibres.isEmpty(), new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @Test
  void calibre_errorSincronitzacio_mostraMissatgeError() {
    modificaSumari(Map.of("integracionCalibreHabilitada", true));
    simulaResposta(RUTA_CALIBRE, 500);
    PaginaPrincipal principal = obreAplicacio();

    principal.desplegaMenuLateral();
    principal.sumari()
        .botoCalibre()
        .click();

    assertThat(principal.notificacions()).containsText("Error sincronizando con Calibre.");
  }

  @Test
  void recarrega_habilitada_mostraBotoIRecarregaLlibres() {
    modificaSumari(Map.of("recargaEPLHabilitada", true));
    List<Request> recarregues = simulaResposta(RUTA_RECARREGA, 200);
    PaginaPrincipal principal = obreAplicacio();
    assertThat(principal.biblioteca()
        .titols()).hasCount(15);
    List<Request> llibres = registraPeticions(PATRO_LLIBRES);

    principal.desplegaMenuLateral();
    principal.sumari()
        .botoRecarregar()
        .click();

    assertThat(principal.notificacions()).containsText("Recargados los datos de la biblioteca.");
    comprovaPostAmbCapcaleraCsrf(recarregues);
    pagina().waitForCondition(() -> !llibres.isEmpty(), new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @ParameterizedTest
  @CsvSource({ "304, No se han obtenido nuevos datos para la biblioteca.", "500, Error recargando los datos de la biblioteca." })
  void recarrega_respostaNoCorrecta_mostraMissatge(int estat,
      String missatge) {
    modificaSumari(Map.of("recargaEPLHabilitada", true));
    simulaResposta(RUTA_RECARREGA, estat);
    PaginaPrincipal principal = obreAplicacio();

    principal.desplegaMenuLateral();
    principal.sumari()
        .botoRecarregar()
        .click();

    assertThat(principal.notificacions()).containsText(missatge);
  }
}
