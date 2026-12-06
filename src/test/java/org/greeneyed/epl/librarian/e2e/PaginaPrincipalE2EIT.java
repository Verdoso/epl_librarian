package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.List;
import java.util.Map;

import org.greeneyed.epl.librarian.e2e.pagines.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.pagines.PanellSumari;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import com.microsoft.playwright.Request;

/**
 * Tests e2e de la càrrega de la pantalla principal: capçalera, sumari i botó de
 * tancar.
 */
class PaginaPrincipalE2EIT extends BaseE2E {

  private static final String RUTA_EXIT = "**/librarian/exit";

  @Value("${git.build.version}")
  private String versioCompilada;

  @Test
  void obre_aplicacioArrencada_amagaIndicadorIMostraInterficie() {
    PaginaPrincipal principal = obreAplicacio();

    assertThat(principal.indicadorCarrega()).isHidden();
    assertThat(principal.nomAplicacio()).hasText("EPL Librarian");
  }

  @Test
  void obre_aplicacioArrencada_mostraVersioCompilada() {
    PaginaPrincipal principal = obreAplicacio();

    assertThat(principal.versio()).containsText(versioCompilada);
  }

  @Test
  void sumari_bibliotecaDeProva_mostraTotalsIDataActualitzacio() {
    PanellSumari sumari = obreAplicacio().sumari();

    assertThat(sumari.titol()).containsText("28 abr 2026, 10:30");
    assertThat(sumari.valor("Libros")).hasText(Integer.toString(DadesProvaE2E.TOTAL_LLIBRES));
    assertThat(sumari.valor("Autores")).hasText(Integer.toString(DadesProvaE2E.TOTAL_AUTORS));
    assertThat(sumari.valor("Idiomas")).hasText(Integer.toString(DadesProvaE2E.TOTAL_IDIOMES));
    assertThat(sumari.valor("Generos")).hasText(Integer.toString(DadesProvaE2E.TOTAL_GENERES));
  }

  @Test
  void sumari_senseIntegracioNiRecarrega_botoCalibreDeshabilitatISenseBotoRecarregar() {
    PaginaPrincipal principal = obreAplicacio();
    principal.desplegaMenuLateral();
    PanellSumari sumari = principal.sumari();

    assertThat(sumari.botoCalibre()).isDisabled();
    assertThat(sumari.botoRecarregar()).hasCount(0);
  }

  @Test
  void menuLateral_plegatPerDefecte_desplegarMostraElSumari() {
    PaginaPrincipal principal = obreAplicacio();
    assertThat(principal.sumari()
        .titol()).isHidden();

    principal.desplegaMenuLateral();

    assertThat(principal.sumari()
        .titol()).isVisible();
  }

  @Test
  void capcalera_versioPublicadaMesNova_mostraAvisAmbEnllacALaVersio() {
    modificaSumari(Map.of("buildVersion", "1.0.0", "latestVersion", "9.9.9"));

    PaginaPrincipal principal = obreAplicacio();

    assertThat(principal.avisNovaVersio()).containsText("Nueva versión: 9.9.9");
    assertThat(principal.avisNovaVersio()).hasAttribute("href", "https://github.com/Verdoso/epl_librarian/releases/tag/Release_Tag_v9.9.9");
  }

  @Test
  void capcalera_versioSnapshot_noMostraAvisNovaVersio() {
    modificaSumari(Map.of("buildVersion", "1.0.0-SNAPSHOT", "latestVersion", "9.9.9"));

    PaginaPrincipal principal = obreAplicacio();

    assertThat(principal.versio()).containsText("1.0.0-SNAPSHOT");
    assertThat(principal.avisNovaVersio()).hasCount(0);
  }

  @Test
  void capcalera_versioActualitzada_noMostraAvisNovaVersio() {
    modificaSumari(Map.of("buildVersion", "9.9.9", "latestVersion", "9.9.9"));

    PaginaPrincipal principal = obreAplicacio();

    assertThat(principal.versio()).containsText("9.9.9");
    assertThat(principal.avisNovaVersio()).hasCount(0);
  }

  @Test
  void tanca_clicBotoCerrar_notificaAplicacioPerPostIMostraMissatge() {
    List<Request> peticions = simulaResposta(RUTA_EXIT, 200);
    PaginaPrincipal principal = obreAplicacio();

    principal.tanca();

    assertThat(principal.notificacions()).containsText("La aplicación ha sido notificada, ya puede cerrar esta ventana.");
    comprovaPostAmbCapcaleraCsrf(peticions);
  }

  @Test
  void tanca_errorServidor_mostraMissatgeError() {
    simulaResposta(RUTA_EXIT, 500);
    PaginaPrincipal principal = obreAplicacio();

    principal.tanca();

    assertThat(principal.notificacions()).containsText("Error notificando aplicación");
  }
}
