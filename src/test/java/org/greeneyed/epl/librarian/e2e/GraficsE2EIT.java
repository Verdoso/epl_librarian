package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.greeneyed.epl.librarian.e2e.pagines.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.pagines.Seccio;
import org.greeneyed.epl.librarian.e2e.pagines.SeccioGrafics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;

/**
 * Tests e2e de la secció de gràfics.
 */
class GraficsE2EIT extends BaseE2E {

  private static final Page.WaitForConditionOptions ESPERA = new Page.WaitForConditionOptions().setTimeout(5_000);

  static Stream<Arguments> pestanyes() {
    return Stream.of(Arguments.of("Autores", "autores-chart", "**/librarian/autores?**", "por_pagina=30"),
        Arguments.of("Generos", "generos-chart", "**/librarian/generos?**", "por_pagina=30"),
        Arguments.of("Idiomas", "idiomas-chart", "**/librarian/idiomas?**", "por_pagina=20"));
  }

  private SeccioGrafics obreGrafics() {
    PaginaPrincipal principal = obreAplicacio();
    principal.vesA(Seccio.GRAFICS);
    return principal.grafics();
  }

  @Test
  void grafics_obrir_mostraPestanyaAutorsAmbGraficDibuixat() {
    SeccioGrafics grafics = obreGrafics();

    assertThat(grafics.pestanya("Autores")).hasAttribute("aria-selected", "true");
    assertThat(grafics.grafic("autores-chart")).isVisible();
    pagina().waitForCondition(() -> grafics.estaDibuixat("autores-chart"), ESPERA);
  }

  @ParameterizedTest
  @MethodSource("pestanyes")
  void grafics_obrirPestanya_dibuixaElGraficAmbElsElementsAmbMesLlibres(String pestanya,
      String idGrafic,
      String patroPeticio,
      String midaPeticio) {
    List<Request> peticions = registraPeticions(patroPeticio);
    SeccioGrafics grafics = obreGrafics();

    grafics.obrePestanya(pestanya);

    assertThat(grafics.pestanya(pestanya)).hasAttribute("aria-selected", "true");
    assertThat(grafics.grafic(idGrafic)).isVisible();
    pagina().waitForCondition(() -> grafics.estaDibuixat(idGrafic), ESPERA);
    pagina().waitForCondition(() -> peticions.stream()
        .anyMatch(peticio -> peticio.url()
            .contains("orden=POR_LIBROS")
            && peticio.url()
                .contains("desc=true")
            && peticio.url()
                .contains(midaPeticio)),
        ESPERA);
  }

  @Test
  void grafics_senseIntegracioCalibre_noMostraInterruptorCalibre() {
    SeccioGrafics grafics = obreGrafics();
    assertThat(grafics.grafic("autores-chart")).isVisible();

    assertThat(grafics.interruptorCalibre()).hasCount(0);
  }

  @Test
  void grafics_activarCalibre_demanaElsAutorsDeLaBibliotecaPropia() {
    modificaSumari(Map.of("integracionCalibreHabilitada", true));
    List<Request> peticions = registraPeticions("**/librarian/top_autores_propios?**");
    SeccioGrafics grafics = obreGrafics();

    grafics.interruptorCalibre()
        .click();

    pagina().waitForCondition(() -> !peticions.isEmpty(), ESPERA);
  }
}
